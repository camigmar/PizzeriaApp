package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.AvisoPedido
import com.example.pizzeriaapp.logica.avisoPara
import com.example.pizzeriaapp.logica.avisosEntre
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvisosTest {

    private val maria = Cliente("María Soto", "987654321", "maria.soto@correo.cl", "Los Aromos 123")

    // Pedido con ese id, avanzado hasta el estado pedido (siguiendo el orden permitido)
    private fun pedido(id: Long, estado: EstadoPedido = EstadoPedido.EN_PREPARACION): Pedido {
        val pedido = Pedido(maria, listOf(Carta.napolitana), id = id)
        if (estado == EstadoPedido.CANCELADO) {
            pedido.cancelar()
        } else {
            while (pedido.estado != estado) pedido.cambiarEstado(pedido.estado.siguiente!!)
        }
        return pedido
    }

    // Copia del pedido avanzada un paso, como lo hace el repositorio
    private fun avanzado(pedido: Pedido): Pedido =
        pedido.copiar().apply { cambiarEstado(estado.siguiente!!) }

    @Test
    fun avisaCuandoPasaAEnCamino() {
        val antes = pedido(3, EstadoPedido.LISTO)
        assertEquals(
            listOf(AvisoPedido(3, "Pedido en camino", "Tu pedido N° 3 ya va en camino")),
            avisosEntre(listOf(antes), listOf(avanzado(antes)))
        )
    }

    @Test
    fun avisaCuandoPasaAEntregado() {
        val antes = pedido(4, EstadoPedido.EN_CAMINO)
        assertEquals(
            listOf(AvisoPedido(4, "Pedido entregado", "Tu pedido N° 4 llegó")),
            avisosEntre(listOf(antes), listOf(avanzado(antes)))
        )
    }

    @Test
    fun noAvisaSiYaEstabaEnEseEstado() {
        val enCamino = pedido(1, EstadoPedido.EN_CAMINO)
        val entregado = pedido(2, EstadoPedido.ENTREGADO)
        val anteriores = listOf(enCamino, entregado)
        // Misma lista y también copias nuevas con el mismo estado
        assertTrue(avisosEntre(anteriores, anteriores).isEmpty())
        assertTrue(avisosEntre(anteriores, listOf(enCamino.copiar(), entregado.copiar())).isEmpty())
    }

    @Test
    fun noAvisaPedidosNuevosAunqueNazcanEnEseEstado() {
        val existente = pedido(1)
        val nuevos = listOf(existente, pedido(8, EstadoPedido.EN_CAMINO), pedido(9, EstadoPedido.ENTREGADO))
        assertTrue(avisosEntre(listOf(existente), nuevos).isEmpty())
        assertTrue(avisosEntre(emptyList(), nuevos).isEmpty())
    }

    @Test
    fun noAvisaOtrosEstados() {
        val preparacion = pedido(1)
        val listo = pedido(2, EstadoPedido.LISTO)
        val porCancelar = pedido(3, EstadoPedido.EN_CAMINO)
        val actuales = listOf(
            avanzado(preparacion),                     // En preparación -> Listo
            listo.copiar().apply { cancelar() },       // Listo -> Cancelado
            porCancelar.copiar().apply { cancelar() }  // En camino -> Cancelado
        )
        assertTrue(avisosEntre(listOf(preparacion, listo, porCancelar), actuales).isEmpty())
    }

    @Test
    fun variosCambiosALaVezEnElOrdenDeLaListaActual() {
        val a = pedido(5, EstadoPedido.LISTO)
        val b = pedido(6, EstadoPedido.EN_CAMINO)
        val c = pedido(7)
        val avisos = avisosEntre(listOf(a, b, c), listOf(avanzado(b), c, avanzado(a)))
        assertEquals(listOf(6L, 5L), avisos.map { it.idPedido })
        assertEquals(listOf("Pedido entregado", "Pedido en camino"), avisos.map { it.titulo })
    }

    @Test
    fun pedidoQueDesapareceNoGeneraAviso() {
        val antes = pedido(1, EstadoPedido.LISTO)
        assertTrue(avisosEntre(listOf(antes), emptyList()).isEmpty())
    }

    @Test
    fun avisoParaSoloEnCaminoYEntregado() {
        assertEquals("Tu pedido N° 10 ya va en camino", avisoPara(10, EstadoPedido.EN_CAMINO)?.texto)
        assertEquals("Tu pedido N° 10 llegó", avisoPara(10, EstadoPedido.ENTREGADO)?.texto)
        assertNull(avisoPara(10, EstadoPedido.EN_PREPARACION))
        assertNull(avisoPara(10, EstadoPedido.LISTO))
        assertNull(avisoPara(10, EstadoPedido.CANCELADO))
    }
}
