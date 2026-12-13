package com.example.pizzeriaapp.logica

import com.example.pizzeriaapp.modelo.Pedido
import kotlin.math.roundToLong

// Datos que PedidosProvider entrega a otras apps y que se exportan en CSV
// Solo lógica pura (sin clases de Android) para poder probarla con pruebas unitarias
//
// Se exportan SOLO datos del pedido y el nombre del cliente:
// el correo, el teléfono y la dirección son datos personales y no salen de la app

// Dirección del provider (la misma que android:authorities en el AndroidManifest)
const val AUTORIDAD_PEDIDOS = "com.example.pizzeriaapp.provider"
const val RUTA_PEDIDOS = "pedidos"

// content://com.example.pizzeriaapp.provider/pedidos (lista); agregando /5 se pide un pedido
const val URI_PEDIDOS = "content://$AUTORIDAD_PEDIDOS/$RUTA_PEDIDOS"

// ---------- Columnas ----------

// _id con guion bajo: es el nombre que Android espera para la clave de cada fila de un cursor
const val COLUMNA_ID = "_id"
const val COLUMNA_CLIENTE = "cliente"      // solo el nombre
const val COLUMNA_ESTADO = "estado"        // texto del estado, ejemplo "En camino"
const val COLUMNA_PRODUCTOS = "productos"  // resumirProductos(), ejemplo "2 Napolitana, 1 Agua mineral"
const val COLUMNA_TOTAL = "total"          // en pesos, redondeado (sin decimales)
const val COLUMNA_FECHA = "fecha"          // formato ISO, ejemplo "2026-10-15"
const val COLUMNA_NOTAS = "notas"          // null si el pedido no tiene notas

// Todas las columnas, en el orden en que se entregan cuando no se pide ninguna en particular
val COLUMNAS_PEDIDO: List<String> = listOf(
    COLUMNA_ID, COLUMNA_CLIENTE, COLUMNA_ESTADO, COLUMNA_PRODUCTOS, COLUMNA_TOTAL, COLUMNA_FECHA, COLUMNA_NOTAS
)

// Columnas a entregar según la projection de una consulta
// null o vacía: todas; si no, las pedidas en ese orden
// Una columna que no existe (por ejemplo "correo") lanza IllegalArgumentException con un mensaje claro
fun columnasPedidas(projection: Array<String>?): List<String> {
    if (projection.isNullOrEmpty()) return COLUMNAS_PEDIDO
    val desconocidas = projection.filter { it !in COLUMNAS_PEDIDO }
    require(desconocidas.isEmpty()) {
        "Columnas desconocidas: ${desconocidas.joinToString()}. Columnas disponibles: ${COLUMNAS_PEDIDO.joinToString()}"
    }
    return projection.toList()
}

// Fila con los valores del pedido para esas columnas, en el mismo orden
// Los tipos sirven tal cual para un MatrixCursor: _id y total son Long, notas puede ser null
fun filaDePedido(pedido: Pedido, columnas: List<String> = COLUMNAS_PEDIDO): List<Any?> {
    return columnas.map { columna ->
        when (columna) {
            COLUMNA_ID -> pedido.id
            COLUMNA_CLIENTE -> pedido.cliente.nombre
            COLUMNA_ESTADO -> pedido.estado.texto
            COLUMNA_PRODUCTOS -> pedido.resumirProductos()
            COLUMNA_TOTAL -> pedido.calcularTotal().roundToLong()
            COLUMNA_FECHA -> pedido.fecha.toString()
            COLUMNA_NOTAS -> pedido.notas
            else -> throw IllegalArgumentException("Columna desconocida: $columna")
        }
    }
}

// ---------- Rutas ----------

// Qué pide una URI del provider
sealed interface RutaPedidos {
    // .../pedidos: todos los pedidos
    data object Lista : RutaPedidos

    // .../pedidos/5: el pedido con ese id
    data class Uno(val id: Long) : RutaPedidos

    // Cualquier otra cosa
    data object Invalida : RutaPedidos
}

// Interpreta la ruta de la URI (lo que va después de la autoridad), con o sin "/" al inicio o al final:
// "pedidos" o "/pedidos" -> Lista; "pedidos/5" -> Uno(5); el resto -> Invalida
// El id debe ser solo dígitos, caber en un Long y ser mayor que 0 ("-1", "1.5", "abc" o "0" no sirven)
// Se espera la ruta SIN decodificar (encodedPath), igual que en Enlaces.kt: "%35" no se acepta como "5"
fun interpretarRuta(ruta: String?): RutaPedidos {
    val tramos = ruta.orEmpty().split("/").filter { it.isNotEmpty() }
    if (tramos.firstOrNull() != RUTA_PEDIDOS) return RutaPedidos.Invalida

    return when (tramos.size) {
        1 -> RutaPedidos.Lista
        2 -> {
            val texto = tramos[1]
            val id = if (texto.all { it in '0'..'9' }) texto.toLongOrNull() else null
            if (id != null && id > 0) RutaPedidos.Uno(id) else RutaPedidos.Invalida
        }
        else -> RutaPedidos.Invalida
    }
}

// ---------- CSV ----------

// Texto CSV: una línea de encabezado con las columnas y una línea por fila
// Cada valor se escribe tal cual, salvo:
// - null queda vacío
// - si tiene coma, comillas o salto de línea va entre comillas, y sus comillas se duplican
//   (Sin cebolla, "bien cocida" -> "Sin cebolla, ""bien cocida""")
// Las líneas se separan con \n (para compartirlo como texto); cada fila debe tener tantos valores como columnas
fun aCsv(columnas: List<String>, filas: List<List<Any?>>): String {
    filas.forEachIndexed { indice, fila ->
        require(fila.size == columnas.size) {
            "La fila $indice tiene ${fila.size} valores y hay ${columnas.size} columnas"
        }
    }
    return (listOf(columnas) + filas).joinToString("\n") { fila ->
        fila.joinToString(",") { valor -> campoCsv(valor) }
    }
}

// Un valor del CSV, entre comillas solo si hace falta
private fun campoCsv(valor: Any?): String {
    val texto = valor?.toString() ?: return ""
    val necesitaComillas = texto.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
    return if (necesitaComillas) "\"" + texto.replace("\"", "\"\"") + "\"" else texto
}
