package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.AlmacenUsuariosEnMemoria
import com.example.pizzeriaapp.logica.Autenticacion
import com.example.pizzeriaapp.logica.Contrasenas
import com.example.pizzeriaapp.logica.ITERACIONES_PBKDF2
import com.example.pizzeriaapp.logica.ResultadoCambio
import com.example.pizzeriaapp.logica.ResultadoCodigo
import com.example.pizzeriaapp.logica.ResultadoLogin
import com.example.pizzeriaapp.logica.Sesion
import com.example.pizzeriaapp.logica.validarCodigo
import com.example.pizzeriaapp.logica.validarContrasenaNueva
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

// Reglas de logica/Autenticacion.kt con un reloj falso que se adelanta a mano
// Se usan pocas iteraciones de PBKDF2 para que las pruebas sean rápidas
class AutenticacionTest {

    private var ahora: Instant = Instant.parse("2026-12-18T12:00:00Z")
    private val almacen = AlmacenUsuariosEnMemoria()
    private val auth = Autenticacion(almacen, reloj = { ahora }, iteraciones = 1_000)

    private fun avanzar(segundos: Long) {
        ahora = ahora.plus(Duration.ofSeconds(segundos))
    }

    // Pide un código y lo valida; devuelve el permiso para cambiar la contraseña
    private fun permisoPara(correo: String): String {
        val codigo = auth.solicitarCodigo(correo)!!
        return (auth.verificarCodigo(correo, codigo) as ResultadoCodigo.Valido).permiso
    }

    // ---------- Hash ----------

    @Test
    fun laContrasenaNoSeGuardaEnTextoPlano() {
        auth.iniciarSesion("admin@pizzeria.cl", "x")   // crea las cuentas demo
        val cuenta = almacen.buscar("admin@pizzeria.cl")!!
        assertFalse(cuenta.hash.contains("Pizza2026"))
        assertFalse(cuenta.salt.contains("Pizza2026"))
    }

    @Test
    fun mismaContrasenaConDistintoSaltDaHashDistinto() {
        val a = Contrasenas.crearCuenta("a@pizzeria.cl", "A", "Secreta123", ITERACIONES_PBKDF2)
        val b = Contrasenas.crearCuenta("b@pizzeria.cl", "B", "Secreta123", ITERACIONES_PBKDF2)
        assertNotEquals(a.salt, b.salt)
        assertNotEquals(a.hash, b.hash)
        assertTrue(Contrasenas.verificar("Secreta123", a))
        assertTrue(Contrasenas.verificar("Secreta123", b))
        assertFalse(Contrasenas.verificar("secreta123", a))
    }

    // ---------- Login ----------

    @Test
    fun loginExitosoConUsuariosDemo() {
        assertEquals(
            ResultadoLogin.Exito(Sesion("admin@pizzeria.cl", "Administración")),
            auth.iniciarSesion("admin@pizzeria.cl", "Pizza2026")
        )
        assertTrue(auth.iniciarSesion("cajero@pizzeria.cl", "Cajero2026") is ResultadoLogin.Exito)
    }

    @Test
    fun elCorreoNoDistingueMayusculasNiEspacios() {
        assertTrue(auth.iniciarSesion("  Admin@Pizzeria.CL ", "Pizza2026") is ResultadoLogin.Exito)
    }

    @Test
    fun loginFallidoDescuentaIntentos() {
        assertEquals(ResultadoLogin.CredencialesInvalidas(2), auth.iniciarSesion("admin@pizzeria.cl", "mala"))
        assertEquals(ResultadoLogin.CredencialesInvalidas(1), auth.iniciarSesion("admin@pizzeria.cl", "mala"))
    }

    @Test
    fun correoInexistenteRespondeIgualQueContrasenaMala() {
        assertEquals(ResultadoLogin.CredencialesInvalidas(2), auth.iniciarSesion("nadie@pizzeria.cl", "Pizza2026"))
    }

    @Test
    fun tresFallosBloquean30Segundos() {
        repeat(2) { auth.iniciarSesion("admin@pizzeria.cl", "mala") }
        assertEquals(ResultadoLogin.Bloqueado(30), auth.iniciarSesion("admin@pizzeria.cl", "mala"))

        // Bloqueado: ni la contraseña correcta sirve
        avanzar(10)
        assertEquals(ResultadoLogin.Bloqueado(20), auth.iniciarSesion("admin@pizzeria.cl", "Pizza2026"))
    }

