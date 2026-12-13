package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.EstadoRed
import com.example.pizzeriaapp.logica.debeSincronizar
import com.example.pizzeriaapp.logica.textoSincronizacion
import com.example.pizzeriaapp.logica.textoUltimaSincronizacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SincronizacionTest {

    private val conWifi = EstadoRed(enWifi = true)
    private val sinWifi = EstadoRed(enWifi = false)

    // ---------- Cuándo sincronizar ----------

    @Test
    fun sincronizaAlPasarDeSinWifiAWifi() {
        assertTrue(debeSincronizar(sinWifi, conWifi))
    }

    @Test
    fun noSincronizaSiSigueEnWifi() {
        assertFalse(debeSincronizar(conWifi, conWifi))
    }

    @Test
    fun noSincronizaAlPerderLaConexion() {
        assertFalse(debeSincronizar(conWifi, sinWifi))
        assertFalse(debeSincronizar(sinWifi, sinWifi))
    }

    @Test
    fun laPrimeraLecturaNoSincroniza() {
        assertFalse(debeSincronizar(null, conWifi))
        assertFalse(debeSincronizar(null, sinWifi))
    }

    @Test
    fun secuenciaDeAvisosSincronizaSoloEnCadaReconexion() {
        // Como RedReceiver: cada aviso se compara con el anterior
        val avisos = listOf(conWifi, conWifi, sinWifi, sinWifi, conWifi, conWifi, sinWifi, conWifi)
        var anterior: EstadoRed? = null
        var sincronizaciones = 0
        avisos.forEach { actual ->
            if (debeSincronizar(anterior, actual)) sincronizaciones++
            anterior = actual
        }
        assertEquals(2, sincronizaciones)
    }

    // ---------- Textos ----------

    @Test
    fun textoDelResultado() {
        assertEquals("Conectado a Wi-Fi: 3 pedidos sincronizados", textoSincronizacion(3))
        assertEquals("Conectado a Wi-Fi: 1 pedido sincronizado", textoSincronizacion(1))
        assertEquals("Conectado a Wi-Fi: no había pedidos pendientes por sincronizar", textoSincronizacion(0))
    }

    @Test
    fun textoUltimaSincronizacionConHora() {
        assertEquals(
            "Última sincronización: 14:05",
            textoUltimaSincronizacion(LocalDateTime.of(2026, 12, 13, 14, 5, 59))
        )
        // Formato de 24 horas, con cero a la izquierda
        assertEquals(
            "Última sincronización: 09:07",
            textoUltimaSincronizacion(LocalDateTime.of(2026, 12, 13, 9, 7))
        )
        assertEquals(
            "Última sincronización: 00:00",
            textoUltimaSincronizacion(LocalDateTime.of(2026, 12, 13, 0, 0))
        )
    }

    @Test
    fun textoSinSincronizar() {
        assertEquals("Sin sincronizar", textoUltimaSincronizacion(null))
    }
}
