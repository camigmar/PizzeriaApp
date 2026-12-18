package com.example.pizzeriaapp.logica

import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega
import com.example.pizzeriaapp.util.normalizarTelefono
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

// Búsqueda, filtros y orden de las listas de pedidos y clientes
// Funciones puras: reciben la lista y el filtro y devuelven una lista nueva (la original no cambia)

// ---------- Texto ----------

// Minúsculas, sin tildes ni espacios sobrantes: "  Muñoz " y "munoz" se comparan igual
fun normalizarTexto(texto: String): String =
    Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")

// Orden alfabético en español (la Á va con la A y la Ñ después de la N), sin importar mayúsculas
private val ORDEN_ESPANOL: Collator = Collator.getInstance(Locale.forLanguageTag("es-CL")).apply {
    strength = Collator.PRIMARY
}

// ---------- Pedidos ----------

enum class OrdenPedidos(val texto: String) {
    RECIENTES("Más recientes"),
    MONTO("Monto mayor a menor"),
    CLIENTE("Cliente A–Z")
}

// Filtro de la lista de pedidos; los valores vacíos o null no filtran
// estados: varios a la vez (vacío = todos)
data class FiltroPedidos(
    val busqueda: String = "",
    val estados: Set<EstadoPedido> = emptySet(),
    val entrega: PreferenciaEntrega? = null,
    val repartidor: String? = null,
    val orden: OrdenPedidos = OrdenPedidos.RECIENTES
) {
    // true si algo está filtrando (el orden no cuenta: no oculta pedidos)
    val activo: Boolean
        get() = busqueda.isNotBlank() || estados.isNotEmpty() || entrega != null || repartidor != null

    fun alternarEstado(estado: EstadoPedido) =
        copy(estados = if (estado in estados) estados - estado else estados + estado)

    // Tocar la opción ya elegida la quita (vuelve a "todas")
    fun alternarEntrega(opcion: PreferenciaEntrega) = copy(entrega = if (entrega == opcion) null else opcion)

    fun alternarRepartidor(nombre: String) = copy(repartidor = if (repartidor == nombre) null else nombre)

    // Quita búsqueda y filtros, pero conserva el orden elegido
    fun limpiar() = FiltroPedidos(orden = orden)
}

// La búsqueda encuentra por nombre del cliente, por producto o por N° de pedido
// ("12", "#12" o "N° 12" buscan los pedidos cuyo número contiene 12)
fun coincideBusqueda(pedido: Pedido, busqueda: String): Boolean {
    val texto = normalizarTexto(busqueda)
    if (texto.isEmpty()) return true
    val numero = texto.removePrefix("#").removePrefix("n°").removePrefix("nº").removePrefix("n ").trim()
    if (numero.isNotEmpty() && numero.all { it.isDigit() } && pedido.id.toString().contains(numero)) return true
    if (normalizarTexto(pedido.cliente.nombre).contains(texto)) return true
    return pedido.productos.any { normalizarTexto(it.nombre).contains(texto) }
}

fun filtrarPedidos(pedidos: List<Pedido>, filtro: FiltroPedidos): List<Pedido> {
    val filtrados = pedidos.filter { pedido ->
        (filtro.estados.isEmpty() || pedido.estado in filtro.estados) &&
            (filtro.entrega == null || pedido.entrega == filtro.entrega) &&
            (filtro.repartidor == null || pedido.repartidor == filtro.repartidor) &&
            coincideBusqueda(pedido, filtro.busqueda)
    }
    return ordenarPedidos(filtrados, filtro.orden)
}

fun ordenarPedidos(pedidos: List<Pedido>, orden: OrdenPedidos): List<Pedido> = when (orden) {
    // Fecha más nueva primero; el mismo día, el creado después (id mayor) primero
    OrdenPedidos.RECIENTES -> pedidos.sortedWith(compareByDescending<Pedido> { it.fecha }.thenByDescending { it.id })
    // El total se calcula una sola vez por pedido (incluye promociones e impuesto)
    OrdenPedidos.MONTO -> pedidos.map { it to it.calcularTotal() }
        .sortedWith(compareByDescending<Pair<Pedido, Double>> { it.second }.thenBy { it.first.id })
        .map { it.first }
    OrdenPedidos.CLIENTE -> pedidos.sortedWith(
        Comparator<Pedido> { a, b -> ORDEN_ESPANOL.compare(a.cliente.nombre, b.cliente.nombre) }.thenBy { it.id }
    )
}

// ---------- Clientes ----------

enum class OrdenClientes(val texto: String) {
    NOMBRE("Nombre A–Z"),
    PEDIDOS("Más pedidos")
}

data class FiltroClientes(
    val busqueda: String = "",
    val orden: OrdenClientes = OrdenClientes.NOMBRE
) {
    val activo: Boolean
        get() = busqueda.isNotBlank()
}

// Un cliente con la cantidad de pedidos que tiene (de cualquier estado)
data class ClienteConPedidos(val cliente: Cliente, val pedidos: Int)

// El teléfono se encuentra aunque se escriba con +56, espacios o guiones:
// se comparan solo los dígitos, con el número guardado con y sin el 56 del país
// Se exigen al menos 3 dígitos para no mezclar con nombres que tengan algún número
fun coincideTelefono(telefono: String, busqueda: String): Boolean {
    val digitos = busqueda.filter { it.isDigit() }
    if (digitos.length < 3) return false
    val nacional = normalizarTelefono(telefono)
    return nacional.contains(digitos) || "56$nacional".contains(digitos)
}

fun filtrarClientes(clientes: List<Cliente>, pedidos: List<Pedido>, filtro: FiltroClientes): List<ClienteConPedidos> {
    val cantidades = pedidos.groupingBy { it.cliente.id }.eachCount()
    val texto = normalizarTexto(filtro.busqueda)
    val encontrados = clientes
        .filter { texto.isEmpty() || normalizarTexto(it.nombre).contains(texto) || coincideTelefono(it.contacto, filtro.busqueda) }
        .map { ClienteConPedidos(it, cantidades[it.id] ?: 0) }

    val porNombre = Comparator<ClienteConPedidos> { a, b -> ORDEN_ESPANOL.compare(a.cliente.nombre, b.cliente.nombre) }
    return when (filtro.orden) {
        OrdenClientes.NOMBRE -> encontrados.sortedWith(porNombre.thenBy { it.cliente.id })
        // Con la misma cantidad, por nombre
        OrdenClientes.PEDIDOS -> encontrados.sortedWith(
            compareByDescending<ClienteConPedidos> { it.pedidos }.then(porNombre).thenBy { it.cliente.id }
        )
    }
}

// Texto del contador: "1 pedido", "3 pedidos"
fun textoCantidad(cantidad: Int, singular: String, plural: String): String =
    if (cantidad == 1) "1 $singular" else "$cantidad $plural"
