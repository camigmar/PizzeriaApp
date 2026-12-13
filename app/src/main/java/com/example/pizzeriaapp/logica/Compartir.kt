package com.example.pizzeriaapp.logica

import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.util.formatearMonto

// Textos para enviar un pedido por correo o mensaje (Intent ACTION_SEND) y para mostrar su detalle
// Son funciones puras: solo leen el pedido

// Asunto del correo (EXTRA_SUBJECT)
fun asuntoParaCompartir(pedido: Pedido): String {
    return "Pedido N° ${pedido.id} de ${pedido.cliente.nombre}"
}

// Cuerpo del mensaje (EXTRA_TEXT): cliente, estado, productos, total, notas si hay, y el enlace
fun textoParaCompartir(pedido: Pedido): String {
    val texto = StringBuilder()
    texto.appendLine("Pedido N° ${pedido.id}")
    texto.appendLine("Cliente: ${pedido.cliente.nombre}")
    texto.appendLine("Estado: ${pedido.estado}")
    texto.appendLine("Productos: ${pedido.resumirProductos()}")
    texto.appendLine("Total: ${formatearMonto(pedido.calcularTotal())}")
    pedido.notas?.let { texto.appendLine("Notas: $it") }
    texto.appendLine()
    texto.append("Ver en la app: ${enlaceDePedido(pedido.id)}")
    return texto.toString()
}

// Una línea del detalle: producto, cuántas unidades y cuánto suman
data class LineaProducto(val nombre: String, val cantidad: Int, val precioUnitario: Double) {
    val subtotal: Double
        get() = precioUnitario * cantidad
}

// Productos del pedido agrupados por nombre, en el orden en que aparecen
fun lineasDe(pedido: Pedido): List<LineaProducto> {
    return pedido.productos.groupBy { it.nombre }.map { (nombre, iguales) ->
        LineaProducto(nombre, iguales.size, iguales.first().precio)
    }
}
