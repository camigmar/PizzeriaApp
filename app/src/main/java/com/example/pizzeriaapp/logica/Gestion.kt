package com.example.pizzeriaapp.logica

import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.util.NOMBRE_CLIENTE_LARGO_MINIMO
import com.example.pizzeriaapp.util.normalizarTelefono
import com.example.pizzeriaapp.util.validarCorreo
import com.example.pizzeriaapp.util.validarDireccion
import com.example.pizzeriaapp.util.validarNombre
import com.example.pizzeriaapp.util.validarTelefonoChileno

// Reglas para agregar, editar y eliminar clientes y pedidos, sin nada de Android
// Las operaciones devuelven un Resultado en vez de lanzar excepciones: la pantalla muestra el mensaje

// Motivo por el que no se pudo hacer una operación, con el texto para el usuario
sealed class ErrorGestion(val mensaje: String) {
    data object ClienteNoExiste : ErrorGestion("El cliente ya no existe. Puede que otra persona lo haya eliminado.")
    data object PedidoNoExiste : ErrorGestion("El pedido ya no existe. Puede que otra persona lo haya eliminado.")

    data class TelefonoDuplicado(val nombre: String) :
        ErrorGestion("Ya hay un cliente con ese teléfono: $nombre")

    data class ClienteConPendientes(val cantidad: Int) : ErrorGestion(
        "No se puede eliminar: tiene " +
            (if (cantidad == 1) "1 pedido pendiente" else "$cantidad pedidos pendientes") +
            ". Entrégalos o cancélalos primero para no perder a quién despacharlos."
    )

    data class PedidoNoEditable(val estado: EstadoPedido) : ErrorGestion(
        "Este pedido ya está \"$estado\" y no se puede editar. " +
            "Solo se editan pedidos \"${EstadoPedido.EN_PREPARACION}\"."
    )

    data object PedidoEnCamino : ErrorGestion(
        "No se puede eliminar un pedido \"${EstadoPedido.EN_CAMINO}\": el repartidor ya lo lleva."
    )

    data class DatosInvalidos(val detalle: String) : ErrorGestion(detalle)
}

sealed interface Resultado<out T> {
    data class Exito<out T>(val valor: T) : Resultado<T>
    data class Error(val error: ErrorGestion) : Resultado<Nothing>
}

// ---------- Clientes ----------

// Primer error de los datos del cliente, o null si todo está bien
// El correo es opcional en la ficha: solo se revisa si se escribió
fun validarDatosCliente(cliente: Cliente): String? =
    validarNombre(cliente.nombre, NOMBRE_CLIENTE_LARGO_MINIMO)
        ?: validarTelefonoChileno(cliente.contacto)
        ?: validarDireccion(cliente.direccion)
        ?: cliente.correo.takeIf { it.isNotBlank() }?.let { validarCorreo(it) }

// Otro cliente (no el mismo id) con el mismo teléfono, comparado sin separadores ni +56
fun clienteConTelefono(clientes: List<Cliente>, telefono: String, excepto: Long? = null): Cliente? {
    val buscado = normalizarTelefono(telefono)
    return clientes.find { it.id != excepto && normalizarTelefono(it.contacto) == buscado }
}

// Pedidos sin entregar ni cancelar del cliente (por id: el nombre puede repetirse)
fun pedidosPendientesDe(clienteId: Long, pedidos: List<Pedido>): List<Pedido> =
    pedidos.filter { it.cliente.id == clienteId && it.estado.esPendiente }

fun motivoNoEliminarCliente(clienteId: Long, pedidos: List<Pedido>): ErrorGestion? {
    val pendientes = pedidosPendientesDe(clienteId, pedidos).size
    return if (pendientes > 0) ErrorGestion.ClienteConPendientes(pendientes) else null
}

// ---------- Pedidos ----------

fun motivoNoEditarPedido(pedido: Pedido): ErrorGestion? =
    if (pedido.estado.admiteEditar) null else ErrorGestion.PedidoNoEditable(pedido.estado)

fun motivoNoEliminarPedido(pedido: Pedido): ErrorGestion? =
    if (pedido.estado.admiteEliminar) null else ErrorGestion.PedidoEnCamino
