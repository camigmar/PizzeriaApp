package com.example.pizzeriaapp.logica

import java.net.URI
import java.net.URISyntaxException

// Enlaces que abren el detalle de un pedido: pizzeriaapp://pedido/3 (3 es el id del pedido)
// Lo recibe DetalleEnlaceActivity, que está exportada: cualquier app o página puede enviarle
// un enlace, así que se trata como dato no confiable y se valida todo antes de usarlo

const val ESQUEMA_ENLACE = "pizzeriaapp"
const val HOST_PEDIDO = "pedido"

// Enlace para abrir un pedido en la app
fun enlaceDePedido(id: Long): String = "$ESQUEMA_ENLACE://$HOST_PEDIDO/$id"

// Id del pedido que pide el enlace, o null si el enlace no es válido:
// - debe tener el esquema pizzeriaapp y el host pedido
// - después debe venir UN solo tramo con solo dígitos (sin signos, letras ni decimales)
// - el número debe ser mayor que 0 y caber en un Long
// Recibe el texto del enlace (y no android.net.Uri) para poder probarla sin Android
fun idDePedidoDesdeEnlace(enlace: String?): Long? {
    if (enlace.isNullOrBlank()) return null

    val uri = try {
        URI(enlace.trim())
    } catch (e: URISyntaxException) {
        return null
    }

    if (!uri.scheme.equals(ESQUEMA_ENLACE, ignoreCase = true)) return null
    if (!uri.host.equals(HOST_PEDIDO, ignoreCase = true)) return null

    // "/3" o "/3/" -> ["3"]; cualquier tramo de más hace que el enlace no sea válido
    // rawPath (y no path) para no decodificar: "%33" no se acepta como "3"
    val tramos = uri.rawPath.orEmpty().split("/").filter { it.isNotEmpty() }
    val texto = tramos.singleOrNull() ?: return null

    if (!texto.all { it in '0'..'9' }) return null
    val id = texto.toLongOrNull() ?: return null   // null si es demasiado grande
    return id.takeIf { it > 0 }
}
