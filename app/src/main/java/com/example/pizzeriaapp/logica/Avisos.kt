package com.example.pizzeriaapp.logica

import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido

// Avisos (notificaciones) para el cliente cuando su pedido cambia de estado
// Los usa NotificacionesService; aquí solo está la regla, como función pura y fácil de probar

// Un aviso a publicar: de qué pedido es, su título y su texto
data class AvisoPedido(
    val idPedido: Long,
    val titulo: String,
    val texto: String
)

// Avisos que corresponden al pasar de la lista anterior de pedidos a la actual
// Hay aviso solo cuando un pedido que YA existía cambió y su nuevo estado es:
// - En camino -> "Tu pedido N° X ya va en camino"
// - Entregado -> "Tu pedido N° X llegó"
// No hay aviso si el pedido ya estaba en ese estado, si es nuevo (aunque nazca en ese estado)
// ni para los demás estados (En preparación, Listo, Cancelado)
// Los pedidos se buscan por id; los avisos salen en el orden de la lista actual
fun avisosEntre(anteriores: List<Pedido>, actuales: List<Pedido>): List<AvisoPedido> {
    val estadoAnterior = anteriores.associate { it.id to it.estado }

    return actuales.mapNotNull { pedido ->
        val antes = estadoAnterior[pedido.id] ?: return@mapNotNull null   // pedido nuevo
        if (antes == pedido.estado) return@mapNotNull null                // no cambió
        avisoPara(pedido.id, pedido.estado)
    }
}

// Aviso para un pedido que acaba de llegar a ese estado, o null si ese estado no se avisa
fun avisoPara(id: Long, estado: EstadoPedido): AvisoPedido? {
    return when (estado) {
        EstadoPedido.EN_CAMINO -> AvisoPedido(id, "Pedido en camino", "Tu pedido N° $id ya va en camino")
        EstadoPedido.ENTREGADO -> AvisoPedido(id, "Pedido entregado", "Tu pedido N° $id llegó")
        else -> null
    }
}
