package com.example.pizzeriaapp

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.widget.Toast
import com.example.pizzeriaapp.logica.asuntoParaCompartir
import com.example.pizzeriaapp.logica.textoParaCompartir
import com.example.pizzeriaapp.modelo.Pedido

// Intent implícito para enviar un pedido por correo o mensaje
// Lo llaman las Activities (PedidosActivity y DetalleEnlaceActivity); los Composables solo avisan
// El texto lo arman funciones puras de logica/Compartir.kt
fun Activity.compartirPedido(pedido: Pedido) {
    val enviar = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, asuntoParaCompartir(pedido))
        putExtra(Intent.EXTRA_TEXT, textoParaCompartir(pedido))
    }

    // createChooser muestra siempre el selector del sistema para elegir la app
    val selector = Intent.createChooser(enviar, "Compartir pedido")
    try {
        startActivity(selector)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, "No hay ninguna app para compartir el pedido", Toast.LENGTH_SHORT).show()
    }
}
