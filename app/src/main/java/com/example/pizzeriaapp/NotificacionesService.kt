package com.example.pizzeriaapp

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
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
// Lo inicia MainActivity mientras está en pantalla (Android 12+ no deja iniciarlo desde segundo plano)
// Si el usuario no dio el permiso POST_NOTIFICATIONS el servicio sigue funcionando, pero no publica avisos
class NotificacionesService : Service() {

    // Scope propio del servicio: se cancela en onDestroy y con él la observación de los pedidos
    // SupervisorJob: si algo falla en una corrutina hija, el scope no queda inutilizado
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Corrutina que observa los pedidos; si ya existe no se lanza otra
    private var observacion: Job? = null

    override fun onCreate() {
        super.onCreate()
        enEjecucion = true
        crearCanales()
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
        scope.cancel()
        enEjecucion = false
        super.onDestroy()
    }

    // Servicio "iniciado", no "enlazado": nadie se conecta a él
    override fun onBind(intent: Intent?): IBinder? = null

    // ---------- Seguimiento ----------

    // La primera lista solo sirve de punto de partida (no se avisa lo que ya estaba así);
    // desde ahí, cada lista nueva se compara con la anterior
    // StateFlow entrega siempre el último valor: si un pedido cambia dos veces muy rápido,
    // puede llegar solo la lista final, y se avisa solo el último estado (que es el que importa)
    private suspend fun observarPedidos() {
        val repositorio = (application as PizzeriaApp).repositorio
        var anteriores: List<Pedido>? = null
        repositorio.pedidos.collect { actuales ->
            anteriores?.let { lista -> avisosEntre(lista, actuales).forEach { publicarAviso(it) } }
            anteriores = actuales
        }
    }

    // ---------- Notificaciones ----------

    private fun crearCanales() {
        val canalSeguimiento = NotificationChannel(
            CANAL_SEGUIMIENTO,
            "Seguimiento de pedidos",
            NotificationManager.IMPORTANCE_LOW   // sin sonido: solo indica que el servicio está activo
        ).apply { description = "Notificación fija mientras se siguen los pedidos" }

        val canalAvisos = NotificationChannel(
            CANAL_AVISOS,
            "Avisos de pedidos",
            NotificationManager.IMPORTANCE_HIGH  // aparece arriba de la pantalla, con sonido
        ).apply { description = "Avisa cuando un pedido va en camino o llegó" }

        // Crear un canal que ya existe no hace nada, así que se puede llamar cada vez
        getSystemService(NotificationManager::class.java)
            .createNotificationChannels(listOf(canalSeguimiento, canalAvisos))
    }

    private fun iniciarPrimerPlano() {
        val notificacion = NotificationCompat.Builder(this, CANAL_SEGUIMIENTO)
            .setSmallIcon(R.drawable.ic_notificacion_pedido)
            .setContentTitle("Seguimiento de pedidos activo")
            .setContentText("Te avisaremos cuando un pedido vaya en camino o llegue")
            .setContentIntent(abrirApp())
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

    // Publica el aviso solo si se puede; sin permiso no hace nada (y el servicio no se cae)
    private fun publicarAviso(aviso: AvisoPedido) {
        if (!puedePublicarAvisos()) return

        val notificacion: Notification = NotificationCompat.Builder(this, CANAL_AVISOS)
            .setSmallIcon(R.drawable.ic_notificacion_pedido)
            .setContentTitle(aviso.titulo)
            .setContentText(aviso.texto)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(abrirDetalle(aviso.idPedido))
            .setAutoCancel(true)   // se quita al tocarla
            .build()

        // Mismo tag e id por pedido: el aviso "llegó" reemplaza al de "va en camino" de ese pedido
        // El tag separa estos avisos de la notificación fija (que usa su propio id)
        try {
            NotificationManagerCompat.from(this).notify(TAG_AVISO, aviso.idPedido.hashCode(), notificacion)
        } catch (e: SecurityException) {
            // El permiso se quitó justo entre la revisión y el aviso: se omite este aviso
        }
    }

    // POST_NOTIFICATIONS existe desde Android 13 (API 33); antes basta con que estén activadas
    private fun puedePublicarAvisos(): Boolean {
        val permisoConcedido = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permisoConcedido && NotificationManagerCompat.from(this).areNotificationsEnabled()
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

    // Al tocar la notificación fija: vuelve a la app
    private fun abrirApp(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        private const val CANAL_SEGUIMIENTO = "seguimiento_pedidos"
        private const val CANAL_AVISOS = "avisos_pedidos"
        private const val ID_NOTIFICACION_FIJA = 1
        private const val TAG_AVISO = "aviso_pedido"

        // true mientras el servicio existe; MainActivity lo revisa para no iniciarlo dos veces
        @Volatile
        var enEjecucion = false
            private set
    }
}
