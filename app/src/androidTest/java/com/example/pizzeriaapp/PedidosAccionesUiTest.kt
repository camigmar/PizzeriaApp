package com.example.pizzeriaapp

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.ui.TAG_LISTA_PEDIDOS
import com.example.pizzeriaapp.ui.tagPedido
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Botones de las tarjetas en PedidosActivity
// Cada prueba agrega su propio pedido ("En preparación") ANTES de abrir la pantalla y trabaja solo
// con esa tarjeta: la busca por su testTag (pedido_<id>), que no cambia nada de lo que se ve
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PedidosAccionesUiTest {

    // El pedido se agrega al crear la clase de prueba, antes de que la regla abra la Activity
    private val pedido: Pedido = agregarPedidoDePrueba(nombreUnico("Cliente Acciones"))

    @get:Rule
    val compose = createAndroidComposeRule<PedidosActivity>()

    private fun estadoEnRepositorio(): EstadoPedido? = repositorio.buscarPedido(pedido.id)?.estado

    // Espera la lista (primera carga de 2 s), baja hasta la tarjeta del pedido y la deja visible
    private fun mostrarTarjeta() {
        compose.waitUntilAtLeastOneExists(hasTestTag(TAG_LISTA_PEDIDOS), ESPERA_MS)
        compose.waitUntil(ESPERA_MS) {
            // La lista se llena cuando el ViewModel recibe los pedidos
            runCatching { compose.onNodeWithTag(TAG_LISTA_PEDIDOS).performScrollToKey(pedido.id) }.isSuccess
        }
        compose.waitUntilAtLeastOneExists(hasTestTag(tagPedido(pedido.id)), ESPERA_MS)
    }

    // Un texto o botón DENTRO de la tarjeta de este pedido
    private fun enTarjeta(texto: String): SemanticsNodeInteraction =
        compose.onNode(hasText(texto) and hasAnyAncestor(hasTestTag(tagPedido(pedido.id))))

    @Test
    fun avanzarEstadoCambiaElEstado() {
        mostrarTarjeta()
        enTarjeta(EstadoPedido.EN_PREPARACION.texto).assertIsDisplayed()

        enTarjeta("Avanzar estado").performClick()

        compose.waitUntil(ESPERA_MS) { estadoEnRepositorio() == EstadoPedido.LISTO }
        enTarjeta(EstadoPedido.LISTO.texto).assertIsDisplayed()
    }

    @Test
    fun cancelarPideConfirmacionYSoloCancelaAlConfirmar() {
        mostrarTarjeta()

        // Al tocar Cancelar aparece el diálogo y el pedido todavía no cambia
        enTarjeta("Cancelar").performClick()
        compose.onNodeWithText("¿Cancelar el pedido?").assertIsDisplayed()
        assertEquals(EstadoPedido.EN_PREPARACION, estadoEnRepositorio())

        // "No" cierra el diálogo sin cancelar
        compose.onNodeWithText("No").performClick()
        compose.onNodeWithText("¿Cancelar el pedido?").assertDoesNotExist()
        assertEquals(EstadoPedido.EN_PREPARACION, estadoEnRepositorio())

        // Recién al confirmar queda Cancelado
        enTarjeta("Cancelar").performClick()
        compose.onNodeWithText("Sí, cancelar").performClick()

        compose.waitUntil(ESPERA_MS) { estadoEnRepositorio() == EstadoPedido.CANCELADO }
        enTarjeta(EstadoPedido.CANCELADO.texto).assertIsDisplayed()
    }
}
