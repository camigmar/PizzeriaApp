package com.example.pizzeriaapp.ui

import com.example.pizzeriaapp.logica.MAX_UNIDADES_PEDIDO
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.util.validarCorreo
import com.example.pizzeriaapp.util.validarDireccion
import com.example.pizzeriaapp.util.validarNombre
import com.example.pizzeriaapp.util.validarTelefono

// Campos de texto con datos del cliente (los mismos de la clase Cliente)
enum class CampoCliente { NOMBRE, CORREO, TELEFONO, DIRECCION }

// Valor de un campo y si el usuario ya lo tocó (escribió en él o salió de él)
// El error solo se muestra en los campos tocados, para no llenar de errores un formulario vacío
data class EntradaTexto(val valor: String = "", val tocado: Boolean = false)

// Montos del pedido calculados con las funciones existentes de Pedido
data class TotalesPedido(val subtotal: Double, val descuento: Double, val impuesto: Double, val total: Double) {
    companion object {
        fun de(pedido: Pedido) = TotalesPedido(
            pedido.calcularSubtotal(), pedido.calcularDescuento(), pedido.calcularImpuesto(), pedido.calcularTotal()
        )
    }
}

// Estado completo del formulario de nuevo pedido
// Es inmutable: cada cambio devuelve una copia nueva (así es fácil de probar y Compose detecta el cambio)
// Toda la lógica está aquí; la pantalla solo muestra estos datos y avisa lo que hace el usuario
data class FormularioPedido(
    val campos: Map<CampoCliente, EntradaTexto> = CampoCliente.entries.associateWith { EntradaTexto() },
    val notas: String = "",
    // Cantidad elegida de cada producto (solo los que tienen al menos 1)
    val cantidades: Map<Producto, Int> = emptyMap(),
    // true después de confirmar: evita agregar el mismo pedido dos veces con un doble toque
    val enviado: Boolean = false
) {

    // ---------- Datos que se calculan ----------

    fun valor(campo: CampoCliente): String = campos[campo]?.valor.orEmpty()

    // Error del campo según las reglas de Validaciones.kt (aunque no esté tocado)
    fun error(campo: CampoCliente): String? = when (campo) {
        CampoCliente.NOMBRE -> validarNombre(valor(campo))
        CampoCliente.CORREO -> validarCorreo(valor(campo))
        CampoCliente.TELEFONO -> validarTelefono(valor(campo))
        CampoCliente.DIRECCION -> validarDireccion(valor(campo))
    }

    // Error que se muestra en pantalla: solo si el campo ya fue tocado
    fun errorVisible(campo: CampoCliente): String? =
        if (campos[campo]?.tocado == true) error(campo) else null

    fun cantidad(producto: Producto): Int = cantidades[producto] ?: 0

    val totalUnidades: Int
        get() = cantidades.values.sum()

    // Al llegar al tope ya no se puede sumar ningún producto más
    val puedeAgregarMas: Boolean
        get() = totalUnidades < MAX_UNIDADES_PEDIDO

    val datosValidos: Boolean
        get() = CampoCliente.entries.all { error(it) == null }

    // El botón "Confirmar pedido" se habilita con datos válidos y al menos un producto
    val puedeConfirmar: Boolean
        get() = datosValidos && totalUnidades > 0 && !enviado

    // Pedido armado con lo que hay escrito ahora (null si no hay productos)
    // Se calcula una sola vez por estado; sirve para los totales en vivo y para confirmar
    val pedidoActual: Pedido? by lazy { armarPedido() }

    // Subtotal, descuento, impuesto y total del pedido actual (null si no hay productos)
    val totales: TotalesPedido?
        get() = pedidoActual?.let { TotalesPedido.de(it) }

    // ---------- Cambios: cada uno devuelve un formulario nuevo ----------

    // Escribir en un campo lo marca como tocado
    fun conValor(campo: CampoCliente, valor: String): FormularioPedido =
        copy(campos = campos + (campo to EntradaTexto(valor, tocado = true)))

    // Salir de un campo (aunque esté vacío) también lo marca como tocado
    fun tocar(campo: CampoCliente): FormularioPedido =
        copy(campos = campos + (campo to EntradaTexto(valor(campo), tocado = true)))

    fun tocarTodos(): FormularioPedido =
        copy(campos = campos.mapValues { it.value.copy(tocado = true) })

    fun conNotas(notas: String): FormularioPedido = copy(notas = notas)

    // Suma una unidad si todavía no se llega al tope del pedido
    fun sumar(producto: Producto): FormularioPedido {
        if (!puedeAgregarMas) return this
        return copy(cantidades = cantidades + (producto to cantidad(producto) + 1))
    }

    // Resta una unidad; al llegar a 0 el producto sale del pedido
    fun restar(producto: Producto): FormularioPedido {
        val actual = cantidad(producto)
        if (actual == 0) return this
        return copy(cantidades = if (actual == 1) cantidades - producto else cantidades + (producto to actual - 1))
    }

    // Si se puede confirmar devuelve el formulario marcado como enviado y el pedido nuevo;
    // si no, marca todos los campos como tocados (para que se vean los errores) y no hay pedido
    fun confirmar(): Pair<FormularioPedido, Pedido?> {
        val pedido = pedidoActual
        if (!puedeConfirmar || pedido == null) return tocarTodos() to null
        return copy(enviado = true) to pedido
    }

    // Cliente con los datos sin espacios sobrantes; las notas vacías quedan en null
    private fun armarPedido(): Pedido? {
        // Una entrada por unidad, como espera Pedido (2 Pepperoni = 2 elementos)
        val productos = cantidades.flatMap { (producto, cantidad) -> List(cantidad) { producto } }
        if (productos.isEmpty()) return null
        val cliente = Cliente(
            nombre = valor(CampoCliente.NOMBRE).trim(),
            telefono = valor(CampoCliente.TELEFONO).trim(),
            correo = valor(CampoCliente.CORREO).trim(),
            direccion = valor(CampoCliente.DIRECCION).trim()
        )
        return Pedido(cliente, productos, notas.trim().ifEmpty { null })
    }
}