    @Test
    fun alPasarElBloqueoSePuedeEntrarYLosIntentosVuelvenACero() {
        repeat(3) { auth.iniciarSesion("admin@pizzeria.cl", "mala") }
        avanzar(29)
        assertTrue(auth.iniciarSesion("admin@pizzeria.cl", "Pizza2026") is ResultadoLogin.Bloqueado)
        avanzar(1)
        assertTrue(auth.iniciarSesion("admin@pizzeria.cl", "Pizza2026") is ResultadoLogin.Exito)
        assertEquals(ResultadoLogin.CredencialesInvalidas(2), auth.iniciarSesion("admin@pizzeria.cl", "mala"))
    }

    @Test
    fun elBloqueoDeUnaCuentaNoAfectaAOtra() {
        repeat(3) { auth.iniciarSesion("admin@pizzeria.cl", "mala") }
        assertTrue(auth.iniciarSesion("cajero@pizzeria.cl", "Cajero2026") is ResultadoLogin.Exito)
    }

    // ---------- Código de recuperación ----------

    @Test
    fun codigoTiene6DigitosYSoloSeEntregaSiLaCuentaExiste() {
        val codigo = auth.solicitarCodigo("admin@pizzeria.cl")
        assertNotNull(codigo)
        assertTrue(codigo!!.matches(Regex("\\d{6}")))
        assertNull(auth.solicitarCodigo("nadie@pizzeria.cl"))
    }

    @Test
    fun codigoValidoDaPermiso() {
        val codigo = auth.solicitarCodigo("admin@pizzeria.cl")!!
        assertTrue(auth.verificarCodigo("admin@pizzeria.cl", codigo) is ResultadoCodigo.Valido)
    }

    @Test
    fun codigoVenceALos5Minutos() {
        val codigo = auth.solicitarCodigo("admin@pizzeria.cl")!!
        avanzar(5 * 60)
        assertEquals(ResultadoCodigo.Vencido, auth.verificarCodigo("admin@pizzeria.cl", codigo))
    }

    @Test
    fun codigoSigueValidoJustoAntesDeVencer() {
        val codigo = auth.solicitarCodigo("admin@pizzeria.cl")!!
        avanzar(5 * 60 - 1)
        assertTrue(auth.verificarCodigo("admin@pizzeria.cl", codigo) is ResultadoCodigo.Valido)
    }

    @Test
    fun codigoEsDeUnSoloUso() {
        val codigo = auth.solicitarCodigo("admin@pizzeria.cl")!!
        auth.verificarCodigo("admin@pizzeria.cl", codigo)
        assertEquals(ResultadoCodigo.SinCodigo, auth.verificarCodigo("admin@pizzeria.cl", codigo))
    }

    @Test
    fun tresIntentosFallidosInvalidanElCodigo() {
        val codigo = auth.solicitarCodigo("admin@pizzeria.cl")!!
        val malo = if (codigo == "000000") "111111" else "000000"
        assertEquals(ResultadoCodigo.Incorrecto(2), auth.verificarCodigo("admin@pizzeria.cl", malo))
        assertEquals(ResultadoCodigo.Incorrecto(1), auth.verificarCodigo("admin@pizzeria.cl", malo))
        assertEquals(ResultadoCodigo.DemasiadosIntentos, auth.verificarCodigo("admin@pizzeria.cl", malo))
        // Ni el código correcto sirve después
        assertEquals(ResultadoCodigo.SinCodigo, auth.verificarCodigo("admin@pizzeria.cl", codigo))
    }

    @Test
    fun codigoNuevoReemplazaAlAnterior() {
        val primero = auth.solicitarCodigo("admin@pizzeria.cl")!!
        var segundo = auth.solicitarCodigo("admin@pizzeria.cl")!!
        while (segundo == primero) segundo = auth.solicitarCodigo("admin@pizzeria.cl")!!
        assertTrue(auth.verificarCodigo("admin@pizzeria.cl", primero) is ResultadoCodigo.Incorrecto)
        assertTrue(auth.verificarCodigo("admin@pizzeria.cl", segundo) is ResultadoCodigo.Valido)
    }

