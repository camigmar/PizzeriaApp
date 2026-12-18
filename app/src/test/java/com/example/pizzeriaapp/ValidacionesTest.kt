package com.example.pizzeriaapp

import com.example.pizzeriaapp.util.validarCorreo
import com.example.pizzeriaapp.util.validarDireccion
import com.example.pizzeriaapp.util.validarNombre
import com.example.pizzeriaapp.util.normalizarTelefono
import com.example.pizzeriaapp.util.validarTelefono
import com.example.pizzeriaapp.util.validarTelefonoChileno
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

    // ---------- Nombre en la ficha del cliente (mínimo 2 letras) ----------

    @Test
    fun nombreDeClienteConMinimoDeDos() {
        assertNull(validarNombre("Al", minimo = 2))
        assertEquals("Debe tener al menos 2 letras", validarNombre("A", minimo = 2))
        assertEquals("Ingresa el nombre", validarNombre(" ", minimo = 2))
    }

    // ---------- Teléfono chileno ----------

    @Test
    fun telefonosChilenosValidos() {
        assertNull(validarTelefonoChileno("912345678"))          // celular
        assertNull(validarTelefonoChileno("223456789"))          // fijo de Santiago
        assertNull(validarTelefonoChileno("+56 9 1234 5678"))    // con código y espacios
        assertNull(validarTelefonoChileno("56912345678"))        // código sin +
        assertNull(validarTelefonoChileno("+56 (9) 8765-4321"))  // con paréntesis y guion
    }

    @Test
    fun telefonosChilenosInvalidos() {
        val noValido = "Teléfono chileno no válido (ejemplo: 912345678 o +56 9 1234 5678)"
        assertEquals("Ingresa el teléfono", validarTelefonoChileno(""))
        assertEquals("Ingresa el teléfono", validarTelefonoChileno(" - "))
        assertEquals("Solo números (puedes usar +56, espacios y guiones)", validarTelefonoChileno("9123abc78"))
        assertEquals(noValido, validarTelefonoChileno("91234567"))       // 8 dígitos
        assertEquals(noValido, validarTelefonoChileno("9123456789"))     // 10 dígitos
        assertEquals(noValido, validarTelefonoChileno("112345678"))      // no parte con 2 a 9
        assertEquals(noValido, validarTelefonoChileno("+54 9 1234 5678")) // otro país
        assertEquals(noValido, validarTelefonoChileno("57912345678"))    // 11 dígitos sin 56
    }

    @Test
    fun normalizarTelefonoDejaNueveDigitos() {
        assertEquals("912345678", normalizarTelefono("+56 9 1234 5678"))
        assertEquals("912345678", normalizarTelefono("56912345678"))
        assertEquals("912345678", normalizarTelefono("912345678"))
        // Si no es chileno válido quedan solo los dígitos
        assertEquals("12345", normalizarTelefono("12-345"))
    }
}
