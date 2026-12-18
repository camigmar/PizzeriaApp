package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.FiltroClientes
import com.example.pizzeriaapp.logica.FiltroPedidos
import com.example.pizzeriaapp.logica.OrdenClientes
import com.example.pizzeriaapp.logica.OrdenPedidos
import com.example.pizzeriaapp.logica.coincideBusqueda
import com.example.pizzeriaapp.logica.coincideTelefono
import com.example.pizzeriaapp.logica.filtrarClientes
import com.example.pizzeriaapp.logica.filtrarPedidos
import com.example.pizzeriaapp.logica.normalizarTexto
import com.example.pizzeriaapp.logica.ordenarPedidos
import com.example.pizzeriaapp.logica.textoCantidad
import com.example.pizzeriaapp.modelo.Bebidas
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// Búsqueda, filtros y orden de pedidos y clientes (funciones puras de logica/Filtros.kt)
class FiltrosTest {

    private val dia = LocalDate.of(2026, 12, 18)

    private val alvaro = Cliente("Álvaro Núñez", "+56 9 1111 2222", "", "Calle 1")
    private val bea = Cliente("beatriz Soto", "922223333", "", "Calle 2")
    private val nicolas = Cliente("Nicolás Muñoz", "933334444", "", "Calle 3")

    // Pedidos con ids fijos; estado, entrega y repartidor variados
    // 101: Álvaro, 1 Napolitana, despacho, en preparación (ayer)
    // 102: Beatriz, 3 Hawaianas + 1 Jugo, retiro, en camino con Ana
    // 103: Nicolás, 2 Napolitanas, despacho, en camino con Luis
    // 104: Álvaro, 1 Margarita, retiro, entregado (lo llevó Ana)
    private val p101 = Pedido(alvaro, listOf(Carta.napolitana), fecha = dia.minusDays(1), id = 101)
    private val p102 = Pedido(
        bea, listOf(Carta.hawaiana, Carta.hawaiana, Carta.hawaiana, Bebidas.jugoNatural),
        fecha = dia, id = 102, entrega = PreferenciaEntrega.RETIRO
    ).apply { avanzarA(EstadoPedido.EN_CAMINO); asignarRepartidor("Ana") }
    private val p103 = Pedido(nicolas, listOf(Carta.napolitana, Carta.napolitana), fecha = dia, id = 103)
        .apply { avanzarA(EstadoPedido.EN_CAMINO); asignarRepartidor("Luis") }
    private val p104 = Pedido(alvaro, listOf(Carta.margarita), fecha = dia, id = 104, entrega = PreferenciaEntrega.RETIRO)
        .apply { avanzarA(EstadoPedido.ENTREGADO); asignarRepartidor("Ana") }

    private val pedidos = listOf(p101, p102, p103, p104)

    private fun Pedido.avanzarA(destino: EstadoPedido) {
        while (estado != destino) cambiarEstado(estado.siguiente!!)
    }

    private fun ids(filtro: FiltroPedidos) = filtrarPedidos(pedidos, filtro).map { it.id }

    // ---------- Búsqueda de pedidos ----------

    @Test
    fun sinFiltroEstanTodosYElOrdenPorDefectoEsMasRecientes() {
        // Hoy primero (el creado después primero) y el de ayer al final
        assertEquals(listOf(104L, 103L, 102L, 101L), ids(FiltroPedidos()))
    }

    @Test
    fun buscaPorNombreSinImportarMayusculasNiTildes() {
        assertEquals(listOf(104L, 101L), ids(FiltroPedidos(busqueda = "alvaro")))
        assertEquals(listOf(103L), ids(FiltroPedidos(busqueda = "  MUNOZ ")))
        assertEquals(listOf(102L), ids(FiltroPedidos(busqueda = "Beatriz")))
    }

    @Test
    fun buscaPorProducto() {
        assertEquals(listOf(103L, 101L), ids(FiltroPedidos(busqueda = "napolitana")))
        assertEquals(listOf(102L), ids(FiltroPedidos(busqueda = "jugo")))
    }

    @Test
    fun buscaPorNumeroDePedido() {
        assertEquals(listOf(103L), ids(FiltroPedidos(busqueda = "103")))
        assertEquals(listOf(102L), ids(FiltroPedidos(busqueda = "#102")))
        assertEquals(listOf(104L), ids(FiltroPedidos(busqueda = "N° 104")))
        assertTrue(coincideBusqueda(p101, ""))
        assertFalse(coincideBusqueda(p101, "999"))
    }

    // ---------- Cada filtro por separado ----------

