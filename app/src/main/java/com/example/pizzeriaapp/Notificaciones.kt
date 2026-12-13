package com.example.pizzeriaapp

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

// Canales y avisos de la app, compartidos por NotificacionesService y RedReceiver

// Canal bajo: notificación fija "Seguimiento de pedidos activo"
const val CANAL_SEGUIMIENTO = "seguimiento_pedidos"

// Canal alto: avisos de pedidos (en camino, entregado) y resultado de la sincronización
const val CANAL_AVISOS = "avisos_pedidos"

fun Context.crearCanalesNotificacion() {
    val canalSeguimiento = NotificationChannel(
        CANAL_SEGUIMIENTO,
        "Seguimiento de pedidos",
        NotificationManager.IMPORTANCE_LOW   // sin sonido: solo indica que el servicio está activo
    ).apply { description = "Notificación fija mientras se siguen los pedidos" }

    val canalAvisos = NotificationChannel(
        CANAL_AVISOS,
        "Avisos de pedidos",
        NotificationManager.IMPORTANCE_HIGH  // aparece arriba de la pantalla, con sonido
    ).apply { description = "Avisa cuando un pedido va en camino o llegó, y cuando se sincronizan los pedidos" }

    // Crear un canal que ya existe no hace nada, así que se puede llamar cada vez
    getSystemService(NotificationManager::class.java)
        .createNotificationChannels(listOf(canalSeguimiento, canalAvisos))
}

// POST_NOTIFICATIONS existe desde Android 13 (API 33); antes basta con que estén activadas
fun Context.puedePublicarAvisos(): Boolean {
    val permisoConcedido = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    return permisoConcedido && NotificationManagerCompat.from(this).areNotificationsEnabled()
}

// Publica un aviso en el canal de avisos; sin permiso no hace nada (y no se cae)
// Mismo tag e id: el aviso nuevo reemplaza al anterior (el tag separa los tipos de aviso
// entre sí y de la notificación fija del servicio)
fun Context.publicarAviso(tag: String, id: Int, titulo: String, texto: String, alTocar: PendingIntent) {
    if (!puedePublicarAvisos()) return

    val notificacion = NotificationCompat.Builder(this, CANAL_AVISOS)
        .setSmallIcon(R.drawable.ic_notificacion_pedido)
        .setContentTitle(titulo)
        .setContentText(texto)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setContentIntent(alTocar)
        .setAutoCancel(true)   // se quita al tocarla
        .build()

    try {
        NotificationManagerCompat.from(this).notify(tag, id, notificacion)
    } catch (e: SecurityException) {
        // El permiso se quitó justo entre la revisión y el aviso: se omite este aviso
    }
}

// Al tocar la notificación: vuelve a la app (Inicio)
// FLAG_IMMUTABLE: ninguna otra app puede cambiar el Intent que lleva el PendingIntent
fun Context.abrirAppAlTocar(): PendingIntent {
    val intent = Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    return PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
}
