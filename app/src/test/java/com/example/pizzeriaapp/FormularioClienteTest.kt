package com.example.pizzeriaapp

import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.ui.CampoFicha
import com.example.pizzeriaapp.ui.FichaClienteViewModel
import com.example.pizzeriaapp.ui.FormularioCliente
import com.example.pizzeriaapp.ui.PREFERENCIAS_LARGO_MAXIMO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Ficha del cliente: validación por campo, armado del cliente y modo edición
class FormularioClienteTest {

    private fun valida(): FormularioCliente = FormularioCliente()
        .conValor(CampoFicha.NOMBRE, "Al")
        .conValor(CampoFicha.TELEFONO, "+56 9 1111 2222")
        .conValor(CampoFicha.DIRECCION, "Av. Sur 100")

    @Test
    fun vaciaNoMuestraErroresHastaTocar() {
        val ficha = FormularioCliente()
        assertNull(ficha.errorVisible(CampoFicha.NOMBRE))
        assertEquals("Ingresa el nombre", ficha.tocar(CampoFicha.NOMBRE).errorVisible(CampoFicha.NOMBRE))
        assertFalse(ficha.datosValidos)
    }

    @Test
    fun mensajesClarosPorCampo() {
        val ficha = FormularioCliente()
            .conValor(CampoFicha.NOMBRE, "A")
            .conValor(CampoFicha.TELEFONO, "1234")
            .conValor(CampoFicha.DIRECCION, "  ")
            .conValor(CampoFicha.CORREO, "malo@")
        assertEquals("Debe tener al menos 2 letras", ficha.errorVisible(CampoFicha.NOMBRE))
        assertEquals("Teléfono chileno no válido (ejemplo: 912345678 o +56 9 1234 5678)", ficha.errorVisible(CampoFicha.TELEFONO))
        assertEquals("Ingresa la dirección", ficha.errorVisible(CampoFicha.DIRECCION))
        assertEquals("Correo no válido (ejemplo: nombre@correo.cl)", ficha.errorVisible(CampoFicha.CORREO))
    }

    @Test
    fun correoYPreferenciasSonOpcionales() {
        assertTrue(valida().datosValidos)
        val larga = valida().conValor(CampoFicha.PREFERENCIAS, "x".repeat(PREFERENCIAS_LARGO_MAXIMO + 1))
        assertNotNull(larga.error(CampoFicha.PREFERENCIAS))
    }

    @Test
    fun confirmarArmaElClienteLimpioYEvitaElDobleToque() {
        val (enviada, cliente) = valida().conValor(CampoFicha.PREFERENCIAS, "  Masa delgada ").confirmar()

        assertEquals("Al", cliente!!.nombre)
        assertEquals("911112222", cliente.contacto)
        assertEquals("Masa delgada", cliente.preferencias)
        assertEquals("", cliente.correo)
        assertNull(enviada.confirmar().second)
        assertNotNull(enviada.reintentar().confirmar().second)
    }

    @Test
    fun confirmarConErroresMarcaTodosLosCampos() {
        val (ficha, cliente) = FormularioCliente().confirmar()
        assertNull(cliente)
        assertNotNull(ficha.errorVisible(CampoFicha.TELEFONO))
    }

    @Test
    fun alEditarMantieneElIdDelCliente() {
        val maria = Cliente("María Soto", "987654321", "maria@correo.cl", "Los Aromos 123", "Sin cebolla")
        val ficha = FormularioCliente.desde(maria)

        assertTrue(ficha.esEdicion)
        assertEquals("Sin cebolla", ficha.valor(CampoFicha.PREFERENCIAS))
        val (_, editado) = ficha.conValor(CampoFicha.DIRECCION, "Nueva 1").confirmar()
        assertEquals(maria.id, editado!!.id)
        assertEquals("Nueva 1", editado.direccion)
    }

    @Test
    fun elViewModelSeIniciaUnaSolaVez() {
        val viewModel = FichaClienteViewModel()
        val maria = Cliente("María Soto", "987654321", "", "Los Aromos 123")
        viewModel.iniciar(maria)
        viewModel.cambiarCampo(CampoFicha.NOMBRE, "María José")
        viewModel.iniciar(maria)   // como al girar la pantalla: no se pierde lo escrito
        assertEquals("María José", viewModel.formulario.valor(CampoFicha.NOMBRE))
        assertEquals(maria.id, viewModel.confirmar()?.id)
    }
}