    @Test
    fun filtraPorVariosEstadosALaVez() {
        assertEquals(listOf(103L, 102L), ids(FiltroPedidos(estados = setOf(EstadoPedido.EN_CAMINO))))
        assertEquals(
            listOf(104L, 101L),
            ids(FiltroPedidos(estados = setOf(EstadoPedido.EN_PREPARACION, EstadoPedido.ENTREGADO)))
        )
        assertTrue(ids(FiltroPedidos(estados = setOf(EstadoPedido.CANCELADO))).isEmpty())
    }

    @Test
    fun filtraPorEntrega() {
        assertEquals(listOf(104L, 102L), ids(FiltroPedidos(entrega = PreferenciaEntrega.RETIRO)))
        assertEquals(listOf(103L, 101L), ids(FiltroPedidos(entrega = PreferenciaEntrega.DESPACHO)))
    }

    @Test
    fun filtraPorRepartidorIncluyendoLosYaEntregados() {
        assertEquals(listOf(104L, 102L), ids(FiltroPedidos(repartidor = "Ana")))
        assertEquals(listOf(103L), ids(FiltroPedidos(repartidor = "Luis")))
        assertTrue(ids(FiltroPedidos(repartidor = "Sofía")).isEmpty())
    }

    // ---------- Órdenes ----------

    @Test
    fun ordenPorMontoDeMayorAMenor() {
        val ordenados = ordenarPedidos(pedidos, OrdenPedidos.MONTO)
        assertEquals(listOf(102L, 103L), ordenados.take(2).map { it.id })
        val totales = ordenados.map { it.calcularTotal() }
        assertEquals(totales.sortedDescending(), totales)
    }

    @Test
    fun ordenPorClienteAlfabeticoEnEspanol() {
        // Á va con la A, la minúscula no va al final y la ñ no rompe el orden
        val nombres = ordenarPedidos(pedidos, OrdenPedidos.CLIENTE).map { it.cliente.nombre }
        assertEquals(listOf("Álvaro Núñez", "Álvaro Núñez", "beatriz Soto", "Nicolás Muñoz"), nombres)
        // Mismo cliente: por N° de pedido
        assertEquals(listOf(101L, 104L), ordenarPedidos(pedidos, OrdenPedidos.CLIENTE).take(2).map { it.id })
    }

    @Test
    fun ordenarNoCambiaLaListaOriginalYAceptaListasVacias() {
        val copia = pedidos.toList()
        OrdenPedidos.entries.forEach { ordenarPedidos(pedidos, it) }
        assertEquals(copia, pedidos)
        OrdenPedidos.entries.forEach { assertTrue(ordenarPedidos(emptyList(), it).isEmpty()) }
        assertTrue(filtrarPedidos(emptyList(), FiltroPedidos(busqueda = "x", estados = setOf(EstadoPedido.LISTO))).isEmpty())
    }

    // ---------- Combinados ----------

    @Test
    fun filtrosCombinadosSeSuman() {
        val filtro = FiltroPedidos(
            busqueda = "a",                                        // casi todos tienen "a"
            estados = setOf(EstadoPedido.EN_CAMINO, EstadoPedido.ENTREGADO),
            entrega = PreferenciaEntrega.RETIRO,
            repartidor = "Ana",
            orden = OrdenPedidos.MONTO
        )
        assertEquals(listOf(102L, 104L), ids(filtro))
        assertEquals(listOf(104L), ids(filtro.copy(busqueda = "margarita")))
        assertTrue(ids(filtro.copy(entrega = PreferenciaEntrega.DESPACHO)).isEmpty())
    }

    @Test
    fun alternarYLimpiarFiltros() {
        var filtro = FiltroPedidos()
        assertFalse(filtro.activo)

        filtro = filtro.alternarEstado(EstadoPedido.LISTO).alternarEstado(EstadoPedido.EN_CAMINO)
        assertEquals(setOf(EstadoPedido.LISTO, EstadoPedido.EN_CAMINO), filtro.estados)
        filtro = filtro.alternarEstado(EstadoPedido.LISTO)
        assertEquals(setOf(EstadoPedido.EN_CAMINO), filtro.estados)

        filtro = filtro.alternarEntrega(PreferenciaEntrega.RETIRO).alternarRepartidor("Ana")
            .copy(busqueda = "x", orden = OrdenPedidos.CLIENTE)
        assertTrue(filtro.activo)
        assertEquals(null, filtro.alternarEntrega(PreferenciaEntrega.RETIRO).entrega)   // tocar de nuevo la quita
        assertEquals(null, filtro.alternarRepartidor("Ana").repartidor)

        // Limpiar quita todo menos el orden (que no oculta pedidos)
        val limpio = filtro.limpiar()
        assertFalse(limpio.activo)
        assertEquals(FiltroPedidos(orden = OrdenPedidos.CLIENTE), limpio)
        assertFalse(FiltroPedidos(orden = OrdenPedidos.MONTO).activo)
    }

