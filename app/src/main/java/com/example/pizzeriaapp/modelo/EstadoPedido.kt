package com.example.pizzeriaapp.modelo

// Estados por los que pasa un pedido, en orden:
// En preparación -> Listo -> En camino -> Entregado
// Aparte está Cancelado: se llega con Pedido.cancelar() desde cualquier estado menos Entregado
enum class EstadoPedido(val texto: String) {
    EN_PREPARACION("En preparación"),
    LISTO("Listo"),
    EN_CAMINO("En camino"),
    ENTREGADO("Entregado"),
    CANCELADO("Cancelado");

    // Único estado al que se puede pasar desde este (null si es un estado final)
    val siguiente: EstadoPedido?
        get() = when (this) {
            EN_PREPARACION -> LISTO
            LISTO -> EN_CAMINO
            EN_CAMINO -> ENTREGADO
            ENTREGADO -> null
            CANCELADO -> null
        }

    // Solo un pedido entregado se considera completado ("Listo" y "En camino" siguen pendientes)
    val esCompletado: Boolean
        get() = this == ENTREGADO

    // Pendiente: aún no se entrega y no fue cancelado
    val esPendiente: Boolean
        get() = !esCompletado && this != CANCELADO

    // Se puede avanzar mientras exista un estado siguiente (no en Entregado ni en Cancelado)
    val admiteAvanzar: Boolean
        get() = siguiente != null

    // Se puede cancelar mientras siga pendiente (no en Entregado ni si ya está Cancelado)
    val admiteCancelar: Boolean
        get() = esPendiente

    // Solo los pedidos que aún se están preparando se pueden combinar con +
    val admiteCombinar: Boolean
        get() = this == EN_PREPARACION

    // Solo se edita mientras se prepara: después las pizzas ya están hechas
    val admiteEditar: Boolean
        get() = this == EN_PREPARACION

    // Un pedido en camino no se elimina: el repartidor ya lo lleva
    val admiteEliminar: Boolean
        get() = this != EN_CAMINO

    // Así "$estado" muestra el mismo texto que antes ("En preparación", "Listo", ...)
    override fun toString(): String = texto
}
