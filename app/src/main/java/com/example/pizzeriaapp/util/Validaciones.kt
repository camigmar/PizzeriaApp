package com.example.pizzeriaapp.util

// El correo es válido si tiene la forma usuario@dominio.ext (antes era regexCorreo dentro de main)
val REGEX_CORREO = Regex("^[\\w.+-]+@[\\w-]+\\.[\\w.]+$")

// Indica si el correo (sin espacios al inicio ni al final) tiene un formato válido
fun esCorreoValido(correo: String): Boolean {
    return REGEX_CORREO.matches(correo.trim())
}

// ---------- Datos del cliente (formulario de nuevo pedido y ficha del cliente) ----------
// Cada función devuelve el mensaje de error, o null si el valor es válido
// Son puras: no dependen de la pantalla y se prueban por separado

// Largo mínimo del nombre en el formulario de pedido (sin contar espacios al inicio ni al final)
const val NOMBRE_LARGO_MINIMO = 3

// Largo mínimo del nombre en la ficha del cliente
const val NOMBRE_CLIENTE_LARGO_MINIMO = 2

// Cantidad de dígitos aceptada para el teléfono (fijo o celular, con o sin código de país)
val TELEFONO_LARGO = 8..12

// minimo: cada pantalla puede pedir su propio largo (por defecto el del formulario de pedido)
fun validarNombre(nombre: String, minimo: Int = NOMBRE_LARGO_MINIMO): String? {
    val limpio = nombre.trim()
    return when {
        limpio.isEmpty() -> "Ingresa el nombre"
        limpio.length < minimo -> "Debe tener al menos $minimo letras"
        else -> null
    }
}

fun validarCorreo(correo: String): String? {
    return when {
        correo.isBlank() -> "Ingresa el correo"
        !esCorreoValido(correo) -> "Correo no válido (ejemplo: nombre@correo.cl)"
        else -> null
    }
}

// Solo dígitos: sin espacios, +, guiones ni paréntesis
fun validarTelefono(telefono: String): String? {
    val limpio = telefono.trim()
    return when {
        limpio.isEmpty() -> "Ingresa el teléfono"
        !limpio.all { it in '0'..'9' } -> "Solo números, sin espacios ni símbolos"
        limpio.length !in TELEFONO_LARGO -> "Debe tener entre ${TELEFONO_LARGO.first} y ${TELEFONO_LARGO.last} dígitos"
        else -> null
    }
}

fun validarDireccion(direccion: String): String? {
    return if (direccion.isBlank()) "Ingresa la dirección" else null
}

// ---------- Teléfono chileno ----------
// En Chile todos los números tienen 9 dígitos: celulares desde 9 y fijos desde 2 al 8
// (ejemplo: 912345678 o 223456789). Se acepta el código de país 56, con o sin +,
// y espacios, guiones, puntos o paréntesis para escribirlo como se acostumbra

// Lo que se ignora al escribir el número
private val SEPARADORES_TELEFONO = setOf(' ', '-', '.', '(', ')')

// Número de 9 dígitos sin código de país ni separadores, o null si no es chileno válido
fun telefonoChileno(telefono: String): String? {
    var limpio = telefono.trim().filterNot { it in SEPARADORES_TELEFONO }
    if (limpio.startsWith("+")) {
        if (!limpio.startsWith("+56")) return null
        limpio = limpio.drop(1)
    }
    if (!limpio.all { it in '0'..'9' }) return null
    if (limpio.length == 11 && limpio.startsWith("56")) limpio = limpio.drop(2)
    return if (limpio.length == 9 && limpio[0] in '2'..'9') limpio else null
}

fun validarTelefonoChileno(telefono: String): String? {
    val sinSeparadores = telefono.trim().filterNot { it in SEPARADORES_TELEFONO }
    return when {
        sinSeparadores.isEmpty() -> "Ingresa el teléfono"
        !sinSeparadores.removePrefix("+").all { it in '0'..'9' } -> "Solo números (puedes usar +56, espacios y guiones)"
        telefonoChileno(telefono) == null -> "Teléfono chileno no válido (ejemplo: 912345678 o +56 9 1234 5678)"
        else -> null
    }
}

// Forma única del teléfono para guardarlo y compararlo: "+56 9 1234 5678" y "912345678" son el mismo
// Si no es un número chileno válido quedan solo sus dígitos
fun normalizarTelefono(telefono: String): String =
    telefonoChileno(telefono) ?: telefono.filter { it in '0'..'9' }
