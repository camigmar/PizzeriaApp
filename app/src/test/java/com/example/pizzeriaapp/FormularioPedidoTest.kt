package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.MAX_UNIDADES_PEDIDO
import com.example.pizzeriaapp.modelo.Bebidas
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Categoria
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.ui.CampoCliente
import com.example.pizzeriaapp.ui.FormularioPedido
import com.example.pizzeriaapp.ui.NuevoPedidoViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class FormularioPedidoTest {

    private val delta = 0.001

    // Formulario con datos del cliente válidos y sin productos
    private fun conDatosValidos(): FormularioPedido = FormularioPedido()
        .conValor(CampoCliente.NOMBRE, "Pedro Lagos")
        .conValor(CampoCliente.CORREO, "pedro.lagos@correo.cl")
        .conValor(CampoCliente.TELEFONO, "912345678")
        .conValor(CampoCliente.DIRECCION, "Av. Sur 100")

    private fun FormularioPedido.sumarVeces(producto: Producto, veces: Int): FormularioPedido {
        var formulario = this
        repeat(veces) { formulario = formulario.sumar(producto) }
        return formulario
    }

    // ---------- Errores visibles ----------

    @Test
    fun unFormularioVacioNoMuestraErrores() {
        val formulario = FormularioPedido()
        for (campo in CampoCliente.entries) {
            assertNotNull(formulario.error(campo))       // es inválido...
            assertNull(formulario.errorVisible(campo))   // ...pero todavía no se muestra
        }
    }

    @Test
    fun alEscribirSeMuestraElErrorDeEseCampo() {
        val formulario = FormularioPedido().conValor(CampoCliente.CORREO, "pedro@")

        assertEquals("Correo no válido (ejemplo: nombre@correo.cl)", formulario.errorVisible(CampoCliente.CORREO))
        assertNull(formulario.errorVisible(CampoCliente.NOMBRE))
    }

    @Test
    fun alSalirDeUnCampoVacioSeMuestraSuError() {
        val formulario = FormularioPedido().tocar(CampoCliente.NOMBRE)
        assertEquals("Ingresa el nombre", formulario.errorVisible(CampoCliente.NOMBRE))
    }

    @Test
    fun elErrorDesapareceAlCorregir() {
        val formulario = FormularioPedido()
            .conValor(CampoCliente.TELEFONO, "9123")
            .conValor(CampoCliente.TELEFONO, "912345678")
        assertNull(formulario.errorVisible(CampoCliente.TELEFONO))
    }

    // ---------- Botón Confirmar ----------

    @Test
    fun sinProductosNoSePuedeConfirmar() {
        val formulario = conDatosValidos()
        assertTrue(formulario.datosValidos)
        assertFalse(formulario.puedeConfirmar)
    }

    @Test
    fun conUnCampoInvalidoNoSePuedeConfirmar() {
        val formulario = conDatosValidos()
            .sumar(Carta.napolitana)
            .conValor(CampoCliente.CORREO, "correo-malo")
        assertFalse(formulario.puedeConfirmar)
    }

    @Test
    fun conDatosValidosYUnProductoSePuedeConfirmar() {
        assertTrue(conDatosValidos().sumar(Carta.napolitana).puedeConfirmar)
    }

    @Test
    fun alQuitarElUltimoProductoSeDeshabilita() {
        val formulario = conDatosValidos().sumar(Carta.napolitana).restar(Carta.napolitana)
        assertEquals(0, formulario.totalUnidades)
        assertFalse(formulario.puedeConfirmar)
    }

    @Test
    fun confirmarArmaElPedidoConLosDatosLimpios() {
        val formulario = conDatosValidos()
            .conValor(CampoCliente.NOMBRE, "  Pedro Lagos  ")
            .conNotas("  Sin cebolla ")
            .sumarVeces(Carta.napolitana, 2)
            .sumar(Bebidas.aguaMineral)

        val (nuevo, pedido) = formulario.confirmar()

        assertNotNull(pedido)
        assertEquals("Pedro Lagos", pedido!!.cliente.nombre)
        assertEquals("pedro.lagos@correo.cl", pedido.cliente.correo)
        assertEquals("912345678", pedido.cliente.contacto)
        assertEquals("Av. Sur 100", pedido.cliente.direccion)
        assertEquals("Sin cebolla", pedido.notas)
        assertEquals(3, pedido.productos.size)
        // Ya enviado: no se puede confirmar otra vez (doble toque)
        assertTrue(nuevo.enviado)
        assertFalse(nuevo.puedeConfirmar)
        assertNull(nuevo.confirmar().second)
    }

    @Test
    fun notasVaciasQuedanEnNull() {
        val (_, pedido) = conDatosValidos().conNotas("   ").sumar(Carta.napolitana).confirmar()
        assertNull(pedido!!.notas)
    }

    @Test
    fun confirmarConDatosInvalidosMuestraTodosLosErrores() {
        val (nuevo, pedido) = FormularioPedido().sumar(Carta.napolitana).confirmar()

        assertNull(pedido)
        for (campo in CampoCliente.entries) {
            assertNotNull(nuevo.errorVisible(campo))
        }
    }

    // ---------- Cantidades y tope ----------

    @Test
    fun sumarYRestarCambianLaCantidad() {
        val formulario = FormularioPedido()
            .sumarVeces(Carta.hawaiana, 3)
            .restar(Carta.hawaiana)
            .sumar(Bebidas.jugoNatural)

        assertEquals(2, formulario.cantidad(Carta.hawaiana))
        assertEquals(1, formulario.cantidad(Bebidas.jugoNatural))
        assertEquals(3, formulario.totalUnidades)
    }

    @Test
    fun restarEnCeroNoHaceNada() {
        val formulario = FormularioPedido()
        assertSame(formulario, formulario.restar(Carta.hawaiana))
        assertEquals(0, formulario.cantidad(Carta.hawaiana))
    }

    @Test
    fun alLlegarAlTopeNoSeSumaMas() {
        val formulario = FormularioPedido()
            .sumarVeces(Carta.napolitana, 60)
            .sumarVeces(Bebidas.aguaMineral, MAX_UNIDADES_PEDIDO - 60)

        assertEquals(MAX_UNIDADES_PEDIDO, formulario.totalUnidades)
        assertFalse(formulario.puedeAgregarMas)
        // El + de cualquier producto ya no suma
        assertSame(formulario, formulario.sumar(Carta.margarita))
        assertEquals(MAX_UNIDADES_PEDIDO, formulario.sumar(Bebidas.aguaMineral).totalUnidades)
    }

    @Test
    fun alRestarDesdeElTopeSeVuelveAPoderSumar() {
        val formulario = FormularioPedido()
            .sumarVeces(Carta.napolitana, MAX_UNIDADES_PEDIDO)
            .restar(Carta.napolitana)

        assertTrue(formulario.puedeAgregarMas)
        assertEquals(MAX_UNIDADES_PEDIDO, formulario.sumar(Bebidas.aguaMineral).totalUnidades)
    }

    @Test
    fun conElTopeTodaviaSePuedeConfirmar() {
        val formulario = conDatosValidos().sumarVeces(Bebidas.aguaMineral, MAX_UNIDADES_PEDIDO)
        assertTrue(formulario.puedeConfirmar)
        assertEquals(MAX_UNIDADES_PEDIDO, formulario.confirmar().second!!.productos.size)
    }

    // ---------- Total en vivo ----------
    // Napolitana y Agua mineral no son @Promocionable: el resultado no depende de la fecha

    @Test
    fun sinProductosNoHayTotales() {
        assertNull(FormularioPedido().totales)
    }

    @Test
    fun totalesCoincidenConLosCalculosDePedido() {
        // 2 Napolitanas (9490) + 1 Agua (1190) = 20170; IVA 19% = 3832,3
        val totales = FormularioPedido()
            .sumarVeces(Carta.napolitana, 2)
            .sumar(Bebidas.aguaMineral)
            .totales!!

        assertEquals(20170.0, totales.subtotal, delta)
        assertEquals(0.0, totales.descuento, delta)
        assertEquals(3832.3, totales.impuesto, delta)
        assertEquals(24002.3, totales.total, delta)
    }

    @Test
    fun elTotalIncluyeElDescuentoPorMasDeTresPizzas() {
        // 4 Napolitanas = 37960; 10% de descuento = 3796; IVA sobre 34164 = 6491,16
        val totales = FormularioPedido().sumarVeces(Carta.napolitana, 4).totales!!

        assertEquals(37960.0, totales.subtotal, delta)
        assertEquals(3796.0, totales.descuento, delta)
        assertEquals(6491.16, totales.impuesto, delta)
        assertEquals(40655.16, totales.total, delta)
    }

    @Test
    fun elTotalSeActualizaAlCambiarCantidades() {
        val uno = FormularioPedido().sumar(Carta.napolitana)
        val dos = uno.sumar(Carta.napolitana)
        assertEquals(9490.0, uno.totales!!.subtotal, delta)
        assertEquals(18980.0, dos.totales!!.subtotal, delta)
    }

    @Test
    fun productosConMismoNombreYCategoriaSeCuentanJuntos() {
        // Producto usa equals por nombre y categoría: es el mismo producto de la carta
        val otraNapolitana = Producto("Napolitana", 9490.0, emptyMap(), Categoria.PIZZA)
        val formulario = FormularioPedido().sumar(Carta.napolitana).sumar(otraNapolitana)
        assertEquals(2, formulario.cantidad(Carta.napolitana))
    }

    // ---------- ViewModel del formulario ----------

    @Test
    fun elViewModelGuardaLosCambiosYConfirma() {
        val viewModel = NuevoPedidoViewModel()
        viewModel.cambiarCampo(CampoCliente.NOMBRE, "Pedro Lagos")
        viewModel.cambiarCampo(CampoCliente.CORREO, "pedro.lagos@correo.cl")
        viewModel.cambiarCampo(CampoCliente.TELEFONO, "912345678")
        viewModel.cambiarCampo(CampoCliente.DIRECCION, "Av. Sur 100")
        viewModel.sumar(Carta.napolitana)

        assertTrue(viewModel.formulario.puedeConfirmar)
        val pedido = viewModel.confirmar()
        assertNotNull(pedido)
        assertNull(viewModel.confirmar())
    }
}
