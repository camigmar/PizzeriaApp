package com.example.pizzeriaapp.logica

import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// Inicio de sesión y recuperación de contraseña, sin nada de Android (se prueba con JUnit)
// Las contraseñas nunca se guardan: solo su hash PBKDF2 con un salt aleatorio por cuenta

// ---------- Reglas ----------

const val MAX_INTENTOS_LOGIN = 3
val DURACION_BLOQUEO: Duration = Duration.ofSeconds(30)
const val LARGO_CODIGO = 6
val VIGENCIA_CODIGO: Duration = Duration.ofMinutes(5)
const val MAX_INTENTOS_CODIGO = 3
const val LARGO_MINIMO_CONTRASENA = 8

// Iteraciones de PBKDF2: más iteraciones = más lento adivinar por fuerza bruta
const val ITERACIONES_PBKDF2 = 120_000

// ---------- Datos ----------

// Lo que se guarda de cada cuenta: el hash y su salt (en Base64), nunca la contraseña
data class CuentaGuardada(
    val correo: String,
    val nombre: String,
    val salt: String,
    val hash: String,
    val iteraciones: Int
)

// Usuario con la sesión abierta
data class Sesion(val correo: String, val nombre: String)

// Dónde se guardan las cuentas: SharedPreferences en la app, memoria en las pruebas
interface AlmacenUsuarios {
    fun buscar(correo: String): CuentaGuardada?
    fun guardar(cuenta: CuentaGuardada)
}

class AlmacenUsuariosEnMemoria : AlmacenUsuarios {
    private val cuentas = mutableMapOf<String, CuentaGuardada>()
    override fun buscar(correo: String): CuentaGuardada? = cuentas[correo]
    override fun guardar(cuenta: CuentaGuardada) {
        cuentas[cuenta.correo] = cuenta
    }
}

// ---------- Resultados ----------

sealed interface ResultadoLogin {
    data class Exito(val sesion: Sesion) : ResultadoLogin
    data class CredencialesInvalidas(val intentosRestantes: Int) : ResultadoLogin
    data class Bloqueado(val segundosRestantes: Long) : ResultadoLogin
}

sealed interface ResultadoCodigo {
    // permiso: llave de un solo uso para definir la contraseña nueva
    data class Valido(val permiso: String) : ResultadoCodigo
    data class Incorrecto(val intentosRestantes: Int) : ResultadoCodigo
    data object Vencido : ResultadoCodigo
    data object DemasiadosIntentos : ResultadoCodigo
    // No hay código pendiente (nunca se pidió o ya se usó)
    data object SinCodigo : ResultadoCodigo
}

sealed interface ResultadoCambio {
    data object Exito : ResultadoCambio
    data class ContrasenaInvalida(val mensaje: String) : ResultadoCambio
    data object NoCoinciden : ResultadoCambio
    // El permiso no existe, ya se usó o venció: hay que pedir otro código
    data object PermisoInvalido : ResultadoCambio
}

// ---------- Validaciones (devuelven el error o null) ----------

fun validarContrasenaNueva(contrasena: String): String? = when {
    contrasena.isEmpty() -> "Ingresa la contraseña nueva"
    contrasena.length < LARGO_MINIMO_CONTRASENA -> "Debe tener al menos $LARGO_MINIMO_CONTRASENA caracteres"
    contrasena.none { it.isLetter() } -> "Debe incluir al menos una letra"
    contrasena.none { it.isDigit() } -> "Debe incluir al menos un número"
    else -> null
}

fun validarCodigo(codigo: String): String? {
    val limpio = codigo.trim()
    return when {
        limpio.isEmpty() -> "Ingresa el código"
        limpio.length != LARGO_CODIGO || !limpio.all { it in '0'..'9' } -> "El código tiene $LARGO_CODIGO dígitos"
        else -> null
    }
}

// Correo sin espacios y en minúsculas: así "Admin@Pizzeria.cl " es la misma cuenta
fun normalizarCorreo(correo: String): String = correo.trim().lowercase()

// ---------- Hash ----------

object Contrasenas {
    private val aleatorio = SecureRandom()

