package com.example.pizzeriaapp.ui

import com.example.pizzeriaapp.logica.MAX_UNIDADES_PEDIDO
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.modelo.TamanoPizza
import com.example.pizzeriaapp.util.normalizarTelefono
import com.example.pizzeriaapp.util.validarCorreo
import com.example.pizzeriaapp.util.validarDireccion
import com.example.pizzeriaapp.util.validarNombre
import com.example.pizzeriaapp.util.validarTelefonoChileno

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

// Estado completo del formulario de pedido, para crear uno nuevo o editar uno existente
// Es inmutable: cada cambio devuelve una copia nueva (así es fácil de probar y Compose detecta el cambio)
// Toda la lógica está aquí; la pantalla solo muestra estos datos y avisa lo que hace el usuario
// editando: el pedido que se edita (null al crear uno nuevo). Al editar, el cliente no se cambia
// aquí (se edita en Clientes), así que sus campos no se validan
data class FormularioPedido(
    val campos: Map<CampoCliente, EntradaTexto> = CampoCliente.entries.associateWith { EntradaTexto() },
    val notas: String = "",
    // Cantidad elegida de cada producto (solo los que tienen al menos 1)
    val cantidades: Map<Producto, Int> = emptyMap(),
    val tamano: TamanoPizza = TamanoPizza.MEDIANA,
    val extras: Set<String> = emptySet(),
    val entrega: PreferenciaEntrega = PreferenciaEntrega.DESPACHO,
    val editando: Pedido? = null,
    // true después de confirmar: evita agregar el mismo pedido dos veces con un doble toque
    val enviado: Boolean = false
) {

    companion object {
        // Formulario lleno con los datos de un pedido existente, listo para editarlo
        fun desde(pedido: Pedido) = FormularioPedido(
            campos = mapOf(
                CampoCliente.NOMBRE to EntradaTexto(pedido.cliente.nombre),
                CampoCliente.CORREO to EntradaTexto(pedido.cliente.correo),
                CampoCliente.TELEFONO to EntradaTexto(pedido.cliente.contacto),
                CampoCliente.DIRECCION to EntradaTexto(pedido.cliente.direccion)
            ),
            notas = pedido.notas.orEmpty(),
            cantidades = pedido.productos.groupingBy { it }.eachCount(),
            tamano = pedido.tamano,
            extras = pedido.extras,
            entrega = pedido.entrega,
            editando = pedido
        )
    }

    // ---------- Datos que se calculan ----------

    val esEdicion: Boolean
        get() = editando != null

    fun valor(campo: CampoCliente): String = campos[campo]?.valor.orEmpty()

    // Error del campo según las reglas de Validaciones.kt (aunque no esté tocado)
    // El teléfono debe ser chileno, igual que en la ficha del cliente
    fun error(campo: CampoCliente): String? = when (campo) {
        CampoCliente.NOMBRE -> validarNombre(valor(campo))
        CampoCliente.CORREO -> validarCorreo(valor(campo))
        CampoCliente.TELEFONO -> validarTelefonoChileno(valor(campo))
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
        get() = esEdicion || CampoCliente.entries.all { error(it) == null }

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

    fun conTamano(tamano: TamanoPizza): FormularioPedido = copy(tamano = tamano)

    // Marca o desmarca un ingrediente extra
    fun alternarExtra(ingrediente: String): FormularioPedido =
        copy(extras = if (ingrediente in extras) extras - ingrediente else extras + ingrediente)

    fun conEntrega(entrega: PreferenciaEntrega): FormularioPedido = copy(entrega = entrega)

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

    // Si el repositorio rechazó el pedido (por ejemplo, otro lo avanzó mientras se editaba),
    // se vuelve a permitir confirmar
    fun reintentar(): FormularioPedido = copy(enviado = false)

    // Cliente con los datos sin espacios sobrantes; las notas vacías quedan en null
    // Al editar se mantienen el cliente, la fecha y el id del pedido original
    private fun armarPedido(): Pedido? {
        // Una entrada por unidad, como espera Pedido (2 Pepperoni = 2 elementos)
        val productos = cantidades.flatMap { (producto, cantidad) -> List(cantidad) { producto } }
        if (productos.isEmpty()) return null
        val notasLimpias = notas.trim().ifEmpty { null }
        val original = editando
        if (original != null) {
            return Pedido(
                original.cliente, productos, notasLimpias, original.fecha, original.id,
                tamano, extras, entrega
            )
        }
        val cliente = Cliente(
            nombre = valor(CampoCliente.NOMBRE).trim(),
            telefono = normalizarTelefono(valor(CampoCliente.TELEFONO)),
            correo = valor(CampoCliente.CORREO).trim(),
            direccion = valor(CampoCliente.DIRECCION).trim()
        )
        return Pedido(cliente, productos, notasLimpias, tamano = tamano, extras = extras, entrega = entrega)
    }
}
