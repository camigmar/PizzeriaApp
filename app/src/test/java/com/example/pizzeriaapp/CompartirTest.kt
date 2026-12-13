package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.LineaProducto
import com.example.pizzeriaapp.logica.asuntoParaCompartir
import com.example.pizzeriaapp.logica.lineasDe
import com.example.pizzeriaapp.logica.textoParaCompartir
import com.example.pizzeriaapp.modelo.Bebidas
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

class CompartirTest {

    private val maria = Cliente("María Soto", "987654321", "maria.soto@correo.cl", "Los Aromos 123")
    private val fueraDePromocion = LocalDate.of(2026, 10, 15)

    // 2 Napolitanas + 1 Agua = 20170 + 19% = 24002,3 -> "$24.002"
    private fun pedido(notas: String? = null) = Pedido(
        maria,
        listOf(Carta.napolitana, Carta.napolitana, Bebidas.aguaMineral),
        notas,
        fueraDePromocion,
        id = 7
    )

    @Test
    fun asuntoConNumeroYCliente() {
        assertEquals("Pedido N° 7 de María Soto", asuntoParaCompartir(pedido()))
    }

    @Test
    fun textoConClienteEstadoProductosYTotal() {
        val esperado = """
            Pedido N° 7
            Cliente: María Soto
            Estado: En preparación
            Productos: 2 Napolitana, 1 Agua mineral
            Total: $24.002

            Ver en la app: pizzeriaapp://pedido/7
        """.trimIndent()

        assertEquals(esperado, textoParaCompartir(pedido()))
    }

    @Test
    fun lasNotasAparecenSoloSiHay() {
        assertFalse(textoParaCompartir(pedido()).contains("Notas"))
        assertEquals(
            true,
            textoParaCompartir(pedido("Sin cebolla")).lines().contains("Notas: Sin cebolla")
        )
    }

    @Test
    fun elTextoMuestraElEstadoActual() {
        val pedido = pedido()
        pedido.cancelar()
        assertEquals(true, textoParaCompartir(pedido).lines().contains("Estado: Cancelado"))

        val otro = pedido()
        otro.cambiarEstado(EstadoPedido.LISTO)
        assertEquals(true, textoParaCompartir(otro).lines().contains("Estado: Listo"))
    }

    @Test
    fun lineasAgrupanPorProductoEnOrden() {
        assertEquals(
            listOf(
                LineaProducto("Napolitana", 2, 9490.0),
                LineaProducto("Agua mineral", 1, 1190.0)
            ),
            lineasDe(pedido())
        )
        assertEquals(18980.0, lineasDe(pedido()).first().subtotal, 0.001)
    }
}
