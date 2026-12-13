package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.COLUMNAS_PEDIDO
import com.example.pizzeriaapp.logica.COLUMNA_CLIENTE
import com.example.pizzeriaapp.logica.COLUMNA_ID
import com.example.pizzeriaapp.logica.COLUMNA_NOTAS
import com.example.pizzeriaapp.logica.COLUMNA_TOTAL
import com.example.pizzeriaapp.logica.RutaPedidos
import com.example.pizzeriaapp.logica.aCsv
import com.example.pizzeriaapp.logica.columnasPedidas
import com.example.pizzeriaapp.logica.filaDePedido
import com.example.pizzeriaapp.logica.interpretarRuta
import com.example.pizzeriaapp.modelo.Bebidas
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.Pedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExportacionTest {

    private val maria = Cliente("María Soto", "987654321", "maria.soto@correo.cl", "Los Aromos 123")
    private val fecha = LocalDate.of(2026, 10, 15)

    // 2 Napolitanas + 1 Agua = 20170 + 19% = 24002,3 -> 24002
    private fun pedido(notas: String? = null) = Pedido(
        maria,
        listOf(Carta.napolitana, Carta.napolitana, Bebidas.aguaMineral),
        notas,
        fecha,
        id = 7
    )

    // ---------- Columnas y filas ----------

    @Test
    fun columnasExportadasSinDatosPersonales() {
        assertEquals(
            listOf("_id", "cliente", "estado", "productos", "total", "fecha", "notas"),
            COLUMNAS_PEDIDO
        )
        listOf("correo", "telefono", "teléfono", "direccion", "dirección").forEach {
            assertFalse(it in COLUMNAS_PEDIDO)
        }
    }

    @Test
    fun filaConTodasLasColumnas() {
        assertEquals(
            listOf(7L, "María Soto", "En preparación", "2 Napolitana, 1 Agua mineral", 24002L, "2026-10-15", null),
            filaDePedido(pedido())
        )
    }

    @Test
    fun filaNoIncluyeCorreoTelefonoNiDireccion() {
        val fila = filaDePedido(pedido("Tocar el timbre"))
        assertFalse(fila.contains(maria.correo))
        assertFalse(fila.contains(maria.contacto))
        assertFalse(fila.contains(maria.direccion))
        assertEquals("Tocar el timbre", fila.last())
    }

    @Test
    fun filaRespetaColumnasYOrden() {
        assertEquals(listOf(24002L, 7L), filaDePedido(pedido(), listOf(COLUMNA_TOTAL, COLUMNA_ID)))
        assertEquals(listOf("María Soto"), filaDePedido(pedido(), listOf(COLUMNA_CLIENTE)))
    }

    @Test
    fun filaConColumnaDesconocidaFalla() {
        assertThrows(IllegalArgumentException::class.java) { filaDePedido(pedido(), listOf("correo")) }
    }

    @Test
    fun columnasPedidasSinProjectionSonTodas() {
        assertEquals(COLUMNAS_PEDIDO, columnasPedidas(null))
        assertEquals(COLUMNAS_PEDIDO, columnasPedidas(emptyArray()))
    }

    @Test
    fun columnasPedidasRespetaLaProjection() {
        assertEquals(listOf(COLUMNA_NOTAS, COLUMNA_ID), columnasPedidas(arrayOf(COLUMNA_NOTAS, COLUMNA_ID)))
    }

    @Test
    fun columnasPedidasRechazaDesconocidas() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            columnasPedidas(arrayOf(COLUMNA_ID, "telefono"))
        }
        assertTrue(error.message!!.contains("telefono"))
    }

    // ---------- Rutas ----------

    @Test
    fun rutaDeLaLista() {
        assertEquals(RutaPedidos.Lista, interpretarRuta("pedidos"))
        assertEquals(RutaPedidos.Lista, interpretarRuta("/pedidos"))
        assertEquals(RutaPedidos.Lista, interpretarRuta("/pedidos/"))
    }

    @Test
    fun rutaDeUnPedido() {
        assertEquals(RutaPedidos.Uno(5), interpretarRuta("pedidos/5"))
        assertEquals(RutaPedidos.Uno(5), interpretarRuta("/pedidos/5"))
        assertEquals(RutaPedidos.Uno(Long.MAX_VALUE), interpretarRuta("/pedidos/${Long.MAX_VALUE}"))
    }

    @Test
    fun rutaConIdNoValido() {
        listOf("abc", "0", "-1", "+5", "1.5", "5a", "%35", "99999999999999999999").forEach { id ->
            assertEquals("id $id", RutaPedidos.Invalida, interpretarRuta("/pedidos/$id"))
        }
    }

    @Test
    fun rutasInvalidas() {
        listOf(null, "", "/", "clientes", "/clientes/5", "/pedidos/5/extra", "/Pedidos", "/pedido/5").forEach { ruta ->
            assertEquals("ruta $ruta", RutaPedidos.Invalida, interpretarRuta(ruta))
        }
    }

    // ---------- CSV ----------

    @Test
    fun csvConEncabezadoYFilas() {
        val csv = aCsv(COLUMNAS_PEDIDO, listOf(filaDePedido(pedido())))
        assertEquals(
            "_id,cliente,estado,productos,total,fecha,notas\n" +
                "7,María Soto,En preparación,\"2 Napolitana, 1 Agua mineral\",24002,2026-10-15,",
            csv
        )
    }

    @Test
    fun csvSinFilasSoloEncabezado() {
        assertEquals("_id,cliente", aCsv(listOf("_id", "cliente"), emptyList()))
    }

    @Test
    fun csvEscapaComasComillasYSaltos() {
        val csv = aCsv(
            listOf("a", "b", "c", "d"),
            listOf(listOf("Sin cebolla, bien cocida", "La \"especial\"", "Línea 1\nLínea 2", "Con\rretorno"))
        )
        assertEquals(
            "a,b,c,d\n" +
                "\"Sin cebolla, bien cocida\",\"La \"\"especial\"\"\",\"Línea 1\nLínea 2\",\"Con\rretorno\"",
            csv
        )
    }

    @Test
    fun csvNullQuedaVacioYNumerosTalCual() {
        assertEquals("a,b,c\n,12,1.5", aCsv(listOf("a", "b", "c"), listOf(listOf(null, 12L, 1.5))))
    }

    @Test
    fun csvConFilaDeOtroLargoFalla() {
        assertThrows(IllegalArgumentException::class.java) {
            aCsv(listOf("a", "b"), listOf(listOf("solo uno")))
        }
    }
}
