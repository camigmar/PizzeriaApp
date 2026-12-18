package com.example.pizzeriaapp.modelo

import java.time.LocalDateTime

// Usuario que figura en los eventos hechos por un proceso automático (servicio, asignación, etc.)
const val USUARIO_SISTEMA = "Sistema"

// Tipos de cambio que quedan en el registro de actividad
enum class TipoEvento(val texto: String) {
    CREADO("Creado"),
    EDITADO("Editado"),
    ESTADO_CAMBIADO("Cambio de estado"),
    CANCELADO("Cancelado"),
    ELIMINADO("Eliminado"),
    REPARTIDOR_ASIGNADO("Repartidor asignado");

    override fun toString(): String = texto
}

// Una entrada del registro de actividad de un pedido
// detalle: texto para leer, por ejemplo "Pasó de En preparación a Listo"
// Guarda solo el id del pedido (no el pedido): así sigue existiendo aunque el pedido se elimine
data class EventoPedido(
    val id: Long,
    val pedidoId: Long,
    val tipo: TipoEvento,
    val detalle: String,
    val fechaHora: LocalDateTime,
    val usuario: String
)
