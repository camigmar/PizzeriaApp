package com.example.pizzeriaapp

import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.logica.DatosEjemplo
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Categoria
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import kotlinx.coroutines.async
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

// runTest salta el delay(2000) con tiempo virtual, así la prueba no espera de verdad;
// currentTime dice cuánto tiempo virtual pasó
@OptIn(ExperimentalCoroutinesApi::class)
class RepositorioTest {

    private val repositorio = PizzeriaRepositorio()
    private val pedro = Cliente("Pedro Lagos", "912345678", "pedro.lagos@correo.cl", "Av. Sur 100")

    // Ids de los pedidos de ejemplo, según su estado inicial
    private fun idCon(estado: EstadoPedido): Long = repositorio.pedidos.value.first { it.estado == estado }.id

    // ---------- Carga y caché ----------

    // Los clientes ya no se derivan de los pedidos: salen de la lista propia del repositorio
    // (iniciada con DatosEjemplo.crearClientes, los mismos clientes de los pedidos de ejemplo)
    @Test
    fun resumenCoincideConDatosEjemplo() = runTest {
        val pedidos = DatosEjemplo.crearPedidosDelDia()
        val clientes = DatosEjemplo.crearClientes()

        val resumen = repositorio.cargarResumen()

        assertEquals(clientes.size, resumen.totalClientes)
        assertEquals(pedidos.size, resumen.totalPedidos)
        assertEquals(clientes.last().nombre, resumen.ultimoCliente)
        assertEquals("Valentina Díaz", resumen.ultimoCliente)
    }

    @Test
    fun cargaPedidosYClientesDelDia() = runTest {
        assertEquals(5, repositorio.cargarPedidos().size)
        assertEquals(5, repositorio.cargarClientes().size)
    }

    @Test
    fun cargaProductosPizzasYLuegoBebidas() = runTest {
        val productos = repositorio.cargarProductos()
        assertEquals(DatosEjemplo.carta + DatosEjemplo.menuBebidas, productos)
        assertEquals(5, productos.count { it.categoria == Categoria.PIZZA })
        assertEquals(3, productos.count { it.categoria == Categoria.BEBIDA })
    }

    @Test
    fun laDemoraOcurreSoloLaPrimeraVez() = runTest {
        assertFalse(repositorio.datosEnCache)

        repositorio.cargarResumen()
        assertEquals(2000, currentTime)
        assertTrue(repositorio.datosEnCache)

        // Volver a Inicio, Pedidos, Clientes o Productos ya no espera
        repositorio.cargarResumen()
        repositorio.cargarPedidos()
        repositorio.cargarClientes()
        repositorio.cargarProductos()
        assertEquals(2000, currentTime)
    }

    @Test
    fun dosCargasALaVezEsperanUnaSolaDemora() = runTest {
        val pedidos = async { repositorio.cargarPedidos() }
        val clientes = async { repositorio.cargarClientes() }

        assertEquals(5, pedidos.await().size)
        assertEquals(5, clientes.await().size)
        assertEquals(2000, currentTime)
    }

    @Test
    fun losPedidosDeEjemploUsanLosClientesDeLaLista() = runTest {
        val clientes = repositorio.cargarClientes()
        assertEquals(clientes, repositorio.cargarPedidos().map { it.cliente })
        assertEquals(clientes.map { it.id }, repositorio.pedidos.value.map { it.cliente.id })
    }

    // Un pedido con un cliente nuevo (teléfono no registrado) lo agrega a la lista de clientes
    @Test
    fun laCacheDevuelveLosCambiosHechos() = runTest {
        repositorio.cargarPedidos()
        repositorio.agregarPedido(Pedido(pedro, listOf(Carta.margarita)))

        assertEquals(6, repositorio.cargarPedidos().size)
        assertEquals("Pedro Lagos", repositorio.cargarResumen().ultimoCliente)
        assertEquals(6, repositorio.cargarClientes().size)
    }

    // ---------- Ids y búsqueda ----------

