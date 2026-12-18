package com.example.pizzeriaapp

import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.logica.ErrorGestion
import com.example.pizzeriaapp.logica.Resultado
import com.example.pizzeriaapp.modelo.Bebidas
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega
import com.example.pizzeriaapp.modelo.TamanoPizza
import com.example.pizzeriaapp.ui.FormularioPedido
import com.example.pizzeriaapp.ui.agruparPorEstado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// Editar y eliminar pedidos según su estado, recargos de tamaño y extras, y agrupación por estado
class GestionPedidosTest {

    private val delta = 0.001
    private val repositorio = PizzeriaRepositorio()
    private val pedro = Cliente("Pedro Lagos", "912345678", "pedro.lagos@correo.cl", "Av. Sur 100")

    private fun pedidoCon(estado: EstadoPedido): Pedido = repositorio.pedidos.value.first { it.estado == estado }

    private fun error(resultado: Resultado<*>): ErrorGestion = (resultado as Resultado.Error).error

    // Versión editada de un pedido: otros productos, tamaño, extras y entrega
    private fun editado(original: Pedido) = Pedido(
        original.cliente, listOf(Carta.hawaiana, Bebidas.aguaMineral), "Sin piña", original.fecha, original.id,
        TamanoPizza.FAMILIAR, setOf("queso"), PreferenciaEntrega.RETIRO
    )

    // ---------- Reglas por estado ----------

    @Test
    fun soloSeEditaEnPreparacionYNoSeEliminaEnCamino() {
        assertTrue(EstadoPedido.EN_PREPARACION.admiteEditar)
        for (estado in EstadoPedido.entries - EstadoPedido.EN_PREPARACION) assertFalse(estado.admiteEditar)

        assertFalse(EstadoPedido.EN_CAMINO.admiteEliminar)
        for (estado in EstadoPedido.entries - EstadoPedido.EN_CAMINO) assertTrue(estado.admiteEliminar)
    }

    // ---------- Editar ----------

    @Test
    fun editarUnPedidoEnPreparacion() {
        val original = pedidoCon(EstadoPedido.EN_PREPARACION)
        val indice = repositorio.pedidos.value.indexOf(original)

        val resultado = repositorio.editarPedido(editado(original))

        val nuevo = (resultado as Resultado.Exito).valor
        assertEquals(nuevo, repositorio.buscarPedido(original.id))
        assertEquals(indice, repositorio.pedidos.value.indexOf(nuevo))   // misma posición
        assertEquals("1 Hawaiana, 1 Agua mineral", nuevo.resumirProductos())
        assertEquals(TamanoPizza.FAMILIAR, nuevo.tamano)
        assertEquals(setOf("queso"), nuevo.extras)
        assertEquals(PreferenciaEntrega.RETIRO, nuevo.entrega)
        assertEquals("Sin piña", nuevo.notas)
        // El cliente, la fecha y el estado no cambian
        assertEquals(original.cliente, nuevo.cliente)
        assertEquals(original.fecha, nuevo.fecha)
        assertEquals(EstadoPedido.EN_PREPARACION, nuevo.estado)
    }

    @Test
    fun noSeEditaUnPedidoListoEnCaminoEntregadoOCancelado() {
        val enCamino = pedidoCon(EstadoPedido.EN_CAMINO)
        assertEquals(ErrorGestion.PedidoNoEditable(EstadoPedido.EN_CAMINO), error(repositorio.editarPedido(editado(enCamino))))
        assertTrue(error(repositorio.editarPedido(editado(enCamino))).mensaje.contains("Solo se editan pedidos"))

        val listo = pedidoCon(EstadoPedido.LISTO)
        assertEquals(ErrorGestion.PedidoNoEditable(EstadoPedido.LISTO), error(repositorio.editarPedido(editado(listo))))

        repositorio.avanzarEstado(enCamino.id)   // -> Entregado
        assertTrue(error(repositorio.editarPedido(editado(enCamino))) is ErrorGestion.PedidoNoEditable)

        val enPreparacion = pedidoCon(EstadoPedido.EN_PREPARACION)
        repositorio.cancelarPedido(enPreparacion.id)
        assertTrue(error(repositorio.editarPedido(editado(enPreparacion))) is ErrorGestion.PedidoNoEditable)

        // Ninguno cambió
        assertEquals("3 Hawaiana", repositorio.buscarPedido(enCamino.id)?.resumirProductos())
    }

    @Test
    fun editarUnIdQueNoExisteDevuelveError() {
        val fantasma = Pedido(pedro, listOf(Carta.margarita), id = -1)
        assertEquals(ErrorGestion.PedidoNoExiste, error(repositorio.editarPedido(fantasma)))
    }

    // ---------- Eliminar ----------

    @Test
    fun eliminarUnPedidoLoQuitaDeLaLista() {
        val id = pedidoCon(EstadoPedido.EN_PREPARACION).id
        assertTrue(repositorio.eliminarPedido(id) is Resultado.Exito)
        assertNull(repositorio.buscarPedido(id))
        assertEquals(4, repositorio.pedidos.value.size)
    }

