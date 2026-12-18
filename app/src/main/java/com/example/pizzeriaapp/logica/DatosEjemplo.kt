package com.example.pizzeriaapp.logica

import com.example.pizzeriaapp.modelo.Bebidas
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Repartidor
import java.time.LocalDate

// Datos fijos que antes se creaban en main() (ahora no hay consola para pedirlos)
object DatosEjemplo {

    // Inventario de ingredientes (en unidades); cada llamada entrega uno nuevo
    fun inventarioInicial(): MutableMap<String, Int> = mutableMapOf(
        "masa" to 20,
        "salsa de tomate" to 20,
        "queso" to 20,
        "pepperoni" to 10,
        "tomate" to 20,
        "piña" to 10,
        "jamón" to 10,
        "verduras" to 15,
        "albahaca" to 10
    )

    // Carta que se muestra al cliente para elegir (pizzas del object Carta)
    val carta = listOf(Carta.pepperoni, Carta.napolitana, Carta.hawaiana, Carta.vegetariana, Carta.margarita)

    // Bebidas que se pueden agregar al pedido (del object Bebidas)
    val menuBebidas = listOf(Bebidas.bebida500, Bebidas.jugoNatural, Bebidas.aguaMineral)

    // Repartidores con su distancia al local
    val repartidores = listOf(
        Repartidor("Ana", "911111111", 3.5, true),
        Repartidor("Pedro", "922222222", 1.2, false),
        Repartidor("Luis", "933333333", 2.0, true),
        Repartidor("Sofía", "944444444", 4.8, true)
    )

    // Cliente de ejemplo
    val clienteMaria = Cliente("María Soto", "+56 (9) 8765-4321", "maria.soto@correo.cl", "Los Aromos 123")

    // Pedido de ejemplo: 2 Pepperoni, 1 Napolitana y 2 Jugos naturales (una entrada por unidad)
    fun crearPedidoEjemplo(fecha: LocalDate = LocalDate.now()): Pedido {
        val productos = List(2) { Carta.pepperoni } + Carta.napolitana + List(2) { Bebidas.jugoNatural }
        return Pedido(clienteMaria, productos, "Sin cebolla, por favor", fecha)
    }

    // Dos pedidos de María para combinar con +: deben tener la misma fecha y seguir en preparación
    fun crearPedidosParaCombinar(fecha: LocalDate = LocalDate.now()): Pair<Pedido, Pedido> {
        val pedido1 = Pedido(clienteMaria, listOf(Carta.pepperoni, Carta.pepperoni), fecha = fecha)
        val pedido2 = Pedido(clienteMaria, listOf(Carta.hawaiana, Carta.hawaiana), fecha = fecha)
        return pedido1 to pedido2
    }

    // Clientes registrados al abrir la app; cada llamada entrega clientes nuevos (con ids nuevos)
    fun crearClientes(): List<Cliente> = listOf(
        Cliente("María Soto", "987654321", "maria.soto@correo.cl", "Los Aromos 123", "Sin cebolla"),
        Cliente("Juan Pérez", "976543210", "juan.perez@correo.cl", "Av. Matta 456", "Masa delgada"),
        Cliente("Carla Rojas", "965432109", "carla.rojas@correo.cl", "Pasaje Sur 789", "Paga con tarjeta"),
        Cliente("Diego Muñoz", "954321098", "diego.munoz@correo.cl", "Calle Norte 321", ""),
        Cliente("Valentina Díaz", "943210987", "valentina.diaz@correo.cl", "Av. Grecia 654", "Tocar el timbre dos veces")
    )

    // Pedidos de ejemplo del día (los mismos de main); el de María tiene fecha fuera de la promoción
    // Cada pedido usa uno de los clientes recibidos (los mismos objetos, con el mismo id)
    fun crearPedidosDelDia(clientes: List<Cliente> = crearClientes()): List<Pedido> {
        val (maria, juan, carla, diego, valentina) = clientes
        val pedidos = listOf(
            Pedido(maria, listOf(Carta.pepperoni, Carta.pepperoni), fecha = LocalDate.of(2026, 10, 15)),
            Pedido(juan, listOf(Carta.napolitana)),
            Pedido(carla, listOf(Carta.hawaiana, Carta.hawaiana, Carta.hawaiana)),
            Pedido(diego, listOf(Carta.vegetariana, Carta.pepperoni)),
            Pedido(valentina, listOf(Carta.margarita, Carta.margarita, Carta.margarita, Carta.margarita))
        )

        // Todos parten "En preparación"; se actualizan los que ya avanzaron
        // Los de Carla y Valentina pasan primero por "Listo" y luego a "En camino"
        // (así el seguimiento de repartidores tiene pedidos que mostrar)
        pedidos[1].cambiarEstado(EstadoPedido.LISTO)
        pedidos[2].cambiarEstado(EstadoPedido.LISTO)
        pedidos[2].cambiarEstado(EstadoPedido.EN_CAMINO)
        pedidos[4].cambiarEstado(EstadoPedido.LISTO)
        pedidos[4].cambiarEstado(EstadoPedido.EN_CAMINO)

        // Los que van en camino ya tienen repartidor (el que da la regla de Repartos.kt)
        pedidos.filter { it.estado == EstadoPedido.EN_CAMINO }.forEach {
            it.asignarRepartidor(repartidorDe(it, repartidores)?.nombre)
        }
        return pedidos
    }
}
