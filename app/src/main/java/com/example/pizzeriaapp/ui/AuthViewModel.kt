package com.example.pizzeriaapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pizzeriaapp.PizzeriaApp
import com.example.pizzeriaapp.enviarCodigoRecuperacion
import com.example.pizzeriaapp.logica.Autenticacion
import com.example.pizzeriaapp.logica.ResultadoCambio
import com.example.pizzeriaapp.logica.ResultadoCodigo
import com.example.pizzeriaapp.logica.ResultadoLogin
import com.example.pizzeriaapp.logica.Sesion
import com.example.pizzeriaapp.logica.validarCodigo
import com.example.pizzeriaapp.logica.validarContrasenaNueva
import com.example.pizzeriaapp.util.validarCorreo
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Campos y mensajes de la pantalla de login
data class EstadoLogin(
    val correo: String = "",
    val contrasena: String = "",
    val errorCorreo: String? = null,
    val errorContrasena: String? = null,
    // Mensaje general bajo el formulario (credenciales inválidas)
    val mensaje: String? = null,
    // Segundos de bloqueo que faltan (0: no bloqueado)
    val segundosBloqueo: Long = 0,
    // Aviso verde después de cambiar la contraseña
    val aviso: String? = null,
    val procesando: Boolean = false
) {
    val puedeIngresar: Boolean get() = !procesando && segundosBloqueo == 0L
}

enum class PasoRecuperacion { CORREO, CODIGO, NUEVA }

// Campos y mensajes del flujo "Olvidé mi contraseña"
data class EstadoRecuperacion(
    val paso: PasoRecuperacion = PasoRecuperacion.CORREO,
    val correo: String = "",
    val errorCorreo: String? = null,
    val codigo: String = "",
    val errorCodigo: String? = null,
    // Texto informativo del paso del código
    val info: String? = null,
    // Código visible solo cuando no se pudo notificar (modo demo)
    val codigoDemo: String? = null,
    val nueva: String = "",
    val confirmacion: String = "",
    val errorNueva: String? = null,
    val errorConfirmacion: String? = null,
    val procesando: Boolean = false,
    // true cuando la contraseña ya se cambió: la pantalla vuelve al login
    val terminado: Boolean = false
)

