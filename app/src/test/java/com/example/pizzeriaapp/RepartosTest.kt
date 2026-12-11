package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.DatosEjemplo
import com.example.pizzeriaapp.logica.asignarPedidosEnCamino
import com.example.pizzeriaapp.logica.repartidorDe
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Repartidor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

// Regla de asignación: el pedido va al repartidor disponible de la posición id mod (cantidad de disponibles)
class RepartosTest {

    private val ana = Repartidor("Ana", "911111111", 3.5, true)
    private val pedro = Repartidor("Pedro", "922222222", 1.2, false)
    private val luis = Repartidor("Luis", "933333333", 2.0, true)
    private val sofia = Repartidor("Sofía", "944444444", 4.8, true)

    // Disponibles en orden: Ana (0), Luis (1), Sofía (2); Pedro no cuenta
    private val repartidores = listOf(ana, pedro, luis, sofia)

    private val maria = Cliente("María Soto", "987654321", "maria.soto@correo.cl", "Los Aromos 123")

    // Pedido con id fijo, llevado hasta el estado indicado
    private fun pedido(id: Long, estado: EstadoPedido = EstadoPedido.EN_CAMINO): Pedido {
        val pedido = Pedido(maria, listOf(Carta.pepperoni), id = id)
        if (estado == EstadoPedido.CANCELADO) {
            pedido.cancelar()
        } else {
            while (pedido.estado != estado) pedido.cambiarEstado(pedido.estado.siguiente!!)
        }
        return pedido
    }

    // ---------- repartidorDe ----------

    @Test
    fun seAsignaSegunElIdEntreLosDisponibles() {
        assertSame(ana, repartidorDe(pedido(0), repartidores))
        assertSame(luis, repartidorDe(pedido(1), repartidores))
        assertSame(sofia, repartidorDe(pedido(2), repartidores))
        // Al pasarse vuelve a empezar
        assertSame(ana, repartidorDe(pedido(3), repartidores))
        assertSame(luis, repartidorDe(pedido(100), repartidores))
    }

    @Test
    fun nuncaSeAsignaAUnRepartidorNoDisponible() {
        for (id in 0L..30L) {
            assertTrue(repartidorDe(pedido(id), repartidores)!!.disponible)
        }
    }

    @Test
    fun conIdNegativoTambienDaUnaPosicionValida() {
        // floorMod(-1, 3) = 2
        assertSame(sofia, repartidorDe(pedido(-1), repartidores))
    }

    @Test
    fun sinRepartidoresDisponiblesNoHayAsignacion() {
        assertNull(repartidorDe(pedido(1), listOf(pedro)))
        assertNull(repartidorDe(pedido(1), emptyList()))
    }

    @Test
    fun conUnSoloDisponibleTodoVaAEl() {
        val soloLuis = listOf(pedro, luis)
        for (id in 0L..5L) {
            assertSame(luis, repartidorDe(pedido(id), soloLuis))
        }
    }

    // ---------- asignarPedidosEnCamino ----------

    @Test
    fun soloSeAsignanLosPedidosEnCamino() {
        val enCamino = pedido(1)
        val pedidos = listOf(
            pedido(10, EstadoPedido.EN_PREPARACION),
            pedido(11, EstadoPedido.LISTO),
            enCamino,
            pedido(12, EstadoPedido.ENTREGADO),
            pedido(13, EstadoPedido.CANCELADO)
        )

        val asignacion = asignarPedidosEnCamino(pedidos, repartidores)

        assertEquals(listOf(enCamino), asignacion.porRepartidor.flatMap { it.pedidos })
        assertTrue(asignacion.sinAsignar.isEmpty())
    }

    @Test
    fun incluyeATodosLosRepartidoresEnSuOrden() {
        val asignacion = asignarPedidosEnCamino(emptyList(), repartidores)

        assertEquals(repartidores, asignacion.porRepartidor.map { it.repartidor })
        assertTrue(asignacion.porRepartidor.all { it.pedidos.isEmpty() })
    }

    @Test
    fun agrupaLosPedidosPorRepartidorManteniendoElOrden() {
        val p0 = pedido(0)
        val p1 = pedido(1)
        val p3 = pedido(3)
        val p4 = pedido(4)

        val asignacion = asignarPedidosEnCamino(listOf(p0, p1, p3, p4), repartidores)
        val porNombre = asignacion.porRepartidor.associate { it.repartidor.nombre to it.pedidos }

        assertEquals(listOf(p0, p3), porNombre["Ana"])
        assertEquals(listOf(p1, p4), porNombre["Luis"])
        assertEquals(emptyList<Pedido>(), porNombre["Sofía"])
        assertEquals(emptyList<Pedido>(), porNombre["Pedro"])
    }

    @Test
    fun sinDisponiblesLosPedidosEnCaminoQuedanSinAsignar() {
        val p1 = pedido(1)
        val p2 = pedido(2)

        val asignacion = asignarPedidosEnCamino(listOf(p1, p2), listOf(pedro))

        assertEquals(listOf(p1, p2), asignacion.sinAsignar)
        assertTrue(asignacion.porRepartidor.single().pedidos.isEmpty())
    }

    @Test
    fun esPuraYNoCambiaLasListas() {
        val pedidos = listOf(pedido(1), pedido(2), pedido(5))
        val copiaPedidos = pedidos.toList()
        val copiaRepartidores = repartidores.toList()

        val primera = asignarPedidosEnCamino(pedidos, repartidores)
        val segunda = asignarPedidosEnCamino(pedidos, repartidores)

        assertEquals(primera, segunda)
        assertEquals(copiaPedidos, pedidos)
        assertEquals(copiaRepartidores, repartidores)
    }

    @Test
    fun conLosDatosDeEjemploSeAsignanTodosLosPedidosEnCamino() {
        val pedidos = DatosEjemplo.crearPedidosDelDia()
        val enCamino = pedidos.filter { it.estado == EstadoPedido.EN_CAMINO }

        val asignacion = asignarPedidosEnCamino(pedidos, DatosEjemplo.repartidores)

        assertEquals(2, enCamino.size)
        assertEquals(enCamino.toSet(), asignacion.porRepartidor.flatMap { it.pedidos }.toSet())
        assertTrue(asignacion.sinAsignar.isEmpty())
        // Pedro no está disponible: no lleva pedidos
        assertTrue(asignacion.porRepartidor.first { it.repartidor.nombre == "Pedro" }.pedidos.isEmpty())
    }
}