    @Test
    fun correoInexistenteRespondeComoCodigoIncorrecto() {
        auth.solicitarCodigo("nadie@pizzeria.cl")
        assertTrue(auth.verificarCodigo("nadie@pizzeria.cl", "123456") is ResultadoCodigo.Incorrecto)
    }

    @Test
    fun sinSolicitudNoHayCodigo() {
        assertEquals(ResultadoCodigo.SinCodigo, auth.verificarCodigo("admin@pizzeria.cl", "123456"))
    }

    // ---------- Contraseña nueva ----------

    @Test
    fun validacionDeContrasenaNueva() {
        assertEquals("Ingresa la contraseña nueva", validarContrasenaNueva(""))
        assertEquals("Debe tener al menos 8 caracteres", validarContrasenaNueva("abc123"))
        assertEquals("Debe incluir al menos una letra", validarContrasenaNueva("12345678"))
        assertEquals("Debe incluir al menos un número", validarContrasenaNueva("abcdefgh"))
        assertNull(validarContrasenaNueva("pizza1234"))
    }

    @Test
    fun validacionDelFormatoDelCodigo() {
        assertEquals("Ingresa el código", validarCodigo(" "))
        assertEquals("El código tiene 6 dígitos", validarCodigo("123"))
        assertEquals("El código tiene 6 dígitos", validarCodigo("12a456"))
        assertNull(validarCodigo("123456"))
    }

    @Test
    fun cambiarContrasenaPersisteYLaAnteriorDejaDeServir() {
        val permiso = permisoPara("admin@pizzeria.cl")
        assertEquals(ResultadoCambio.Exito, auth.cambiarContrasena(permiso, "NuevaPizza1", "NuevaPizza1"))

        // Otra instancia con el mismo almacén (como reabrir la app) ve la contraseña nueva
        val reabierta = Autenticacion(almacen, reloj = { ahora }, iteraciones = 1_000)
        assertTrue(reabierta.iniciarSesion("admin@pizzeria.cl", "NuevaPizza1") is ResultadoLogin.Exito)
        assertTrue(reabierta.iniciarSesion("admin@pizzeria.cl", "Pizza2026") is ResultadoLogin.CredencialesInvalidas)
    }

    @Test
    fun contrasenaDebilONoCoincidenNoGastanElPermiso() {
        val permiso = permisoPara("admin@pizzeria.cl")
        assertTrue(auth.cambiarContrasena(permiso, "corta1", "corta1") is ResultadoCambio.ContrasenaInvalida)
        assertEquals(ResultadoCambio.NoCoinciden, auth.cambiarContrasena(permiso, "NuevaPizza1", "NuevaPizza2"))
        assertEquals(ResultadoCambio.Exito, auth.cambiarContrasena(permiso, "NuevaPizza1", "NuevaPizza1"))
    }

    @Test
    fun elPermisoEsDeUnSoloUsoYVence() {
        val permiso = permisoPara("admin@pizzeria.cl")
        auth.cambiarContrasena(permiso, "NuevaPizza1", "NuevaPizza1")
        assertEquals(ResultadoCambio.PermisoInvalido, auth.cambiarContrasena(permiso, "Otra12345", "Otra12345"))

        val otro = permisoPara("cajero@pizzeria.cl")
        avanzar(5 * 60)
        assertEquals(ResultadoCambio.PermisoInvalido, auth.cambiarContrasena(otro, "Otra12345", "Otra12345"))
        assertEquals(ResultadoCambio.PermisoInvalido, auth.cambiarContrasena("inventado", "Otra12345", "Otra12345"))
    }

    @Test
    fun cambiarContrasenaQuitaElBloqueo() {
        repeat(3) { auth.iniciarSesion("admin@pizzeria.cl", "mala") }
        auth.cambiarContrasena(permisoPara("admin@pizzeria.cl"), "NuevaPizza1", "NuevaPizza1")
        assertTrue(auth.iniciarSesion("admin@pizzeria.cl", "NuevaPizza1") is ResultadoLogin.Exito)
    }
}
