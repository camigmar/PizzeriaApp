package com.example.pizzeriaapp

import com.example.pizzeriaapp.util.validarCorreo
import com.example.pizzeriaapp.util.validarDireccion
import com.example.pizzeriaapp.util.validarNombre
import com.example.pizzeriaapp.util.validarTelefono
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

// Reglas del formulario de nuevo pedido: null = válido; si no, el mensaje de error
class ValidacionesTest {

    // ---------- Nombre ----------

    @Test
    fun nombresValidos() {
        assertNull(validarNombre("Ana"))
        assertNull(validarNombre("María Soto"))
        assertNull(validarNombre("  Luis  "))   // los espacios de los lados no cuentan
    }

    @Test
    fun nombresInvalidos() {
        assertEquals("Ingresa el nombre", validarNombre(""))
        assertEquals("Ingresa el nombre", validarNombre("   "))
        assertEquals("Debe tener al menos 3 letras", validarNombre("Al"))
        assertEquals("Debe tener al menos 3 letras", validarNombre("  Al  "))
    }

    // ---------- Correo ----------

    @Test
    fun correosValidos() {
        assertNull(validarCorreo("maria.soto@correo.cl"))
        assertNull(validarCorreo("juan+pizza@mi-dominio.com"))
        assertNull(validarCorreo(" carla@correo.cl "))
    }

    @Test
    fun correosInvalidos() {
        assertEquals("Ingresa el correo", validarCorreo(""))
        assertEquals("Ingresa el correo", validarCorreo("  "))
        assertNotNull(validarCorreo("maria.soto"))
        assertNotNull(validarCorreo("maria@correo"))
        assertNotNull(validarCorreo("@correo.cl"))
        assertNotNull(validarCorreo("maria soto@correo.cl"))
    }

    // ---------- Teléfono ----------

    @Test
    fun telefonosValidos() {
        assertNull(validarTelefono("22345678"))       // 8 dígitos (mínimo)
        assertNull(validarTelefono("987654321"))      // celular chileno
        assertNull(validarTelefono("56987654321"))    // con código de país
        assertNull(validarTelefono("569876543210"))   // 12 dígitos (máximo)
    }

    @Test
    fun telefonosInvalidos() {
        assertEquals("Ingresa el teléfono", validarTelefono(""))
        assertEquals("Solo números, sin espacios ni símbolos", validarTelefono("+56987654321"))
        assertEquals("Solo números, sin espacios ni símbolos", validarTelefono("9 8765 4321"))
        assertEquals("Solo números, sin espacios ni símbolos", validarTelefono("98765-4321"))
        assertEquals("Solo números, sin espacios ni símbolos", validarTelefono("98765abc"))
        assertEquals("Debe tener entre 8 y 12 dígitos", validarTelefono("1234567"))
        assertEquals("Debe tener entre 8 y 12 dígitos", validarTelefono("1234567890123"))
    }

    // ---------- Dirección ----------

    @Test
    fun direccionValida() {
        assertNull(validarDireccion("Los Aromos 123"))
    }

    @Test
    fun direccionVaciaEsInvalida() {
        assertEquals("Ingresa la dirección", validarDireccion(""))
        assertEquals("Ingresa la dirección", validarDireccion("   "))
    }
}
