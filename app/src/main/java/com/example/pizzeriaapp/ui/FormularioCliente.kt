package com.example.pizzeriaapp.ui

import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.util.NOMBRE_CLIENTE_LARGO_MINIMO
import com.example.pizzeriaapp.util.normalizarTelefono
import com.example.pizzeriaapp.util.validarCorreo
import com.example.pizzeriaapp.util.validarDireccion
import com.example.pizzeriaapp.util.validarNombre
import com.example.pizzeriaapp.util.validarTelefonoChileno

// Campos de la ficha del cliente; correo y preferencias son opcionales
enum class CampoFicha { NOMBRE, TELEFONO, DIRECCION, CORREO, PREFERENCIAS }

// Largo máximo de las preferencias, para que la tarjeta de la lista no crezca sin fin
const val PREFERENCIAS_LARGO_MAXIMO = 200

// Estado de la ficha para agregar o editar un cliente (mismo estilo que FormularioPedido)
// idCliente: el cliente que se edita (null al agregar uno nuevo)
data class FormularioCliente(
    val campos: Map<CampoFicha, EntradaTexto> = CampoFicha.entries.associateWith { EntradaTexto() },
    val idCliente: Long? = null,
    // true después de guardar: evita guardar dos veces con un doble toque
    val enviado: Boolean = false
) {

    companion object {
        fun desde(cliente: Cliente) = FormularioCliente(
            campos = mapOf(
                CampoFicha.NOMBRE to EntradaTexto(cliente.nombre),
                CampoFicha.TELEFONO to EntradaTexto(cliente.contacto),
                CampoFicha.DIRECCION to EntradaTexto(cliente.direccion),
                CampoFicha.CORREO to EntradaTexto(cliente.correo),
                CampoFicha.PREFERENCIAS to EntradaTexto(cliente.preferencias)
            ),
            idCliente = cliente.id
        )
    }

    val esEdicion: Boolean
        get() = idCliente != null

    fun valor(campo: CampoFicha): String = campos[campo]?.valor.orEmpty()

    // Reglas de util/Validaciones.kt; el nombre pide al menos 2 letras
    fun error(campo: CampoFicha): String? = when (campo) {
        CampoFicha.NOMBRE -> validarNombre(valor(campo), NOMBRE_CLIENTE_LARGO_MINIMO)
        CampoFicha.TELEFONO -> validarTelefonoChileno(valor(campo))
        CampoFicha.DIRECCION -> validarDireccion(valor(campo))
        CampoFicha.CORREO -> valor(campo).takeIf { it.isNotBlank() }?.let { validarCorreo(it) }
        CampoFicha.PREFERENCIAS ->
            if (valor(campo).length > PREFERENCIAS_LARGO_MAXIMO) "Máximo $PREFERENCIAS_LARGO_MAXIMO caracteres" else null
    }

    fun errorVisible(campo: CampoFicha): String? =
        if (campos[campo]?.tocado == true) error(campo) else null

    val datosValidos: Boolean
        get() = CampoFicha.entries.all { error(it) == null }

    fun conValor(campo: CampoFicha, valor: String): FormularioCliente =
        copy(campos = campos + (campo to EntradaTexto(valor, tocado = true)))

    fun tocar(campo: CampoFicha): FormularioCliente =
        copy(campos = campos + (campo to EntradaTexto(valor(campo), tocado = true)))

    // Con datos válidos devuelve la ficha marcada como enviada y el cliente;
    // si no, marca todos los campos como tocados para que se vean los errores
    fun confirmar(): Pair<FormularioCliente, Cliente?> {
        if (!datosValidos || enviado) {
            return copy(campos = campos.mapValues { it.value.copy(tocado = true) }) to null
        }
        val cliente = Cliente(
            nombre = valor(CampoFicha.NOMBRE).trim(),
            telefono = normalizarTelefono(valor(CampoFicha.TELEFONO)),
            correo = valor(CampoFicha.CORREO).trim(),
            direccion = valor(CampoFicha.DIRECCION).trim(),
            preferencias = valor(CampoFicha.PREFERENCIAS).trim(),
            id = idCliente ?: Cliente.nuevoId()
        )
        return copy(enviado = true) to cliente
    }

    // El repositorio rechazó el cliente (por ejemplo, teléfono repetido): se puede corregir y reintentar
    fun reintentar(): FormularioCliente = copy(enviado = false)
}
