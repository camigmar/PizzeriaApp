package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.AlmacenUsuariosEnMemoria
import com.example.pizzeriaapp.logica.Autenticacion
import com.example.pizzeriaapp.ui.AuthViewModel
import com.example.pizzeriaapp.ui.PasoRecuperacion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Duration
import java.time.Instant

// AuthViewModel con el dispatcher de prueba (también como "segundo plano") y un reloj falso
// enviarCodigo es falso: guarda el código y responde si "hay permiso" de notificaciones
@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private var ahora: Instant = Instant.parse("2026-12-18T12:00:00Z")
    private val almacen = AlmacenUsuariosEnMemoria()
    private val auth = Autenticacion(almacen, reloj = { ahora }, iteraciones = 1_000)

    private var hayPermiso = true
    private var ultimoEnviado: String? = null

    private fun crearViewModel() = AuthViewModel(
        autenticacion = auth,
        enviarCodigo = { codigo ->
            ultimoEnviado = codigo
            hayPermiso
        },
        segundoPlano = dispatcher
    )

    @Before
    fun preparar() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun limpiar() {
        Dispatchers.resetMain()
    }

    @Test
    fun camposVaciosMuestranErrorBajoCadaCampo() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.ingresar()
        assertEquals("Ingresa el correo", vm.login.errorCorreo)
        assertEquals("Ingresa la contraseña", vm.login.errorContrasena)
        assertNull(vm.sesion)
    }

    @Test
    fun correoMalFormadoMuestraError() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreo("admin@")
        vm.cambiarContrasena("Pizza2026")
        vm.ingresar()
        assertEquals("Correo no válido (ejemplo: nombre@correo.cl)", vm.login.errorCorreo)
    }

    @Test
    fun loginCorrectoAbreSesionYBorraLaContrasena() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreo("admin@pizzeria.cl")
        vm.cambiarContrasena("Pizza2026")
        vm.ingresar()
        assertTrue(vm.login.procesando)
        advanceUntilIdle()

        assertEquals("admin@pizzeria.cl", vm.sesion?.correo)
        assertEquals("", vm.login.contrasena)

        vm.cerrarSesion()
        assertNull(vm.sesion)
    }

    @Test
    fun loginIncorrectoMuestraMensajeGeneral() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreo("admin@pizzeria.cl")
        vm.cambiarContrasena("mala")
        vm.ingresar()
        advanceUntilIdle()

        assertNull(vm.sesion)
        assertEquals("Correo o contraseña incorrectos. Quedan 2 intentos.", vm.login.mensaje)
        assertFalse(vm.login.procesando)
    }

    @Test
    fun bloqueoConCuentaRegresiva() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreo("admin@pizzeria.cl")
        repeat(3) {
            vm.cambiarContrasena("mala")
            vm.ingresar()
            runCurrent()
        }
        assertEquals(30L, vm.login.segundosBloqueo)
        assertFalse(vm.login.puedeIngresar)

        // Mientras está bloqueado el botón no hace nada
        vm.cambiarContrasena("Pizza2026")
        vm.ingresar()
        runCurrent()
        assertNull(vm.sesion)

        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(20L, vm.login.segundosBloqueo)

        // Pasan los 30 s (en la cuenta regresiva y en el reloj de Autenticacion)
        advanceTimeBy(20_000)
        runCurrent()
        ahora = ahora.plus(Duration.ofSeconds(30))
        assertEquals(0L, vm.login.segundosBloqueo)
        assertTrue(vm.login.puedeIngresar)

        vm.ingresar()
        advanceUntilIdle()
        assertNotNull(vm.sesion)
    }

    @Test
    fun recuperacionCompletaConNotificacion() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreo("admin@pizzeria.cl")
        vm.empezarRecuperacion()
        assertEquals("admin@pizzeria.cl", vm.recuperacion.correo)

        vm.solicitarCodigo()
        advanceUntilIdle()
        assertEquals(PasoRecuperacion.CODIGO, vm.recuperacion.paso)
        assertEquals(AuthViewModel.TEXTO_CODIGO_ENVIADO, vm.recuperacion.info)
        assertNull(vm.recuperacion.codigoDemo)   // llegó por notificación
        val codigo = ultimoEnviado!!

        vm.cambiarCodigo(codigo)
        vm.verificarCodigo()
        assertEquals(PasoRecuperacion.NUEVA, vm.recuperacion.paso)

        vm.cambiarNueva("NuevaPizza1")
        vm.cambiarConfirmacion("NuevaPizza1")
        vm.guardarContrasena()
        advanceUntilIdle()
        assertTrue(vm.recuperacion.terminado)
        assertEquals("Contraseña actualizada. Ya puedes iniciar sesión.", vm.login.aviso)
        assertEquals("admin@pizzeria.cl", vm.login.correo)

        vm.cambiarContrasena("NuevaPizza1")
        vm.ingresar()
        advanceUntilIdle()
        assertNotNull(vm.sesion)
    }

    @Test
    fun sinPermisoElCodigoSeMuestraEnPantalla() = runTest(dispatcher) {
        hayPermiso = false
        val vm = crearViewModel()
        vm.cambiarCorreoRecuperacion("cajero@pizzeria.cl")
        vm.solicitarCodigo()
        advanceUntilIdle()
        assertEquals(ultimoEnviado, vm.recuperacion.codigoDemo)
        assertNotNull(vm.recuperacion.codigoDemo)
    }

    @Test
    fun correoInexistenteAvanzaIgualSinRevelarNada() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreoRecuperacion("nadie@pizzeria.cl")
        vm.solicitarCodigo()
        advanceUntilIdle()
        assertEquals(PasoRecuperacion.CODIGO, vm.recuperacion.paso)
        assertEquals(AuthViewModel.TEXTO_CODIGO_ENVIADO, vm.recuperacion.info)
        assertNull(ultimoEnviado)   // no se envió nada

        vm.cambiarCodigo("123456")
        vm.verificarCodigo()
        assertEquals("Código incorrecto. Quedan 2 intentos.", vm.recuperacion.errorCodigo)
    }

    @Test
    fun erroresDeCorreoYCodigo() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.solicitarCodigo()
        assertEquals("Ingresa el correo", vm.recuperacion.errorCorreo)
        vm.cambiarCorreoRecuperacion("malo")
        vm.solicitarCodigo()
        assertEquals("Correo no válido (ejemplo: nombre@correo.cl)", vm.recuperacion.errorCorreo)

        vm.cambiarCorreoRecuperacion("admin@pizzeria.cl")
        vm.solicitarCodigo()
        advanceUntilIdle()
        vm.verificarCodigo()
        assertEquals("Ingresa el código", vm.recuperacion.errorCodigo)

        // Solo se aceptan dígitos, máximo 6
        vm.cambiarCodigo("12ab34567")
        assertEquals("123456", vm.recuperacion.codigo)
    }

    @Test
    fun codigoVencidoPideUnoNuevo() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreoRecuperacion("admin@pizzeria.cl")
        vm.solicitarCodigo()
        advanceUntilIdle()
        ahora = ahora.plus(Duration.ofMinutes(5))
        vm.cambiarCodigo(ultimoEnviado!!)
        vm.verificarCodigo()
        assertEquals("El código venció. Solicita uno nuevo.", vm.recuperacion.errorCodigo)
        assertEquals(PasoRecuperacion.CODIGO, vm.recuperacion.paso)
    }

    @Test
    fun contrasenaNuevaInvalidaONoCoincide() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreoRecuperacion("admin@pizzeria.cl")
        vm.solicitarCodigo()
        advanceUntilIdle()
        vm.cambiarCodigo(ultimoEnviado!!)
        vm.verificarCodigo()

        vm.guardarContrasena()
        assertEquals("Ingresa la contraseña nueva", vm.recuperacion.errorNueva)
        assertEquals("Repite la contraseña", vm.recuperacion.errorConfirmacion)

        vm.cambiarNueva("pizzapizza")
        vm.cambiarConfirmacion("otra")
        vm.guardarContrasena()
        assertEquals("Debe incluir al menos un número", vm.recuperacion.errorNueva)
        assertEquals("Las contraseñas no coinciden", vm.recuperacion.errorConfirmacion)
        assertFalse(vm.recuperacion.terminado)
    }

    @Test
    fun pasoAnteriorVuelveHastaElCorreo() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.cambiarCorreoRecuperacion("admin@pizzeria.cl")
        vm.solicitarCodigo()
        advanceUntilIdle()
        assertTrue(vm.pasoAnterior())
        assertEquals(PasoRecuperacion.CORREO, vm.recuperacion.paso)
        assertFalse(vm.pasoAnterior())
    }
}
