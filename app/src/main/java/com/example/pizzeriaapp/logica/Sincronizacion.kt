package com.example.pizzeriaapp.logica

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// Reglas de la sincronización por Wi-Fi (las usa RedReceiver y la pantalla de Inicio)
// Solo lógica pura, sin clases de Android, para poder probarla con pruebas unitarias

// Estado de la red en un momento: si hay una conexión Wi-Fi con internet
data class EstadoRed(val enWifi: Boolean)

// true solo cuando se pasa de "sin Wi-Fi" a "con Wi-Fi"
// - anterior null: es la primera lectura (el servicio recién empezó), no se sabe si hubo un
//   cambio, así que no se sincroniza; solo sirve de punto de partida
// - Wi-Fi -> Wi-Fi: Android puede avisar varias veces mientras sigue conectado; no se repite
// - Wi-Fi -> sin Wi-Fi o sin -> sin: al perder la conexión no hay nada que sincronizar
fun debeSincronizar(anterior: EstadoRed?, actual: EstadoRed): Boolean {
    return anterior != null && !anterior.enWifi && actual.enWifi
}

// Texto de la notificación con el resultado, ejemplo "Conectado a Wi-Fi: 3 pedidos sincronizados"
fun textoSincronizacion(cantidad: Int): String {
    return when (cantidad) {
        0 -> "Conectado a Wi-Fi: no había pedidos pendientes por sincronizar"
        1 -> "Conectado a Wi-Fi: 1 pedido sincronizado"
        else -> "Conectado a Wi-Fi: $cantidad pedidos sincronizados"
    }
}

private val FORMATO_HORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

// Línea de Inicio: "Última sincronización: 14:05" (24 horas), o "Sin sincronizar" si aún no hubo
fun textoUltimaSincronizacion(hora: LocalDateTime?): String {
    return if (hora == null) "Sin sincronizar" else "Última sincronización: ${hora.format(FORMATO_HORA)}"
}
