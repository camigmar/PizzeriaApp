package com.example.pizzeriaapp

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Abre DetalleEnlaceActivity como lo haría un enlace: Intent ACTION_VIEW con pizzeriaapp://pedido/<id>
// El Intent es implícito (lo resuelve el intent-filter del AndroidManifest), limitado a esta app
// con setPackage para que no aparezca un selector si otra app usara el mismo esquema
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EnlaceIntegracionTest {

    // Regla vacía: la Activity la lanza cada prueba con su propio Intent
    @get:Rule
    val compose = createEmptyComposeRule()

    private fun abrirEnlace(enlace: String): ActivityScenario<DetalleEnlaceActivity> {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(enlace)).setPackage(app.packageName)
        return ActivityScenario.launch(intent)
    }

    @Test
    fun enlaceConIdRealMuestraElCliente() {
        val pedido = agregarPedidoDePrueba(nombreUnico("Cliente Enlace"))

        abrirEnlace("pizzeriaapp://pedido/${pedido.id}").use {
            // Puede tocar esperar la primera carga del repositorio (2 s)
            compose.waitUntilAtLeastOneExists(hasText(pedido.cliente.nombre), ESPERA_MS)
            compose.onNodeWithText(pedido.cliente.nombre).assertIsDisplayed()
            compose.onNodeWithText("Pedido N° ${pedido.id}").assertIsDisplayed()
        }
    }

    @Test
    fun enlaceConIdNoNumericoMuestraNoEncontrado() {
        abrirEnlace("pizzeriaapp://pedido/abc").use { escenario ->
            comprobarNoEncontrado(escenario)
        }
    }

    @Test
    fun enlaceConIdInexistenteMuestraNoEncontrado() {
        abrirEnlace("pizzeriaapp://pedido/${idInexistente()}").use { escenario ->
            comprobarNoEncontrado(escenario)
        }
    }

    // Se ve el mensaje y la Activity sigue abierta (no se cayó ni se cerró)
    private fun comprobarNoEncontrado(escenario: ActivityScenario<DetalleEnlaceActivity>) {
        compose.waitUntilAtLeastOneExists(hasText("Pedido no encontrado"), ESPERA_MS)
        compose.onNodeWithText("Pedido no encontrado").assertIsDisplayed()
        assertEquals(Lifecycle.State.RESUMED, escenario.state)
    }
}
