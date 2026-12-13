package com.example.pizzeriaapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.pizzeriaapp.logica.EstadoRed
import com.example.pizzeriaapp.logica.debeSincronizar
import com.example.pizzeriaapp.logica.textoSincronizacion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Escucha los cambios de conexión (CONNECTIVITY_ACTION) y, al conectarse a Wi-Fi,
// sincroniza los pedidos pendientes y avisa el resultado con una notificación
// Lo registra NotificacionesService (ver ahí por qué es dinámico y no va en el AndroidManifest)
// y usa el scope de corrutinas del servicio: si el servicio se destruye, el trabajo se cancela
//
// Para probarlo en el emulador (con la app abierta, para que el servicio esté corriendo):
//     adb shell svc wifi disable
//     adb shell svc wifi enable
// Al volver el Wi-Fi debe llegar "Conectado a Wi-Fi: N pedidos sincronizados" y en Inicio
// se actualiza "Última sincronización"
class RedReceiver(private val scope: CoroutineScope) : BroadcastReceiver() {

    // Último estado visto; null hasta la primera lectura (ver debeSincronizar)
    private var anterior: EstadoRed? = null

    // Los avisos se atienden de a uno, en orden: si llegan dos seguidos, el segundo espera
    // a que el primero termine (así no se compara contra un estado a medio actualizar)
    private val enOrden = Mutex()

    // onReceive corre en el hilo principal y debe terminar rápido: todo el trabajo
    // (consultar la red, sincronizar y notificar) se hace en el scope del servicio, fuera de él
    override fun onReceive(context: Context, intent: Intent) {
        val contexto = context.applicationContext
        scope.launch {
            enOrden.withLock {
                val actual = estadoRedActual(contexto)
                val sincronizar = debeSincronizar(anterior, actual)
                anterior = actual
                if (sincronizar) sincronizarYAvisar(contexto)
            }
        }
    }

    // Sincroniza siempre; la notificación solo se publica si hay permiso (publicarAviso lo revisa)
    private suspend fun sincronizarYAvisar(contexto: Context) {
        val repositorio = (contexto as PizzeriaApp).repositorio
        val cantidad = repositorio.sincronizar()
        contexto.publicarAviso(
            tag = TAG_SINCRONIZACION,
            id = ID_SINCRONIZACION,
            titulo = "Pedidos sincronizados",
            texto = textoSincronizacion(cantidad),
            alTocar = contexto.abrirAppAlTocar()
        )
    }

    // Estado real de la red, consultado al momento (el Intent del aviso no se usa como fuente):
    // red activa con transporte Wi-Fi y capacidad de llegar a internet
    private fun estadoRedActual(contexto: Context): EstadoRed {
        val conectividad = contexto.getSystemService(ConnectivityManager::class.java)
        val capacidades = conectividad.activeNetwork?.let { conectividad.getNetworkCapabilities(it) }
        val enWifi = capacidades != null &&
            capacidades.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        return EstadoRed(enWifi)
    }

    companion object {
        private const val TAG_SINCRONIZACION = "sincronizacion"
        private const val ID_SINCRONIZACION = 1
    }
}
