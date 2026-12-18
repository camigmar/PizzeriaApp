package com.example.pizzeriaapp

import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.logica.DatosEjemplo
import com.example.pizzeriaapp.logica.ErrorGestion
import com.example.pizzeriaapp.logica.OrdenClientes
import com.example.pizzeriaapp.logica.OrdenPedidos
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega
import com.example.pizzeriaapp.modelo.TamanoPizza
import com.example.pizzeriaapp.modelo.TipoEvento
import com.example.pizzeriaapp.ui.DetallePedido
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
@OptIn(ExperimentalCoroutinesApi::class)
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

    // ---------- Agregar, editar y eliminar (con aviso para el Snackbar) ----------

    // ViewModel con clientes y pedidos ya cargados (pasó la demora inicial)
    private fun TestScope.viewModelCargado(): PizzeriaViewModel {
        val viewModel = PizzeriaViewModel(repositorio)
        viewModel.cargarClientes()
        viewModel.cargarPedidos()
        advanceTimeBy(2001)
        runCurrent()
        return viewModel
    }

    @Test
    fun agregarClienteLlegaALaListaYAvisa() = runTest(dispatcher) {
        val viewModel = viewModelCargado()

        assertTrue(viewModel.agregarCliente(Cliente("Pedro Lagos", "911112222", "", "Av. Sur 100", "Masa delgada")))
        runCurrent()

        assertEquals(6, viewModel.estado.clientes.size)
        assertEquals(6, viewModel.estado.resumen?.totalClientes)
        assertEquals("Cliente Pedro Lagos agregado", viewModel.estado.aviso?.texto)
    }

    @Test
    fun unErrorDelRepositorioLlegaComoAvisoSinCaerse() = runTest(dispatcher) {
        val viewModel = viewModelCargado()

        // Teléfono de María
        assertFalse(viewModel.agregarCliente(Cliente("Otra", "987654321", "", "Calle 1")))
        assertEquals("Ya hay un cliente con ese teléfono: María Soto", viewModel.estado.aviso?.texto)

        // Ids que no existen
        assertFalse(viewModel.eliminarCliente(-1))
        assertEquals(ErrorGestion.ClienteNoExiste.mensaje, viewModel.estado.aviso?.texto)
        assertFalse(viewModel.eliminarPedido(-1))
        assertEquals(ErrorGestion.PedidoNoExiste.mensaje, viewModel.estado.aviso?.texto)
        assertFalse(viewModel.editarPedido(Pedido(DatosEjemplo.clienteMaria, listOf(Carta.margarita), id = -1)))
        assertEquals(ErrorGestion.PedidoNoExiste.mensaje, viewModel.estado.aviso?.texto)
    }

    @Test
    fun cadaAvisoTieneSuIdYSeBorraAlMostrarlo() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        viewModel.mostrarAviso("Hola")
        val primero = viewModel.estado.aviso!!
        viewModel.mostrarAviso("Hola")
        val segundo = viewModel.estado.aviso!!
        assertTrue(primero.id != segundo.id)

        // Un aviso viejo no borra el nuevo
        viewModel.avisoMostrado(primero.id)
        assertEquals(segundo, viewModel.estado.aviso)
        viewModel.avisoMostrado(segundo.id)
        assertNull(viewModel.estado.aviso)
    }

    @Test
    fun editarYEliminarClienteSeReflejanEnElEstado() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        val juan = viewModel.estado.clientes.first { it.nombre == "Juan Pérez" }

        assertTrue(viewModel.editarCliente(Cliente("Juan Pablo", juan.contacto, juan.correo, juan.direccion, "", juan.id)))
        runCurrent()
        assertEquals("Juan Pablo", viewModel.buscarCliente(juan.id)?.nombre)
        assertEquals("Juan Pablo", viewModel.estado.pedidos.first { it.cliente.id == juan.id }.cliente.nombre)

        // Juan tiene un pedido "Listo" (pendiente): no se elimina y se explica por qué
        assertFalse(viewModel.eliminarCliente(juan.id))
        assertTrue(viewModel.estado.aviso!!.texto.startsWith("No se puede eliminar"))

        viewModel.cancelarPedido(viewModel.estado.pedidos.first { it.cliente.id == juan.id }.id)
        assertTrue(viewModel.eliminarCliente(juan.id))
        runCurrent()
        assertEquals(4, viewModel.estado.clientes.size)
        assertEquals("Cliente Juan Pablo eliminado", viewModel.estado.aviso?.texto)
    }

    @Test
    fun editarYEliminarPedidoSegunSuEstado() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        val enPreparacion = viewModel.estado.pedidos.first { it.estado == EstadoPedido.EN_PREPARACION }
        val enCamino = viewModel.estado.pedidos.first { it.estado == EstadoPedido.EN_CAMINO }

        val editado = Pedido(enPreparacion.cliente, listOf(Carta.napolitana), id = enPreparacion.id, tamano = TamanoPizza.FAMILIAR)
        assertTrue(viewModel.editarPedido(editado))
        runCurrent()
        assertEquals(TamanoPizza.FAMILIAR, viewModel.estado.pedidos.first { it.id == enPreparacion.id }.tamano)
        assertEquals("Pedido N° ${enPreparacion.id} actualizado", viewModel.estado.aviso?.texto)

        assertFalse(viewModel.editarPedido(Pedido(enCamino.cliente, listOf(Carta.napolitana), id = enCamino.id)))
        assertTrue(viewModel.estado.aviso!!.texto.contains("no se puede editar"))
        assertFalse(viewModel.eliminarPedido(enCamino.id))
        assertEquals(ErrorGestion.PedidoEnCamino.mensaje, viewModel.estado.aviso?.texto)

        assertTrue(viewModel.eliminarPedido(enPreparacion.id))
        runCurrent()
        assertEquals(4, viewModel.estado.pedidos.size)
    }

    @Test
    fun datosListosSoloDespuesDeLaPrimeraCarga() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(repositorio)
        viewModel.cargarClientes()
        runCurrent()
        assertFalse(viewModel.estado.datosListos)
        advanceTimeBy(2001)
        runCurrent()
        assertTrue(viewModel.estado.datosListos)
    }

    // ---------- Filtros y orden (calculados en el ViewModel) ----------

    @Test
    fun losFiltrosDePedidosSeAplicanYSeLimpian() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        assertEquals(5, viewModel.estado.pedidosFiltrados.size)

        viewModel.alternarEstadoFiltro(EstadoPedido.EN_CAMINO)
        assertEquals(2, viewModel.estado.pedidosFiltrados.size)
        assertTrue(viewModel.estado.pedidosFiltrados.all { it.estado == EstadoPedido.EN_CAMINO })

        viewModel.buscarPedidos("valentina")
        assertEquals(listOf("Valentina Díaz"), viewModel.estado.pedidosFiltrados.map { it.cliente.nombre })

        viewModel.ordenarPedidos(OrdenPedidos.MONTO)
        viewModel.limpiarFiltrosPedidos()
        assertEquals(5, viewModel.estado.pedidosFiltrados.size)
        assertEquals(OrdenPedidos.MONTO, viewModel.estado.filtroPedidos.orden)   // el orden se mantiene
        val totales = viewModel.estado.pedidosFiltrados.map { it.calcularTotal() }
        assertEquals(totales.sortedDescending(), totales)
    }

    @Test
    fun ningunPedidoCoincideDejaLaListaVaciaSinCaerse() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        viewModel.buscarPedidos("no existe nadie así")
        assertTrue(viewModel.estado.pedidosFiltrados.isEmpty())
        assertTrue(viewModel.estado.filtroPedidos.activo)
        assertEquals(5, viewModel.estado.pedidos.size)
    }

    @Test
    fun losFiltrosSeMantienenCuandoCambianLosPedidos() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        viewModel.alternarEstadoFiltro(EstadoPedido.EN_PREPARACION)
        assertEquals(2, viewModel.estado.pedidosFiltrados.size)

        // Un pedido nuevo (en preparación) entra solo a la lista filtrada, sin recargar
        viewModel.agregarPedido(Pedido(Cliente("Pedro Lagos", "911112222", "", "Av. Sur 100"), listOf(Carta.margarita)))
        runCurrent()
        assertEquals(3, viewModel.estado.pedidosFiltrados.size)

        // Al avanzar uno sale del filtro
        viewModel.avanzarEstado(viewModel.estado.pedidosFiltrados.first().id)
        runCurrent()
        assertEquals(2, viewModel.estado.pedidosFiltrados.size)
        assertEquals(setOf(EstadoPedido.EN_PREPARACION), viewModel.estado.filtroPedidos.estados)
    }

    @Test
    fun filtrarPorRepartidorYOpcionesDisponibles() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        val opciones = viewModel.estado.repartidoresEnPedidos
        assertTrue(opciones.isNotEmpty())
        assertEquals(opciones.sorted(), opciones)

        viewModel.alternarRepartidorFiltro(opciones.first())
        assertTrue(viewModel.estado.pedidosFiltrados.all { it.repartidor == opciones.first() })
        viewModel.alternarEntregaFiltro(PreferenciaEntrega.RETIRO)   // ninguno de ejemplo es retiro
        assertTrue(viewModel.estado.pedidosFiltrados.isEmpty())
        viewModel.alternarEntregaFiltro(PreferenciaEntrega.RETIRO)
        assertTrue(viewModel.estado.pedidosFiltrados.isNotEmpty())
    }

    @Test
    fun buscarYOrdenarClientes() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        assertEquals(5, viewModel.estado.clientesFiltrados.size)
        assertEquals("Carla Rojas", viewModel.estado.clientesFiltrados.first().cliente.nombre)   // A–Z

        // Teléfono de María (987654321) escrito con +56 y espacios
        viewModel.buscarClientes("+56 9 8765 4321")
        assertEquals(listOf("María Soto"), viewModel.estado.clientesFiltrados.map { it.cliente.nombre })

        viewModel.buscarClientes("")
        viewModel.agregarPedido(Pedido(viewModel.estado.clientes.first { it.nombre == "Juan Pérez" }, listOf(Carta.margarita)))
        runCurrent()
        viewModel.ordenarClientes(OrdenClientes.PEDIDOS)
        assertEquals("Juan Pérez", viewModel.estado.clientesFiltrados.first().cliente.nombre)
        assertEquals(2, viewModel.estado.clientesFiltrados.first().pedidos)
    }

    @Test
    fun laListaFiltradaNoSeRecalculaSiNoCambiaNadaDeLoQueDepende() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        val antes = viewModel.estado.pedidosFiltrados
        viewModel.mostrarAviso("Hola")          // cambia el estado, pero no los pedidos ni el filtro
        viewModel.buscarClientes("maria")      // cambia otro filtro
        assertTrue(antes === viewModel.estado.pedidosFiltrados)
    }

    // ---------- Historial y actividad en vivo ----------

    @Test
    fun elHistorialDelDetalleSeActualizaSoloAlCambiarElEstado() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        val id = viewModel.estado.pedidos.first { it.estado == EstadoPedido.EN_PREPARACION }.id
        viewModel.cargarDetalle(id)
        runCurrent()
        assertEquals(listOf(TipoEvento.CREADO), viewModel.estado.historial.map { it.tipo })

        // Otro lugar de la app (otra Activity) avanza el pedido en el repositorio compartido
        repositorio.avanzarEstado(id)
        runCurrent()

        assertEquals(EstadoPedido.LISTO, (viewModel.estado.detalle as DetallePedido.Encontrado).pedido.estado)
        assertEquals(TipoEvento.ESTADO_CAMBIADO, viewModel.estado.historial.first().tipo)   // más reciente primero
        assertEquals("Pasó de En preparación a Listo", viewModel.estado.historial.first().detalle)
    }

    @Test
    fun laActividadSeAgrupaPorDiaYSeActualizaSola() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        runCurrent()
        val antes = viewModel.estado.actividad.sumOf { it.second.size }
        assertTrue(antes > 0)

        repositorio.cancelarPedido(viewModel.estado.pedidos.first { it.estado == EstadoPedido.LISTO }.id)
        runCurrent()
        assertEquals(antes + 1, viewModel.estado.actividad.sumOf { it.second.size })
        assertEquals(TipoEvento.CANCELADO, viewModel.estado.actividad.first().second.first().tipo)
    }

    @Test
    fun sinEventosLaActividadQuedaVacia() = runTest(dispatcher) {
        val viewModel = PizzeriaViewModel(PizzeriaRepositorio(historialDeEjemplo = false))
        runCurrent()
        assertTrue(viewModel.estado.eventos.isEmpty())
        assertTrue(viewModel.estado.actividad.isEmpty())
        assertTrue(viewModel.estado.historial.isEmpty())
    }

    @Test
    fun detalleDeUnIdInexistenteNoSeCae() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        viewModel.cargarDetalle(-5)
        runCurrent()
        assertEquals(DetallePedido.NoEncontrado, viewModel.estado.detalle)
        assertTrue(viewModel.estado.historial.isEmpty())
        viewModel.cargarDetalle(null)
        assertEquals(DetallePedido.NoEncontrado, viewModel.estado.detalle)
    }

    @Test
    fun asignarRepartidorDesdeElViewModelAvisa() = runTest(dispatcher) {
        val viewModel = viewModelCargado()
        val enCamino = viewModel.estado.pedidos.first { it.estado == EstadoPedido.EN_CAMINO }
        val otro = listOf("Ana", "Luis", "Sofía").first { it != enCamino.repartidor }

        assertTrue(viewModel.asignarRepartidor(enCamino.id, otro))
        assertEquals("Pedido N° ${enCamino.id}: lo lleva $otro", viewModel.estado.aviso?.texto)
        assertFalse(viewModel.asignarRepartidor(-1, otro))
        assertEquals(ErrorGestion.PedidoNoExiste.mensaje, viewModel.estado.aviso?.texto)
    }
}