    // ---------- Clientes ----------

    private val clientes = listOf(nicolas, bea, alvaro)

    @Test
    fun telefonoSeEncuentraConMas56EspaciosOGuiones() {
        // Guardado como "+56 9 1111 2222"
        assertTrue(coincideTelefono(alvaro.contacto, "911112222"))
        assertTrue(coincideTelefono(alvaro.contacto, "+56 9 1111 2222"))
        assertTrue(coincideTelefono(alvaro.contacto, "56911112222"))
        assertTrue(coincideTelefono(alvaro.contacto, "1111-2222"))
        assertTrue(coincideTelefono(bea.contacto, "+56 9 2222 3333"))
        assertFalse(coincideTelefono(bea.contacto, "+56 9 1111 2222"))
        assertFalse(coincideTelefono(bea.contacto, "92"))       // muy corto: no busca por teléfono
        assertFalse(coincideTelefono(bea.contacto, "Soto"))
    }

    @Test
    fun buscarClientesPorNombreOTelefono() {
        fun nombres(texto: String) = filtrarClientes(clientes, pedidos, FiltroClientes(busqueda = texto)).map { it.cliente.nombre }
        assertEquals(listOf("Álvaro Núñez"), nombres("+56 9 1111 2222"))
        assertEquals(listOf("Nicolás Muñoz"), nombres("933 334 444"))
        assertEquals(listOf("Nicolás Muñoz"), nombres("nicolas"))
        assertEquals(listOf("beatriz Soto"), nombres("SOTO"))
        assertTrue(nombres("Pedro").isEmpty())
        assertEquals(3, nombres("").size)
    }

    @Test
    fun ordenarClientesPorNombreOPorPedidos() {
        val porNombre = filtrarClientes(clientes, pedidos, FiltroClientes())
        assertEquals(listOf("Álvaro Núñez", "beatriz Soto", "Nicolás Muñoz"), porNombre.map { it.cliente.nombre })
        assertEquals(listOf(2, 1, 1), porNombre.map { it.pedidos })

        // Más pedidos primero; empate por nombre
        val porPedidos = filtrarClientes(clientes, pedidos, FiltroClientes(orden = OrdenClientes.PEDIDOS))
        assertEquals(listOf("Álvaro Núñez", "beatriz Soto", "Nicolás Muñoz"), porPedidos.map { it.cliente.nombre })

        val conNuevo = clientes + Cliente("Zoe Lagos", "944445555", "", "Calle 4")
        val conPedidos = pedidos + Pedido(conNuevo.last(), listOf(Carta.margarita), id = 105) +
            Pedido(conNuevo.last(), listOf(Carta.margarita), id = 106) + Pedido(conNuevo.last(), listOf(Carta.margarita), id = 107)
        assertEquals("Zoe Lagos", filtrarClientes(conNuevo, conPedidos, FiltroClientes(orden = OrdenClientes.PEDIDOS)).first().cliente.nombre)
        // Un cliente sin pedidos aparece con 0
        assertEquals(0, filtrarClientes(conNuevo, pedidos, FiltroClientes(busqueda = "zoe")).single().pedidos)
    }

    @Test
    fun busquedaYOrdenDeClientesCombinados() {
        val filtro = FiltroClientes(busqueda = "o", orden = OrdenClientes.PEDIDOS)  // los tres tienen "o"
        assertEquals("Álvaro Núñez", filtrarClientes(clientes, pedidos, filtro).first().cliente.nombre)
        assertTrue(filtrarClientes(emptyList(), emptyList(), filtro).isEmpty())
        assertTrue(FiltroClientes(busqueda = " x").activo)
        assertFalse(FiltroClientes(busqueda = "  ").activo)
    }

    // ---------- Auxiliares ----------

    @Test
    fun normalizarTextoYContador() {
        assertEquals("munoz", normalizarTexto("  Muñoz "))
        assertEquals("alvaro", normalizarTexto("ÁLVARO"))
        assertEquals("1 pedido", textoCantidad(1, "pedido", "pedidos"))
        assertEquals("0 pedidos", textoCantidad(0, "pedido", "pedidos"))
        assertEquals("7 clientes", textoCantidad(7, "cliente", "clientes"))
    }
}
