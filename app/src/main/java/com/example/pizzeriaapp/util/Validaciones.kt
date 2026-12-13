package com.example.pizzeriaapp.util

// El correo es válido si tiene la forma usuario@dominio.ext (antes era regexCorreo dentro de main)
val REGEX_CORREO = Regex("^[\\w.+-]+@[\\w-]+\\.[\\w.]+$")

// Indica si el correo (sin espacios al inicio ni al final) tiene un formato válido
fun esCorreoValido(correo: String): Boolean {
    return REGEX_CORREO.matches(correo.trim())
}

// ---------- Datos del cliente en el formulario de nuevo pedido ----------
// Cada función devuelve el mensaje de error, o null si el valor es válido
// Son puras: no dependen de la pantalla y se prueban por separado

// Largo mínimo del nombre (sin contar espacios al inicio ni al final)
const val NOMBRE_LARGO_MINIMO = 3

// Cantidad de dígitos aceptada para el teléfono (fijo o celular, con o sin código de país)
val TELEFONO_LARGO = 8..12

fun validarNombre(nombre: String): String? {
    val limpio = nombre.trim()
    return when {
        limpio.isEmpty() -> "Ingresa el nombre"
        limpio.length < NOMBRE_LARGO_MINIMO -> "Debe tener al menos $NOMBRE_LARGO_MINIMO letras"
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
