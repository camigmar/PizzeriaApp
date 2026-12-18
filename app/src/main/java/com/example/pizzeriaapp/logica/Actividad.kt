package com.example.pizzeriaapp.logica

import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.EventoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.util.formatearMonto
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Registro de actividad de los pedidos: textos de cada evento, historial y agrupación por día
// Solo lógica pura (sin Android), para probarla con pruebas unitarias

// ---------- Textos de los eventos ----------

fun detalleCreado(pedido: Pedido): String =
    "Pedido de ${pedido.cliente.nombre}: ${pedido.resumirProductos()} (total ${formatearMonto(pedido.calcularTotal())})"

fun detalleCambioEstado(antes: EstadoPedido, despues: EstadoPedido): String = "Pasó de $antes a $despues"

fun detalleCancelado(antes: EstadoPedido): String = "Se canceló cuando estaba $antes"

fun detalleEliminado(pedido: Pedido): String =
    "Se eliminó el pedido de ${pedido.cliente.nombre} (estaba ${pedido.estado})"

fun detalleRepartidor(anterior: String?, nuevo: String): String =
    if (anterior == null || anterior == nuevo) "Lo lleva $nuevo" else "Cambió de $anterior a $nuevo"

// Qué cambió al editar, por ejemplo "Productos: 2 Pepperoni → 1 Hawaiana · Tamaño: Mediana → Familiar"
// Lista vacía si no cambió nada (entonces no se registra evento)
fun cambiosEntre(antes: Pedido, despues: Pedido): List<String> {
    val cambios = mutableListOf<String>()
    if (antes.resumirProductos() != despues.resumirProductos()) {
        cambios += "Productos: ${antes.resumirProductos()} → ${despues.resumirProductos()}"
    }
    if (antes.tamano != despues.tamano) cambios += "Tamaño: ${antes.tamano} → ${despues.tamano}"
    if (antes.extras != despues.extras) {
        val texto = { extras: Set<String> -> if (extras.isEmpty()) "sin extras" else extras.sorted().joinToString(", ") }
        cambios += "Extras: ${texto(antes.extras)} → ${texto(despues.extras)}"
    }
    if (antes.entrega != despues.entrega) cambios += "Entrega: ${antes.entrega} → ${despues.entrega}"
    if (antes.notas != despues.notas) cambios += "Notas: ${antes.notas ?: "sin notas"} → ${despues.notas ?: "sin notas"}"
    return cambios
}

// ---------- Consultas ----------

// Línea de tiempo de un pedido, del más reciente al más antiguo
// Con la misma hora gana el que se registró después (id mayor)
fun historialDe(pedidoId: Long, eventos: List<EventoPedido>): List<EventoPedido> =
    eventos.filter { it.pedidoId == pedidoId }.sortedWith(MAS_RECIENTE_PRIMERO)

// Todos los eventos agrupados por día (el día más reciente primero, y dentro de cada día
// el evento más reciente primero); lista vacía si no hay eventos
fun agruparPorDia(eventos: List<EventoPedido>): List<Pair<LocalDate, List<EventoPedido>>> =
    eventos.sortedWith(MAS_RECIENTE_PRIMERO).groupBy { it.fechaHora.toLocalDate() }.toList()

private val MAS_RECIENTE_PRIMERO: Comparator<EventoPedido> =
    compareByDescending<EventoPedido> { it.fechaHora }.thenByDescending { it.id }

private val FORMATO_DIA: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-CL"))
private val FORMATO_HORA_EVENTO: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

// Encabezado de cada día: "Hoy", "Ayer" o, por ejemplo, "Jueves 15 de octubre de 2026"
fun textoDia(dia: LocalDate, hoy: LocalDate): String = when (dia) {
    hoy -> "Hoy"
    hoy.minusDays(1) -> "Ayer"
    else -> dia.format(FORMATO_DIA).replaceFirstChar { it.uppercase() }
}

// Hora del evento (24 horas) y quién lo hizo, ejemplo "14:05 · Administración"
fun textoHoraYUsuario(evento: EventoPedido): String =
    "${evento.fechaHora.format(FORMATO_HORA_EVENTO)} · ${evento.usuario}"
