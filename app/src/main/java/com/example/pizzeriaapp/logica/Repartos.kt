package com.example.pizzeriaapp.logica

import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Repartidor

// Devuelve el repartidor disponible más cercano (o null si no hay ninguno)
fun asignarRepartidor(repartidores: List<Repartidor>): Repartidor? {
    return repartidores.sortedBy { it.distanciaKm }.find { it.disponible }
}

// ---------- Seguimiento de repartidores ----------
// Al pasar a "En camino" el repositorio guarda el repartidor en el pedido usando esta regla fija:
// el pedido va al repartidor disponible de la posición (id del pedido) mod (cantidad de disponibles),
// contando los disponibles en el orden de la lista
// Es pura: con los mismos pedidos y repartidores siempre da el mismo resultado

// Un repartidor con los pedidos "En camino" que lleva (puede no llevar ninguno)
data class SeguimientoRepartidor(val repartidor: Repartidor, val pedidos: List<Pedido>)

// Resultado completo: cada repartidor (en el orden recibido) y los pedidos que no se pudieron asignar
data class AsignacionRepartos(
    val porRepartidor: List<SeguimientoRepartidor>,
    val sinAsignar: List<Pedido>
)

// Repartidor que lleva el pedido, o null si no hay repartidores disponibles
// Si el pedido ya tiene un repartidor guardado (lo asignó el repositorio) se usa ese;
// si no, se aplica la regla
fun repartidorDe(pedido: Pedido, repartidores: List<Repartidor>): Repartidor? {
    pedido.repartidor?.let { nombre -> repartidores.find { it.nombre == nombre }?.let { return it } }
    val disponibles = repartidores.filter { it.disponible }
    if (disponibles.isEmpty()) return null
    // floorMod: siempre da una posición válida, aunque el id fuera negativo
    return disponibles[Math.floorMod(pedido.id, disponibles.size.toLong()).toInt()]
}

// Reparte los pedidos "En camino" entre los repartidores; los demás estados no se asignan
// Si no hay repartidores disponibles, los pedidos en camino quedan en sinAsignar
fun asignarPedidosEnCamino(pedidos: List<Pedido>, repartidores: List<Repartidor>): AsignacionRepartos {
    val enCamino = pedidos.filter { it.estado == EstadoPedido.EN_CAMINO }

    // Se compara por identidad (===): Repartidor no define equals, cada objeto es un repartidor
    val asignados = enCamino.groupBy { repartidorDe(it, repartidores) }

    return AsignacionRepartos(
        porRepartidor = repartidores.map { repartidor ->
            SeguimientoRepartidor(repartidor, asignados[repartidor].orEmpty())
        },
        sinAsignar = asignados[null].orEmpty()
    )
}
