package com.example.pizzeriaapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.example.pizzeriaapp.ui.AuthViewModel
import com.example.pizzeriaapp.ui.Navegacion
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.activarBordeABorde
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Activity principal: primero el login; con sesión, Inicio, Clientes y Productos en su NavHost
// Pedidos, Nuevo pedido y Repartidores se abren en sus propias Activities con un intent explícito
// También pide el permiso de notificaciones e inicia NotificacionesService
class MainActivity : ComponentActivity() {

    // Sobrevive a los giros de pantalla; recibe el repositorio compartido de PizzeriaApp
    private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }

    // Sesión del usuario: Navegacion muestra el login mientras no haya una
    private val authViewModel: AuthViewModel by viewModels { AuthViewModel.Factory }

    // Respuesta del diálogo de permiso: con o sin permiso se inicia el servicio
    // (sin permiso el servicio funciona igual, solo que no publica avisos)
    // Se registra al crear la Activity, como exige registerForActivityResult; así también
    // llega la respuesta si la pantalla se giró con el diálogo abierto
    private val pedirPermisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
            iniciarSeguimiento()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarBordeABorde()

        // Solo en la primera creación (no al girar la pantalla), para no repetir el pedido ni el inicio
        if (savedInstanceState == null) {
            pedirPermisoEIniciarSeguimiento()
        }

        setContent {
            PizzeriaAppTheme {
                // El Scaffold con la barra superior está en Navegacion
                Navegacion(
                    viewModel = viewModel,
                    authViewModel = authViewModel,
                    abrirPedidos = { startActivity(Intent(this, PedidosActivity::class.java)) },
                    abrirNuevoPedido = { startActivity(Intent(this, NuevoPedidoActivity::class.java)) },
                    abrirRepartidores = { startActivity(Intent(this, RepartidoresActivity::class.java)) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // POST_NOTIFICATIONS se pide en tiempo de ejecución solo desde Android 13 (API 33)
    // Si ya está concedido (o el Android es más antiguo) se inicia el servicio de inmediato
    private fun pedirPermisoEIniciarSeguimiento() {
        val faltaPermiso = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

        if (faltaPermiso) {
            pedirPermisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            iniciarSeguimiento()
        }
    }

    // Se llama solo con esta Activity en pantalla (onCreate o la respuesta del diálogo),
    // que es cuando Android 12+ permite iniciar un servicio en primer plano
    // Si el servicio ya corre no se vuelve a iniciar
    private fun iniciarSeguimiento() {
        if (NotificacionesService.enEjecucion) return
        ContextCompat.startForegroundService(this, Intent(this, NotificacionesService::class.java))
    }
}