    @Test
    fun losPedidosDeEjemploTienenIdsDistintos() {
        val ids = repositorio.pedidos.value.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun buscarPedidoPorId() {
        val primero = repositorio.pedidos.value.first()
        assertSame(primero, repositorio.buscarPedido(primero.id))
        assertNull(repositorio.buscarPedido(-1))
    }

    // ---------- Agregar ----------

    @Test
    fun agregarPedidoLoDejaAlFinalDelStateFlow() {
        val nuevo = Pedido(pedro, listOf(Carta.margarita))

        repositorio.agregarPedido(nuevo)

        assertEquals(6, repositorio.pedidos.value.size)
        assertSame(nuevo, repositorio.pedidos.value.last())
        assertSame(nuevo, repositorio.buscarPedido(nuevo.id))
    }

    @Test
    fun noSeAgregaUnPedidoConIdRepetido() {
        val nuevo = Pedido(pedro, listOf(Carta.margarita))
        repositorio.agregarPedido(nuevo)

        assertThrows(IllegalArgumentException::class.java) { repositorio.agregarPedido(nuevo) }
        assertEquals(6, repositorio.pedidos.value.size)
    }

    // ---------- Avanzar ----------

    @Test
    fun avanzarEstadoPasaAlSiguienteSinCambiarElOriginal() {
        val id = idCon(EstadoPedido.LISTO)
        val original = repositorio.buscarPedido(id)!!
        val listaAnterior = repositorio.pedidos.value

        assertTrue(repositorio.avanzarEstado(id))

        val actualizado = repositorio.buscarPedido(id)!!
        assertEquals(EstadoPedido.EN_CAMINO, actualizado.estado)
        assertEquals(id, actualizado.id)
        // Se reemplaza por una copia: la lista y el pedido anteriores no cambian
        assertNotSame(original, actualizado)
        assertEquals(EstadoPedido.LISTO, original.estado)
        assertNotSame(listaAnterior, repositorio.pedidos.value)
        // La posición en la lista se mantiene
        assertEquals(listaAnterior.indexOf(original), repositorio.pedidos.value.indexOf(actualizado))
    }

    @Test
    fun avanzarHastaEntregadoYNoMas() {
        val id = idCon(EstadoPedido.EN_PREPARACION)

        assertTrue(repositorio.avanzarEstado(id))
        assertTrue(repositorio.avanzarEstado(id))
        assertTrue(repositorio.avanzarEstado(id))
        assertEquals(EstadoPedido.ENTREGADO, repositorio.buscarPedido(id)?.estado)

        val listaAnterior = repositorio.pedidos.value
        assertFalse(repositorio.avanzarEstado(id))
        assertSame(listaAnterior, repositorio.pedidos.value)
    }

    @Test
    fun avanzarUnIdQueNoExisteDevuelveFalse() {
        assertFalse(repositorio.avanzarEstado(-1))
    }

    // ---------- Cancelar ----------

    @Test
    fun cancelarUnPedidoPendiente() {
        val id = idCon(EstadoPedido.EN_CAMINO)

        assertTrue(repositorio.cancelarPedido(id))

        assertEquals(EstadoPedido.CANCELADO, repositorio.buscarPedido(id)?.estado)
        // Un pedido cancelado no avanza ni se vuelve a cancelar
        assertFalse(repositorio.avanzarEstado(id))
        assertFalse(repositorio.cancelarPedido(id))
        assertEquals(EstadoPedido.CANCELADO, repositorio.buscarPedido(id)?.estado)
    }

    @Test
    fun noSeCancelaUnPedidoEntregado() {
        val id = idCon(EstadoPedido.EN_CAMINO)
        repositorio.avanzarEstado(id)

        assertFalse(repositorio.cancelarPedido(id))
        assertEquals(EstadoPedido.ENTREGADO, repositorio.buscarPedido(id)?.estado)
    }

    @Test
    fun cancelarUnIdQueNoExisteDevuelveFalse() {
        assertFalse(repositorio.cancelarPedido(-1))
    }

    // ---------- Sincronización ----------

    private val horaFija = LocalDateTime.of(2026, 12, 13, 14, 5)

    @Test
    fun sinSincronizarLaHoraEsNull() {
        assertNull(PizzeriaRepositorio().ultimaSincronizacion.value)
    }

    @Test
    fun sincronizarDevuelveLosPendientesYRegistraLaHora() = runTest {
        val repo = PizzeriaRepositorio(demoraSincronizacionMs = 1000, reloj = { horaFija })
        val pendientes = repo.pedidos.value.count { it.estado.esPendiente }

        assertEquals(pendientes, repo.sincronizar())
        assertEquals(horaFija, repo.ultimaSincronizacion.value)
        assertEquals(1000L, currentTime)   // la demora simulada, en tiempo virtual
    }

    @Test
    fun sincronizarNoCuentaEntregadosNiCancelados() = runTest {
        val repo = PizzeriaRepositorio(reloj = { horaFija })
        val total = repo.pedidos.value.size
        val enCamino = repo.pedidos.value.first { it.estado == EstadoPedido.EN_CAMINO }.id
        val enPreparacion = repo.pedidos.value.first { it.estado == EstadoPedido.EN_PREPARACION }.id

        assertTrue(repo.avanzarEstado(enCamino))        // -> Entregado
        assertTrue(repo.cancelarPedido(enPreparacion))  // -> Cancelado

        assertEquals(total - 2, repo.sincronizar())
    }

    @Test
    fun sincronizarCuentaLosPedidosNuevos() = runTest {
        val repo = PizzeriaRepositorio(reloj = { horaFija })
        val antes = repo.sincronizar()
        repo.agregarPedido(Pedido(pedro, listOf(Carta.napolitana)))
        assertEquals(antes + 1, repo.sincronizar())
    }

    @Test
    fun cadaSincronizacionActualizaLaHora() = runTest {
        var hora = horaFija
        val repo = PizzeriaRepositorio(reloj = { hora })
        repo.sincronizar()
        hora = horaFija.plusMinutes(30)
        repo.sincronizar()
        assertEquals(LocalDateTime.of(2026, 12, 13, 14, 35), repo.ultimaSincronizacion.value)
    }

    @Test
    fun sincronizarNoCambiaLosPedidos() = runTest {
        val repo = PizzeriaRepositorio(reloj = { horaFija })
        val antes = repo.pedidos.value
        repo.sincronizar()
        assertSame(antes, repo.pedidos.value)
    }
}
