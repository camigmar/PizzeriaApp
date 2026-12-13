package com.example.pizzeriaapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Producto

// Guarda el formulario de nuevo pedido fuera del Composable:
// como es un ViewModel, lo escrito y las cantidades siguen ahí al girar la pantalla
// Solo pasa cada evento a FormularioPedido, que tiene las reglas
class NuevoPedidoViewModel : ViewModel() {

    var formulario by mutableStateOf(FormularioPedido())
        private set

    fun cambiarCampo(campo: CampoCliente, valor: String) {
        formulario = formulario.conValor(campo, valor)
    }

    fun salirDeCampo(campo: CampoCliente) {
        formulario = formulario.tocar(campo)
    }

    fun cambiarNotas(notas: String) {
        formulario = formulario.conNotas(notas)
    }

    fun sumar(producto: Producto) {
        formulario = formulario.sumar(producto)
    }

    fun restar(producto: Producto) {
        formulario = formulario.restar(producto)
    }

    // Devuelve el pedido listo para agregar, o null si falta algo (y entonces se muestran los errores)
    fun confirmar(): Pedido? {
        val (nuevo, pedido) = formulario.confirmar()
        formulario = nuevo
        return pedido
    }
}
