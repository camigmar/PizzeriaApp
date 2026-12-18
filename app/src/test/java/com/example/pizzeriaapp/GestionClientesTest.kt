package com.example.pizzeriaapp

import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.logica.ErrorGestion
import com.example.pizzeriaapp.logica.Resultado
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

// Agregar, editar y eliminar clientes en el repositorio (lista propia, no derivada de los pedidos)
class GestionClientesTest {

    private val repositorio = PizzeriaRepositorio()

    private fun cliente(nombre: String) = repositorio.clientes.value.first { it.nombre == nombre }

    private fun pedidoDe(nombre: String) = repositorio.pedidos.value.first { it.cliente.nombre == nombre }

    private fun nuevo(telefono: String = "911112222") =
        Cliente("Pedro Lagos", telefono, "", "Av. Sur 100", "Masa gruesa")

    private fun error(resultado: Resultado<*>): ErrorGestion = (resultado as Resultado.Error).error

    // ---------- Lista inicial ----------

    @Test
    fun losClientesIniciansConLosDeEjemploYLosPedidosLosReferencian() {
        assertEquals(5, repositorio.clientes.value.size)
        // Cada pedido de ejemplo apunta al mismo cliente de la lista (mismo id)
        for (pedido in repositorio.pedidos.value) {
            assertSame(pedido.cliente, repositorio.buscarCliente(pedido.cliente.id))
        }
        assertEquals("Sin cebolla", cliente("María Soto").preferencias)
    }

    // ---------- Agregar ----------

    @Test
    fun agregarClienteLoDejaAlFinal() {
        val resultado = repositorio.agregarCliente(nuevo())

        val agregado = (resultado as Resultado.Exito).valor
        assertEquals(6, repositorio.clientes.value.size)
        assertEquals(agregado, repositorio.clientes.value.last())
        assertEquals("Masa gruesa", repositorio.buscarCliente(agregado.id)?.preferencias)
    }

    @Test
    fun elTelefonoSeGuardaEnSuFormaUnica() {
        val resultado = repositorio.agregarCliente(nuevo(telefono = "+56 9 1111 2222"))
        assertEquals("911112222", (resultado as Resultado.Exito).valor.contacto)
    }

    @Test
    fun noSeAgregaUnTelefonoRepetido() {
        // María tiene 987654321; escrito con +56 y espacios es el mismo número
        val resultado = repositorio.agregarCliente(nuevo(telefono = "+56 9 8765 4321"))

        assertEquals(ErrorGestion.TelefonoDuplicado("María Soto"), error(resultado))
        assertEquals(5, repositorio.clientes.value.size)
    }

    @Test
    fun noSeAgreganDatosInvalidos() {
        val resultado = repositorio.agregarCliente(Cliente("P", "123", "", ""))
        assertTrue(error(resultado) is ErrorGestion.DatosInvalidos)
        assertEquals(5, repositorio.clientes.value.size)
    }

    @Test
    fun unPedidoNuevoRegistraASuCliente() {
        repositorio.agregarPedido(Pedido(nuevo(), listOf(Carta.margarita)))
        assertEquals(6, repositorio.clientes.value.size)
        assertEquals("Pedro Lagos", repositorio.clientes.value.last().nombre)
    }

    @Test
    fun unPedidoConElTelefonoDeUnClienteUsaEseCliente() {
        val maria = cliente("María Soto")
        val conOtroNombre = Cliente("Mari", "987654321", "", "Otra calle 1")
        repositorio.agregarPedido(Pedido(conOtroNombre, listOf(Carta.margarita)))

        assertEquals(5, repositorio.clientes.value.size)
        assertSame(maria, repositorio.pedidos.value.last().cliente)
    }

    // ---------- Editar ----------

