package com.example.pizzeriaapp

import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.ui.DetallePedido
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

// viewModelScope usa el hilo principal; en las pruebas se reemplaza por uno de prueba
// que controla el tiempo virtual (la primera carga tarda 2000 ms, las demás salen de la caché)
class ViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repositorio = PizzeriaRepositorio()

    @Before
    fun preparar() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun limpiar() {
        Dispatchers.resetMain()
    }

    @Test
    fun dosCargasALaVezCompartenLaPrimeraDemora() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)

        // El resumen parte en t=0
        viewModel.cargarResumen()
        runCurrent()
        assertTrue(viewModel.estado.cargando)
        assertEquals("Generando resumen...", viewModel.estado.mensaje)

        // Los pedidos parten en t=1000 y esperan la misma carga inicial
        advanceTimeBy(1000)
        viewModel.cargarPedidos()
        runCurrent()
        assertTrue(viewModel.estado.cargando)
        assertEquals("Cargando pedidos...", viewModel.estado.mensaje)

        // En t=1900 todavía no llega nada
        advanceTimeBy(900)
        runCurrent()
        assertNull(viewModel.estado.resumen)
        assertTrue(viewModel.estado.cargando)

        // En t=2000 terminan las dos y se apaga el indicador
        advanceTimeBy(100)
        runCurrent()
        assertNotNull(viewModel.estado.resumen)
        assertEquals(5, viewModel.estado.pedidos.size)
        assertFalse(viewModel.estado.cargando)
        assertEquals("", viewModel.estado.mensaje)
    }

    @Test
    fun volverAUnaPantallaNoRepiteLaDemora() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)

        viewModel.cargarResumen()
        advanceTimeBy(2001)
        runCurrent()
        assertEquals(2001, currentTime)

        // Pedidos, Clientes, Productos y de nuevo Inicio: todo sale de la caché al instante
        viewModel.cargarPedidos()
        viewModel.cargarClientes()
        viewModel.cargarProductos()
        viewModel.cargarResumen()
        runCurrent()

        assertEquals(2001, currentTime)
        assertEquals(5, viewModel.estado.pedidos.size)
        assertEquals(5, viewModel.estado.clientes.size)
        assertEquals(8, viewModel.estado.productos.size)
        assertFalse(viewModel.estado.cargando)
    }

    @Test
    fun dosViewModelsConElMismoRepositorioCompartenLaCache() = runTest(dispatcher) {
        PizzeriaViewModel(repositorio).cargarPedidos()
        advanceTimeBy(2001)
        runCurrent()

        val otro = PizzeriaViewModel(repositorio)
        otro.cargarClientes()
        runCurrent()

        assertEquals(2001, currentTime)
        assertEquals(5, otro.estado.clientes.size)
    }

    @Test
    fun losCambiosDelRepositorioLleganAlEstado() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)
        viewModel.cargarPedidos()
        advanceTimeBy(2001)
        runCurrent()

        // Agregar
        val nuevo = Pedido(Cliente("Pedro Lagos", "912345678", "pedro.lagos@correo.cl", "Av. Sur 100"), listOf(Carta.margarita))
        viewModel.agregarPedido(nuevo)
        runCurrent()
        assertEquals(6, viewModel.estado.pedidos.size)
        assertEquals(6, viewModel.estado.clientes.size)
        assertEquals("Pedro Lagos", viewModel.estado.resumen?.ultimoCliente)

        // Avanzar
        assertTrue(viewModel.avanzarEstado(nuevo.id))
        runCurrent()
        assertEquals(EstadoPedido.LISTO, viewModel.estado.pedidos.last().estado)

        // Cancelar (también si el cambio viene directo del repositorio, como desde un Service)
        assertTrue(repositorio.cancelarPedido(nuevo.id))
        runCurrent()
        assertEquals(EstadoPedido.CANCELADO, viewModel.estado.pedidos.last().estado)
    }

    @Test
    fun elSeguimientoSeActualizaAlAvanzarUnPedido() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)
        viewModel.cargarSeguimiento()
        advanceTimeBy(2001)
        runCurrent()

        assertEquals(4, viewModel.estado.repartidores.size)
        assertEquals(2, viewModel.estado.asignacion.porRepartidor.sumOf { it.pedidos.size })

        // Juan pasa de "Listo" a "En camino": ahora hay 3 pedidos en camino asignados
        val juan = viewModel.estado.pedidos.first { it.cliente.nombre == "Juan Pérez" }
        viewModel.avanzarEstado(juan.id)
        runCurrent()

        assertEquals(3, viewModel.estado.asignacion.porRepartidor.sumOf { it.pedidos.size })
    }

    // ---------- Detalle desde un enlace ----------

    @Test
    fun elDetalleEncuentraUnPedidoQueExiste() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)
        val id = repositorio.pedidos.value.first().id

        viewModel.cargarDetalle(id)
        runCurrent()
        assertEquals(DetallePedido.Buscando, viewModel.estado.detalle)
        assertTrue(viewModel.estado.cargando)

        advanceTimeBy(2001)
        runCurrent()
        val detalle = viewModel.estado.detalle as DetallePedido.Encontrado
        assertEquals(id, detalle.pedido.id)

        // Si el pedido cambia, el detalle muestra su versión nueva
        viewModel.cancelarPedido(id)
        runCurrent()
        assertEquals(EstadoPedido.CANCELADO, (viewModel.estado.detalle as DetallePedido.Encontrado).pedido.estado)
    }

    @Test
    fun unIdQueNoExisteDaNoEncontrado() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)
        viewModel.cargarDetalle(999_999)
        advanceTimeBy(2001)
        runCurrent()
        assertEquals(DetallePedido.NoEncontrado, viewModel.estado.detalle)
        assertFalse(viewModel.estado.cargando)
    }

    @Test
    fun unEnlaceInvalidoDaNoEncontradoAlInstante() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)
        viewModel.cargarDetalle(null)
        assertEquals(DetallePedido.NoEncontrado, viewModel.estado.detalle)
        assertEquals(0, currentTime)
    }

    @Test
    fun antesDeLaPrimeraCargaLosCambiosNoSeMuestranTodavia() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)
        runCurrent()

        repositorio.cancelarPedido(repositorio.pedidos.value.first().id)
        runCurrent()

        // Sigue vacío para que la pantalla muestre el indicador en la primera carga
        assertTrue(viewModel.estado.pedidos.isEmpty())

        viewModel.cargarPedidos()
        advanceTimeBy(2001)
        runCurrent()
        assertEquals(EstadoPedido.CANCELADO, viewModel.estado.pedidos.first().estado)
    }

    @Test
    fun laHoraDeSincronizacionLlegaAlEstado() = runTest(dispatcher) {
        val hora = LocalDateTime.of(2026, 12, 13, 14, 5)
        val repo = PizzeriaRepositorio(demoraSincronizacionMs = 0, reloj = { hora })
        val viewModel = PizzeriaViewModel(repo)
        runCurrent()
        assertNull(viewModel.estado.ultimaSincronizacion)

        // Como lo hace RedReceiver al conectarse a Wi-Fi
        repo.sincronizar()
        runCurrent()
        assertEquals(hora, viewModel.estado.ultimaSincronizacion)
    }
}