// Sesión, login y recuperación; la lógica está en Autenticacion
// enviarCodigo "envía" el código (notificación) y dice si se pudo
// segundoPlano: el hash PBKDF2 tarda, así que no corre en el hilo principal
// alCambiarSesion: avisa quién inició o cerró sesión (el repositorio lo anota en el registro de actividad)
class AuthViewModel(
    private val autenticacion: Autenticacion,
    private val enviarCodigo: (String) -> Boolean,
    private val segundoPlano: CoroutineDispatcher = Dispatchers.Default,
    private val alCambiarSesion: (Sesion?) -> Unit = {}
) : ViewModel() {

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val aplicacion = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PizzeriaApp
                AuthViewModel(
                    aplicacion.autenticacion,
                    aplicacion::enviarCodigoRecuperacion,
                    alCambiarSesion = { aplicacion.repositorio.cambiarUsuario(it?.nombre) }
                )
            }
        }

        // Mismo texto exista o no el correo, para no revelar qué cuentas hay
        const val TEXTO_CODIGO_ENVIADO =
            "Si el correo está registrado, te enviamos un código de 6 dígitos. Vence en 5 minutos."
    }

    var sesion by mutableStateOf<Sesion?>(null)
        private set

    var login by mutableStateOf(EstadoLogin())
        private set

    var recuperacion by mutableStateOf(EstadoRecuperacion())
        private set

    // Correo y permiso validados; solo los ve el ViewModel
    private var permisoCambio: String? = null
    private var cuentaRegresiva: Job? = null

    // ---------- Login ----------

    fun cambiarCorreo(valor: String) {
        login = login.copy(correo = valor, errorCorreo = null, mensaje = null, aviso = null)
    }

    fun cambiarContrasena(valor: String) {
        login = login.copy(contrasena = valor, errorContrasena = null, mensaje = null, aviso = null)
    }

    fun ingresar() {
        if (!login.puedeIngresar) return
        val errorCorreo = validarCorreo(login.correo)
        val errorContrasena = if (login.contrasena.isEmpty()) "Ingresa la contraseña" else null
        if (errorCorreo != null || errorContrasena != null) {
            login = login.copy(errorCorreo = errorCorreo, errorContrasena = errorContrasena)
            return
        }

        login = login.copy(procesando = true, mensaje = null, aviso = null)
        val correo = login.correo
        val contrasena = login.contrasena
        viewModelScope.launch {
            val resultado = try {
                withContext(segundoPlano) { autenticacion.iniciarSesion(correo, contrasena) }
            } catch (e: Exception) {
                login = login.copy(procesando = false, mensaje = "No se pudo iniciar sesión. Intenta de nuevo.")
                return@launch
            }
            when (resultado) {
                is ResultadoLogin.Exito -> {
                    login = EstadoLogin()   // no queda la contraseña en memoria
                    sesion = resultado.sesion
                    alCambiarSesion(resultado.sesion)
                }
                is ResultadoLogin.CredencialesInvalidas -> {
                    val intentos = resultado.intentosRestantes
                    login = login.copy(
                        procesando = false,
                        contrasena = "",
                        mensaje = "Correo o contraseña incorrectos. " +
                            if (intentos == 1) "Queda 1 intento." else "Quedan $intentos intentos."
                    )
                }
                is ResultadoLogin.Bloqueado -> {
                    login = login.copy(procesando = false, contrasena = "")
                    iniciarCuentaRegresiva(resultado.segundosRestantes)
                }
            }
        }
    }

    // Baja segundosBloqueo de a uno; al llegar a 0 se puede intentar otra vez
    private fun iniciarCuentaRegresiva(segundos: Long) {
        cuentaRegresiva?.cancel()
        login = login.copy(segundosBloqueo = segundos)
        cuentaRegresiva = viewModelScope.launch {
            while (login.segundosBloqueo > 0) {
                delay(1000)
                login = login.copy(segundosBloqueo = login.segundosBloqueo - 1)
            }
        }
    }

    fun cerrarSesion() {
        sesion = null
        alCambiarSesion(null)
        login = EstadoLogin()
        recuperacion = EstadoRecuperacion()
        permisoCambio = null
    }

    // ---------- Recuperación ----------

    // Al abrir "Olvidé mi contraseña" se parte del paso 1 con el correo que ya estaba escrito
    fun empezarRecuperacion() {
        permisoCambio = null
        recuperacion = EstadoRecuperacion(correo = login.correo.trim())
    }

    fun cambiarCorreoRecuperacion(valor: String) {
        recuperacion = recuperacion.copy(correo = valor, errorCorreo = null)
    }

    fun cambiarCodigo(valor: String) {
        // Solo dígitos y como máximo 6
        val limpio = valor.filter { it.isDigit() }.take(6)
        recuperacion = recuperacion.copy(codigo = limpio, errorCodigo = null)
    }

    fun cambiarNueva(valor: String) {
        recuperacion = recuperacion.copy(nueva = valor, errorNueva = null)
    }

    fun cambiarConfirmacion(valor: String) {
        recuperacion = recuperacion.copy(confirmacion = valor, errorConfirmacion = null)
    }

    // Paso 1: pide el código. También sirve para "Reenviar código"
    fun solicitarCodigo() {
        if (recuperacion.procesando) return
        validarCorreo(recuperacion.correo)?.let {
            recuperacion = recuperacion.copy(errorCorreo = it)
            return
        }
        val correo = recuperacion.correo
        recuperacion = recuperacion.copy(procesando = true)
        viewModelScope.launch {
            try {
                val codigo = withContext(segundoPlano) { autenticacion.solicitarCodigo(correo) }
                // Sin permiso de notificaciones el código se muestra en pantalla (modo demo)
                val enviado = codigo == null || enviarCodigo(codigo)
                recuperacion = recuperacion.copy(
                    paso = PasoRecuperacion.CODIGO,
                    procesando = false,
                    codigo = "",
                    errorCodigo = null,
                    info = TEXTO_CODIGO_ENVIADO,
                    codigoDemo = if (enviado) null else codigo
                )
            } catch (e: Exception) {
                recuperacion = recuperacion.copy(procesando = false, errorCorreo = "No se pudo enviar el código. Intenta de nuevo.")
            }
        }
    }

    // Paso 2: revisa el código
    fun verificarCodigo() {
        if (recuperacion.procesando) return
        validarCodigo(recuperacion.codigo)?.let {
            recuperacion = recuperacion.copy(errorCodigo = it)
            return
        }
        val resultado = autenticacion.verificarCodigo(recuperacion.correo, recuperacion.codigo)
        recuperacion = when (resultado) {
            is ResultadoCodigo.Valido -> {
                permisoCambio = resultado.permiso
                recuperacion.copy(paso = PasoRecuperacion.NUEVA, codigo = "", codigoDemo = null, info = null)
            }
            is ResultadoCodigo.Incorrecto -> recuperacion.copy(
                codigo = "",
                errorCodigo = "Código incorrecto. " +
                    if (resultado.intentosRestantes == 1) "Queda 1 intento." else "Quedan ${resultado.intentosRestantes} intentos."
            )
            ResultadoCodigo.Vencido -> codigoAgotado("El código venció. Solicita uno nuevo.")
            ResultadoCodigo.DemasiadosIntentos -> codigoAgotado("Demasiados intentos. Solicita un código nuevo.")
            ResultadoCodigo.SinCodigo -> codigoAgotado("No hay un código vigente. Solicita uno nuevo.")
        }
    }

    private fun codigoAgotado(mensaje: String) =
        recuperacion.copy(codigo = "", errorCodigo = mensaje, codigoDemo = null, info = null)

    // Paso 3: guarda la contraseña nueva
    fun guardarContrasena() {
        if (recuperacion.procesando) return
        val errorNueva = validarContrasenaNueva(recuperacion.nueva)
        val errorConfirmacion = when {
            recuperacion.confirmacion.isEmpty() -> "Repite la contraseña"
            recuperacion.confirmacion != recuperacion.nueva -> "Las contraseñas no coinciden"
            else -> null
        }
        if (errorNueva != null || errorConfirmacion != null) {
            recuperacion = recuperacion.copy(errorNueva = errorNueva, errorConfirmacion = errorConfirmacion)
            return
        }

        val permiso = permisoCambio
        if (permiso == null) {
            volverAlCorreo("La sesión de recuperación expiró. Solicita un código nuevo.")
            return
        }
        val nueva = recuperacion.nueva
        val confirmacion = recuperacion.confirmacion
        recuperacion = recuperacion.copy(procesando = true)
        viewModelScope.launch {
            val resultado = try {
                withContext(segundoPlano) { autenticacion.cambiarContrasena(permiso, nueva, confirmacion) }
            } catch (e: Exception) {
                recuperacion = recuperacion.copy(procesando = false, errorNueva = "No se pudo guardar. Intenta de nuevo.")
                return@launch
            }
            when (resultado) {
                ResultadoCambio.Exito -> {
                    permisoCambio = null
                    val correo = recuperacion.correo.trim()
                    recuperacion = EstadoRecuperacion(terminado = true)
                    login = EstadoLogin(correo = correo, aviso = "Contraseña actualizada. Ya puedes iniciar sesión.")
                    cuentaRegresiva?.cancel()
                }
                is ResultadoCambio.ContrasenaInvalida ->
                    recuperacion = recuperacion.copy(procesando = false, errorNueva = resultado.mensaje)
                ResultadoCambio.NoCoinciden ->
                    recuperacion = recuperacion.copy(procesando = false, errorConfirmacion = "Las contraseñas no coinciden")
                ResultadoCambio.PermisoInvalido -> {
                    permisoCambio = null
                    volverAlCorreo("La sesión de recuperación expiró. Solicita un código nuevo.")
                }
            }
        }
    }

    // Botón "atrás" dentro del flujo; devuelve false si ya estaba en el primer paso (sale al login)
    fun pasoAnterior(): Boolean {
        return when (recuperacion.paso) {
            PasoRecuperacion.CORREO -> false
            PasoRecuperacion.CODIGO -> {
                recuperacion = recuperacion.copy(paso = PasoRecuperacion.CORREO, codigo = "", errorCodigo = null, codigoDemo = null, info = null)
                true
            }
            PasoRecuperacion.NUEVA -> {
                volverAlCorreo(null)
                true
            }
        }
    }

    private fun volverAlCorreo(error: String?) {
        permisoCambio = null
        recuperacion = EstadoRecuperacion(correo = recuperacion.correo, errorCorreo = error)
    }
}