    @Test
    fun editarClienteCambiaSusDatosYLosDeSusPedidos() {
        val juan = cliente("Juan Pérez")
        val editado = Cliente("Juan Pablo Pérez", juan.contacto, juan.correo, "Av. Matta 999", "Sin queso", juan.id)

        val resultado = repositorio.editarCliente(editado)

        assertTrue(resultado is Resultado.Exito)
        assertEquals("Av. Matta 999", repositorio.buscarCliente(juan.id)?.direccion)
        assertEquals(5, repositorio.clientes.value.size)
        // Su pedido ahora muestra el nombre nuevo, con el mismo estado
        val pedido = repositorio.pedidos.value.first { it.cliente.id == juan.id }
        assertEquals("Juan Pablo Pérez", pedido.cliente.nombre)
        assertEquals(EstadoPedido.LISTO, pedido.estado)
    }

    @Test
    fun editarConservandoSuPropioTelefonoNoEsDuplicado() {
        val juan = cliente("Juan Pérez")
        val editado = Cliente(juan.nombre, "+56976543210", juan.correo, juan.direccion, "", juan.id)
        assertTrue(repositorio.editarCliente(editado) is Resultado.Exito)
    }

    @Test
    fun editarConElTelefonoDeOtroClienteFalla() {
        val juan = cliente("Juan Pérez")
        val editado = Cliente(juan.nombre, "987654321", juan.correo, juan.direccion, "", juan.id)

        assertEquals(ErrorGestion.TelefonoDuplicado("María Soto"), error(repositorio.editarCliente(editado)))
        assertEquals("976543210", repositorio.buscarCliente(juan.id)?.contacto)
    }

    @Test
    fun editarUnClienteQueNoExisteDevuelveError() {
        val fantasma = Cliente("Nadie", "911112222", "", "Calle 1", id = -1)
        assertEquals(ErrorGestion.ClienteNoExiste, error(repositorio.editarCliente(fantasma)))
    }

    // ---------- Eliminar ----------

    @Test
    fun noSeEliminaUnClienteConPedidosPendientes() {
        val diego = cliente("Diego Muñoz")   // su pedido está "En preparación"

        val resultado = repositorio.eliminarCliente(diego.id)

        assertEquals(ErrorGestion.ClienteConPendientes(1), error(resultado))
        assertTrue(error(resultado).mensaje.contains("1 pedido pendiente"))
        assertNotNull(repositorio.buscarCliente(diego.id))
    }

    @Test
    fun seEliminaSiSusPedidosEstanEntregadosOCancelados() {
        val carla = cliente("Carla Rojas")
        val diego = cliente("Diego Muñoz")
        repositorio.avanzarEstado(pedidoDe("Carla Rojas").id)     // En camino -> Entregado
        repositorio.cancelarPedido(pedidoDe("Diego Muñoz").id)    // -> Cancelado

        assertTrue(repositorio.eliminarCliente(carla.id) is Resultado.Exito)
        assertTrue(repositorio.eliminarCliente(diego.id) is Resultado.Exito)

        assertNull(repositorio.buscarCliente(carla.id))
        assertEquals(3, repositorio.clientes.value.size)
        // Los pedidos se conservan con los datos del cliente
        assertEquals(5, repositorio.pedidos.value.size)
        assertEquals("Carla Rojas", repositorio.pedidos.value.first { it.cliente.id == carla.id }.cliente.nombre)
    }

    @Test
    fun seEliminaUnClienteSinPedidos() {
        val agregado = (repositorio.agregarCliente(nuevo()) as Resultado.Exito).valor
        assertTrue(repositorio.eliminarCliente(agregado.id) is Resultado.Exito)
        assertEquals(5, repositorio.clientes.value.size)
    }

    @Test
    fun eliminarUnIdQueNoExisteDevuelveError() {
        assertEquals(ErrorGestion.ClienteNoExiste, error(repositorio.eliminarCliente(-1)))
    }

    @Test
    fun losClientesYaNoDependenDeLosPedidos() {
        // Antes se derivaban de los pedidos: al eliminar el pedido el cliente desaparecía
        val maria = pedidoDe("María Soto")
        assertTrue(repositorio.eliminarPedido(maria.id) is Resultado.Exito)
        assertEquals(5, repositorio.clientes.value.size)
    }
}
