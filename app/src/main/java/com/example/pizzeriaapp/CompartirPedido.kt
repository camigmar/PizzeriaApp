package com.example.pizzeriaapp

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import com.example.pizzeriaapp.logica.asuntoParaCompartir
import com.example.pizzeriaapp.logica.textoParaCompartir
import com.example.pizzeriaapp.modelo.Pedido

// Intents implícitos para enviar texto por correo o mensaje
// Los llaman las Activities (PedidosActivity y DetalleEnlaceActivity); los Composables solo avisan
// Los textos los arman funciones puras de logica/ (Compartir.kt y Exportacion.kt)

// Un pedido: asunto y texto de logica/Compartir.kt
fun Activity.compartirPedido(pedido: Pedido) {
    compartirTexto(
        asunto = asuntoParaCompartir(pedido),
        texto = textoParaCompartir(pedido),
        tituloSelector = "Compartir pedido",
        sinApps = "No hay ninguna app para compartir el pedido"
    )
}

// Cualquier texto con ACTION_SEND text/plain (EXTRA_SUBJECT y EXTRA_TEXT)
// createChooser muestra siempre el selector del sistema para elegir la app
// Si no hay ninguna app que lo reciba, se avisa con un Toast en vez de cerrarse con error
fun Activity.compartirTexto(asunto: String, texto: String, tituloSelector: String, sinApps: String) {
    val enviar = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, asunto)
        putExtra(Intent.EXTRA_TEXT, texto)
    }

    val selector = Intent.createChooser(enviar, tituloSelector)
    try {
        startActivity(selector)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, sinApps, Toast.LENGTH_SHORT).show()
    }
}
