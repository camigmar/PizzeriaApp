package com.example.pizzeriaapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.modelo.TamanoPizza

// Guarda el formulario de pedido (nuevo o en edición) fuera del Composable:
// como es un ViewModel, lo escrito y las cantidades siguen ahí al girar la pantalla
// Solo pasa cada evento a FormularioPedido, que tiene las reglas
class NuevoPedidoViewModel : ViewModel() {

    var formulario by mutableStateOf(FormularioPedido())
        private set

    // Llena el formulario con el pedido a editar, solo la primera vez
    // (al girar la pantalla se conserva lo que el usuario ya cambió)
    fun iniciarEdicion(pedido: Pedido) {
        if (formulario.editando?.id == pedido.id) return
        formulario = FormularioPedido.desde(pedido)
    }

    fun cambiarCampo(campo: CampoCliente, valor: String) {
        formulario = formulario.conValor(campo, valor)
    }

    fun salirDeCampo(campo: CampoCliente) {
        formulario = formulario.tocar(campo)
    }

    fun cambiarNotas(notas: String) {
        formulario = formulario.conNotas(notas)
    }

    fun cambiarTamano(tamano: TamanoPizza) {
        formulario = formulario.conTamano(tamano)
    }

    fun alternarExtra(ingrediente: String) {
        formulario = formulario.alternarExtra(ingrediente)
    }

    fun cambiarEntrega(entrega: PreferenciaEntrega) {
        formulario = formulario.conEntrega(entrega)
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

    fun reintentar() {
        formulario = formulario.reintentar()
    }
}
