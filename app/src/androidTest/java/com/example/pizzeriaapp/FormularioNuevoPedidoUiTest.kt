package com.example.pizzeriaapp

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Formulario de NuevoPedidoActivity: validación en vivo, botón Confirmar y pedido agregado
// Los campos se buscan por su etiqueta y los botones − / + por su descripción ("Agregar Napolitana")
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FormularioNuevoPedidoUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<NuevoPedidoActivity>()

    private val errorCorreo = "Correo no válido (ejemplo: nombre@correo.cl)"

    private fun escribir(etiqueta: String, texto: String) {
        compose.onNodeWithText(etiqueta).performScrollTo().performTextInput(texto)
    }

    // Espera a que lleguen los productos (la primera carga demora 2 s) y suma una Napolitana
    private fun agregarNapolitana() {
        compose.waitUntilAtLeastOneExists(hasContentDescription("Agregar Napolitana"), ESPERA_MS)
        compose.onNodeWithContentDescription("Agregar Napolitana").performScrollTo().performClick()
    }

    private fun botonConfirmar() = compose.onNodeWithText("Confirmar pedido").performScrollTo()

    @Test
    fun confirmarEstaDeshabilitadoAlInicio() {
        botonConfirmar().assertIsNotEnabled()
    }

    @Test
    fun errorDeCorreoApareceYDesapareceAlCorregirlo() {
        escribir("Correo", "correo-sin-arroba")
        compose.onNodeWithText(errorCorreo).assertExists()

        compose.onNodeWithText("Correo").performTextClearance()
        escribir("Correo", "nombre@correo.cl")
        compose.onNodeWithText(errorCorreo).assertDoesNotExist()
    }

    @Test
    fun conDatosValidosYUnProductoSeHabilitaYAgregaElPedido() {
        val nombre = nombreUnico("Cliente Formulario")
        escribir("Nombre", nombre)
        escribir("Correo", "cliente.formulario@correo.cl")
        escribir("Teléfono", "912345678")
        escribir("Dirección", "Los Aromos 123")

        // Datos válidos pero sin productos: todavía no se puede confirmar
        botonConfirmar().assertIsNotEnabled()

        agregarNapolitana()
        botonConfirmar().assertIsEnabled()

        val actividad = compose.activity
        botonConfirmar().performClick()

        // El pedido nuevo queda en el repositorio compartido...
        compose.waitUntil(ESPERA_MS) { repositorio.pedidos.value.any { it.cliente.nombre == nombre } }
        val pedido = repositorio.pedidos.value.first { it.cliente.nombre == nombre }
        assertEquals("1 Napolitana", pedido.resumirProductos())
        assertEquals("cliente.formulario@correo.cl", pedido.cliente.correo)

        // ...y la pantalla se cierra
        compose.waitUntil(ESPERA_MS) { actividad.isFinishing || actividad.isDestroyed }
    }
}