    fun generarSalt(): ByteArray = ByteArray(16).also { aleatorio.nextBytes(it) }

    fun hash(contrasena: String, salt: ByteArray, iteraciones: Int): ByteArray {
        val spec = PBEKeySpec(contrasena.toCharArray(), salt, iteraciones, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun crearCuenta(correo: String, nombre: String, contrasena: String, iteraciones: Int): CuentaGuardada {
        val salt = generarSalt()
        val base64 = Base64.getEncoder()
        return CuentaGuardada(
            correo = normalizarCorreo(correo),
            nombre = nombre,
            salt = base64.encodeToString(salt),
            hash = base64.encodeToString(hash(contrasena, salt, iteraciones)),
            iteraciones = iteraciones
        )
    }

    // MessageDigest.isEqual compara en tiempo constante (no da pistas por lo que tarda)
    fun verificar(contrasena: String, cuenta: CuentaGuardada): Boolean {
        val decodificador = Base64.getDecoder()
        val calculado = hash(contrasena, decodificador.decode(cuenta.salt), cuenta.iteraciones)
        return MessageDigest.isEqual(calculado, decodificador.decode(cuenta.hash))
    }
}

// ---------- Servicio ----------

// reloj se inyecta como en PizzeriaRepositorio: las pruebas lo adelantan para vencer códigos y bloqueos
// Los intentos y códigos viven en memoria; las cuentas, en el almacén
// @Synchronized: el ViewModel lo llama desde un hilo de fondo
class Autenticacion(
    private val almacen: AlmacenUsuarios,
    private val reloj: () -> Instant = Instant::now,
    private val iteraciones: Int = ITERACIONES_PBKDF2
) {

    companion object {
        // Cuentas de demostración: se crean (con hash) la primera vez si no existen
        // Al cambiar la contraseña, la nueva queda guardada y esta ya no sirve
        val USUARIOS_DEMO = listOf(
            Triple("admin@pizzeria.cl", "Administración", "Pizza2026"),
            Triple("cajero@pizzeria.cl", "Caja", "Cajero2026")
        )
    }

    private data class Intentos(val fallidos: Int = 0, val bloqueadoHasta: Instant? = null)
    private data class CodigoPendiente(val codigo: String, val vence: Instant, val intentos: Int = 0)
    private data class Permiso(val correo: String, val vence: Instant)

    private val aleatorio = SecureRandom()
    private val intentos = mutableMapOf<String, Intentos>()
    private val codigos = mutableMapOf<String, CodigoPendiente>()
    private val permisos = mutableMapOf<String, Permiso>()

    // Cuenta falsa para que un correo inexistente tarde lo mismo que uno real
    private val cuentaSenuelo by lazy { Contrasenas.crearCuenta("x@x.cl", "", "senuelo0", iteraciones) }

    private var demoCreados = false

    @Synchronized
    private fun crearUsuariosDemo() {
        if (demoCreados) return
        USUARIOS_DEMO.forEach { (correo, nombre, contrasena) ->
            if (almacen.buscar(correo) == null) {
                almacen.guardar(Contrasenas.crearCuenta(correo, nombre, contrasena, iteraciones))
            }
        }
        demoCreados = true
    }

    // ---------- Inicio de sesión ----------

    // El bloqueo cuenta por correo, exista o no, para no revelar qué correos están registrados
    @Synchronized
    fun iniciarSesion(correo: String, contrasena: String): ResultadoLogin {
        crearUsuariosDemo()
        val clave = normalizarCorreo(correo)
        val ahora = reloj()

        var estado = intentos[clave] ?: Intentos()
        val hasta = estado.bloqueadoHasta
        if (hasta != null) {
            if (ahora.isBefore(hasta)) return ResultadoLogin.Bloqueado(segundosHasta(ahora, hasta))
            estado = Intentos()   // pasó el bloqueo: parte de cero
        }

        val cuenta = almacen.buscar(clave)
        val coincide = Contrasenas.verificar(contrasena, cuenta ?: cuentaSenuelo)
        if (cuenta != null && coincide) {
            intentos.remove(clave)
            return ResultadoLogin.Exito(Sesion(cuenta.correo, cuenta.nombre))
        }

        val fallidos = estado.fallidos + 1
        return if (fallidos >= MAX_INTENTOS_LOGIN) {
            intentos[clave] = Intentos(fallidos, ahora.plus(DURACION_BLOQUEO))
            ResultadoLogin.Bloqueado(DURACION_BLOQUEO.seconds)
        } else {
            intentos[clave] = Intentos(fallidos)
            ResultadoLogin.CredencialesInvalidas(MAX_INTENTOS_LOGIN - fallidos)
        }
    }

    // ---------- Recuperación ----------

    // Siempre se genera un código (también para correos inexistentes, que nunca se envía),
    // así verificarCodigo responde igual en ambos casos
    // Devuelve el código solo si la cuenta existe, para "enviarlo"; un código nuevo reemplaza al anterior
    @Synchronized
    fun solicitarCodigo(correo: String): String? {
        crearUsuariosDemo()
        val clave = normalizarCorreo(correo)
        val codigo = (0 until LARGO_CODIGO).joinToString("") { aleatorio.nextInt(10).toString() }
        codigos[clave] = CodigoPendiente(codigo, reloj().plus(VIGENCIA_CODIGO))
        return if (almacen.buscar(clave) != null) codigo else null
    }

    @Synchronized
    fun verificarCodigo(correo: String, codigo: String): ResultadoCodigo {
        val clave = normalizarCorreo(correo)
        val pendiente = codigos[clave] ?: return ResultadoCodigo.SinCodigo
        val ahora = reloj()

        if (!ahora.isBefore(pendiente.vence)) {
            codigos.remove(clave)
            return ResultadoCodigo.Vencido
        }
        if (pendiente.intentos >= MAX_INTENTOS_CODIGO) {
            codigos.remove(clave)
            return ResultadoCodigo.DemasiadosIntentos
        }

        val coincide = MessageDigest.isEqual(pendiente.codigo.toByteArray(), codigo.trim().toByteArray())
        if (coincide) {
            codigos.remove(clave)   // un solo uso
            val permiso = Base64.getUrlEncoder().encodeToString(ByteArray(32).also { aleatorio.nextBytes(it) })
            permisos[permiso] = Permiso(clave, ahora.plus(VIGENCIA_CODIGO))
            return ResultadoCodigo.Valido(permiso)
        }

        val usados = pendiente.intentos + 1
        return if (usados >= MAX_INTENTOS_CODIGO) {
            codigos.remove(clave)
            ResultadoCodigo.DemasiadosIntentos
        } else {
            codigos[clave] = pendiente.copy(intentos = usados)
            ResultadoCodigo.Incorrecto(MAX_INTENTOS_CODIGO - usados)
        }
    }

    // Revisa la contraseña antes de gastar el permiso: si es débil se puede corregir y reintentar
    @Synchronized
    fun cambiarContrasena(permiso: String, nueva: String, confirmacion: String): ResultadoCambio {
        val datos = permisos[permiso]
        if (datos == null || !reloj().isBefore(datos.vence)) {
            permisos.remove(permiso)
            return ResultadoCambio.PermisoInvalido
        }
        validarContrasenaNueva(nueva)?.let { return ResultadoCambio.ContrasenaInvalida(it) }
        if (nueva != confirmacion) return ResultadoCambio.NoCoinciden

        permisos.remove(permiso)
        val cuenta = almacen.buscar(datos.correo) ?: return ResultadoCambio.PermisoInvalido
        almacen.guardar(Contrasenas.crearCuenta(cuenta.correo, cuenta.nombre, nueva, iteraciones))
        intentos.remove(datos.correo)   // con la contraseña nueva se quita el bloqueo
        return ResultadoCambio.Exito
    }

    // Segundos que faltan, redondeando hacia arriba (con 0,2 s restantes se muestra "1 s")
    private fun segundosHasta(ahora: Instant, hasta: Instant): Long {
        val milis = Duration.between(ahora, hasta).toMillis()
        return (milis + 999) / 1000
    }
}