    @Test
    fun seEliminanListosEntregadosYCancelados() {
        val listo = pedidoCon(EstadoPedido.LISTO).id
        assertTrue(repositorio.eliminarPedido(listo) is Resultado.Exito)

        val entregado = pedidoCon(EstadoPedido.EN_CAMINO).id
        repositorio.avanzarEstado(entregado)
        assertTrue(repositorio.eliminarPedido(entregado) is Resultado.Exito)

        val cancelado = pedidoCon(EstadoPedido.EN_PREPARACION).id
        repositorio.cancelarPedido(cancelado)
        assertTrue(repositorio.eliminarPedido(cancelado) is Resultado.Exito)
        assertEquals(2, repositorio.pedidos.value.size)
    }

    @Test
    fun noSeEliminaUnPedidoEnCamino() {
        val id = pedidoCon(EstadoPedido.EN_CAMINO).id
        assertEquals(ErrorGestion.PedidoEnCamino, error(repositorio.eliminarPedido(id)))
        assertNotNull(repositorio.buscarPedido(id))
    }

    @Test
    fun eliminarUnIdQueNoExisteDevuelveError() {
        assertEquals(ErrorGestion.PedidoNoExiste, error(repositorio.eliminarPedido(-1)))
    }

    // ---------- Recargos de tamaño y extras ----------

    @Test
    fun tamanoMedianoSinExtrasNoCambiaElSubtotal() {
        val pedido = Pedido(pedro, listOf(Carta.napolitana, Bebidas.aguaMineral))
        assertEquals(0.0, pedido.calcularRecargos(), delta)
        assertEquals(10680.0, pedido.calcularSubtotal(), delta)
    }

    @Test
    fun familiarYExtrasSeCobranPorPizza() {
        // 2 pizzas: (3000 familiar + 2 extras × 990) × 2 = 9960; la bebida no tiene recargo
        val pedido = Pedido(
            pedro, listOf(Carta.napolitana, Carta.napolitana, Bebidas.aguaMineral),
            tamano = TamanoPizza.FAMILIAR, extras = setOf("queso", "tomate")
        )
        assertEquals(9960.0, pedido.calcularRecargos(), delta)
        assertEquals(9490.0 * 2 + 1190.0 + 9960.0, pedido.calcularSubtotal(), delta)
    }

    @Test
    fun copiarConservaLasOpciones() {
        val pedido = Pedido(pedro, listOf(Carta.napolitana), tamano = TamanoPizza.FAMILIAR, extras = setOf("queso"), entrega = PreferenciaEntrega.RETIRO)
        val copia = pedido.copiar()
        assertEquals(pedido.tamano, copia.tamano)
        assertEquals(pedido.extras, copia.extras)
        assertEquals(pedido.entrega, copia.entrega)
    }

    @Test
    fun noSeCombinanPedidosConDistintoTamano() {
        val fecha = LocalDate.of(2026, 10, 15)
        val mediana = Pedido(pedro, listOf(Carta.napolitana), fecha = fecha)
        val familiar = Pedido(pedro, listOf(Carta.napolitana), fecha = fecha, tamano = TamanoPizza.FAMILIAR)
        assertThrows(IllegalArgumentException::class.java) { mediana + familiar }
    }

    // ---------- Formulario en modo edición ----------

    @Test
    fun elFormularioSeLlenaConElPedidoYMantieneSuId() {
        val original = Pedido(
            pedro, listOf(Carta.napolitana, Carta.napolitana), "Sin cebolla",
            tamano = TamanoPizza.FAMILIAR, extras = setOf("queso"), entrega = PreferenciaEntrega.RETIRO
        )
        val formulario = FormularioPedido.desde(original)

        assertTrue(formulario.esEdicion)
        assertEquals(2, formulario.cantidad(Carta.napolitana))
        assertEquals("Sin cebolla", formulario.notas)
        assertEquals(TamanoPizza.FAMILIAR, formulario.tamano)
        // El cliente no se valida al editar (se cambia en Clientes)
        assertTrue(formulario.datosValidos)

        val (_, pedido) = formulario.sumar(Bebidas.jugoNatural).conTamano(TamanoPizza.MEDIANA)
            .alternarExtra("queso").alternarExtra("tomate").conEntrega(PreferenciaEntrega.DESPACHO).confirmar()
        assertEquals(original.id, pedido!!.id)
        assertEquals(original.fecha, pedido.fecha)
        assertEquals(original.cliente, pedido.cliente)
        assertEquals(setOf("tomate"), pedido.extras)
        assertEquals(TamanoPizza.MEDIANA, pedido.tamano)
        assertEquals(3, pedido.productos.size)
    }

    @Test
    fun losTotalesDelFormularioIncluyenLosRecargos() {
        val totales = FormularioPedido().sumar(Carta.napolitana).conTamano(TamanoPizza.FAMILIAR).totales!!
        assertEquals(9490.0 + 3000.0, totales.subtotal, delta)
    }

    // ---------- Agrupar por estado ----------

    @Test
    fun agruparPorEstadoSigueElOrdenYOmiteLosVacios() {
        val grupos = agruparPorEstado(repositorio.pedidos.value)
        assertEquals(
            listOf(EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO, EstadoPedido.EN_CAMINO),
            grupos.map { it.first }
        )
        assertEquals(listOf(2, 1, 2), grupos.map { it.second.size })

        repositorio.cancelarPedido(pedidoCon(EstadoPedido.LISTO).id)
        assertEquals(EstadoPedido.CANCELADO, agruparPorEstado(repositorio.pedidos.value).last().first)
    }
}
