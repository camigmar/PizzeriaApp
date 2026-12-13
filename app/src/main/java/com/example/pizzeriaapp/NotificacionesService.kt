package com.example.pizzeriaapp

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.pizzeriaapp.logica.AvisoPedido
import com.example.pizzeriaapp.logica.avisosEntre
import com.example.pizzeriaapp.logica.enlaceDePedido
import com.example.pizzeriaapp.modelo.Pedido
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

// Servicio en primer plano que sigue los pedidos y avisa cuando uno va en camino o llega
// - Muestra una notificación fija "Seguimiento de pedidos activo" (canal de importancia baja)
// - Observa repositorio.pedidos (el mismo de PizzeriaApp) y, por cada cambio, compara la lista
//   anterior con la actual usando avisosEntre (lógica pura en logica/Avisos.kt)
// - Publica una notificación por aviso (canal de importancia alta); al tocarla se abre
//   DetalleEnlaceActivity con el enlace del pedido
// - Mantiene registrado RedReceiver, que sincroniza los pedidos al conectarse a Wi-Fi
// Lo inicia MainActivity mientras está en pantalla (Android 12+ no deja iniciarlo desde segundo plano)
// Si el usuario no dio el permiso POST_NOTIFICATIONS el servicio sigue funcionando, pero no publica avisos
// Canales y avisos compartidos: Notificaciones.kt
class NotificacionesService : Service() {

    // Scope propio del servicio: se cancela en onDestroy y con él la observación de los pedidos
    // y las sincronizaciones en curso de RedReceiver
    // SupervisorJob: si algo falla en una corrutina hija, el scope no queda inutilizado
    // Dispatchers.Default: nada de esto corre en el hilo principal
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Corrutina que observa los pedidos; si ya existe no se lanza otra
    private var observacion: Job? = null

    // Receptor de cambios de red, registrado mientras el servicio existe
    private val redReceiver = RedReceiver(scope)

    override fun onCreate() {
        super.onCreate()
        enEjecucion = true
        crearCanalesNotificacion()
        registrarRedReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService exige llamar a startForeground en pocos segundos, en CADA inicio
        iniciarPrimerPlano()

        // Si el servicio ya estaba corriendo (lo iniciaron de nuevo) se sigue con la misma observación
        if (observacion?.isActive != true) {
            observacion = scope.launch { observarPedidos() }
        }

        // NOT_STICKY: si Android cierra el proceso no lo vuelve a crear solo desde segundo plano
        // (un servicio en primer plano no se puede iniciar desde segundo plano en Android 12+)
        return START_NOT_STICKY
    }

    // El usuario cerró la app desde las recientes: se deja de seguir los pedidos
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        stopSelf()
    }

    override fun onDestroy() {
        unregisterReceiver(redReceiver)
        scope.cancel()
        enEjecucion = false
        super.onDestroy()
    }

    // Servicio "iniciado", no "enlazado": nadie se conecta a él
    override fun onBind(intent: Intent?): IBinder? = null

    // ---------- Red ----------

    // RedReceiver se registra AQUÍ, de forma dinámica, y no en el AndroidManifest:
    // desde Android 8 (API 26) los receivers declarados en el manifest ya no reciben la mayoría
    // de los broadcasts implícitos del sistema, CONNECTIVITY_ACTION incluido. Registrado desde
    // el servicio en primer plano, sigue activo con la app en segundo plano y se quita en onDestroy
    // RECEIVER_NOT_EXPORTED: solo el sistema y esta app pueden enviarle broadcasts, otras apps no
    // (ContextCompat aplica la misma protección también antes de Android 13)
    private fun registrarRedReceiver() {
        // CONNECTIVITY_ACTION está marcado como obsoleto (Android recomienda NetworkCallback),
        // pero sigue enviándose a los receivers registrados de forma dinámica.
        // Se suprime solo esa advertencia, solo en esta línea
        @Suppress("DEPRECATION")
        val filtro = IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION)
        ContextCompat.registerReceiver(this, redReceiver, filtro, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    // ---------- Seguimiento ----------

    // La primera lista solo sirve de punto de partida (no se avisa lo que ya estaba así);
    // desde ahí, cada lista nueva se compara con la anterior
    // StateFlow entrega siempre el último valor: si un pedido cambia dos veces muy rápido,
    // puede llegar solo la lista final, y se avisa solo el último estado (que es el que importa)
    private suspend fun observarPedidos() {
        val repositorio = (application as PizzeriaApp).repositorio
        var anteriores: List<Pedido>? = null
        repositorio.pedidos.collect { actuales ->
            anteriores?.let { lista -> avisosEntre(lista, actuales).forEach { publicarAvisoPedido(it) } }
            anteriores = actuales
        }
    }

    // ---------- Notificaciones ----------

    private fun iniciarPrimerPlano() {
        val notificacion = NotificationCompat.Builder(this, CANAL_SEGUIMIENTO)
            .setSmallIcon(R.drawable.ic_notificacion_pedido)
            .setContentTitle("Seguimiento de pedidos activo")
            .setContentText("Te avisaremos cuando un pedido vaya en camino o llegue")
            .setContentIntent(abrirAppAlTocar())
            .setOngoing(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

        // Desde Android 14 hay que indicar el tipo, el mismo declarado en el AndroidManifest
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID_NOTIFICACION_FIJA, notificacion, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID_NOTIFICACION_FIJA, notificacion)
        }
    }

    // Mismo tag e id por pedido: el aviso "llegó" reemplaza al de "va en camino" de ese pedido
    // Sin permiso no se publica (lo revisa publicarAviso)
    private fun publicarAvisoPedido(aviso: AvisoPedido) {
        publicarAviso(
            tag = TAG_AVISO,
            id = aviso.idPedido.hashCode(),
            titulo = aviso.titulo,
            texto = aviso.texto,
            alTocar = abrirDetalle(aviso.idPedido)
        )
    }

    // Al tocar un aviso: DetalleEnlaceActivity con pizzeriaapp://pedido/<id>
    // Intent explícito (con la clase) y además con el enlace como dato, que es lo que lee la Activity
    // FLAG_IMMUTABLE: ninguna otra app puede cambiar el Intent que lleva el PendingIntent
    private fun abrirDetalle(idPedido: Long): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(enlaceDePedido(idPedido)), this, DetalleEnlaceActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            this,
            idPedido.hashCode(),   // un código por pedido para no mezclar sus PendingIntent
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    companion object {
        private const val ID_NOTIFICACION_FIJA = 1
        private const val TAG_AVISO = "aviso_pedido"

        // true mientras el servicio existe; MainActivity lo revisa para no iniciarlo dos veces
        @Volatile
        var enEjecucion = false
            private set
    }
}
