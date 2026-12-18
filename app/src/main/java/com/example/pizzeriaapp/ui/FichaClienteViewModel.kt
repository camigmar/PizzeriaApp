package com.example.pizzeriaapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.pizzeriaapp.modelo.Cliente

// Guarda la ficha del cliente mientras se agrega o edita (sobrevive a girar la pantalla)
// Vive mientras la pantalla de la ficha esté en la pila de navegación
class FichaClienteViewModel : ViewModel() {

    var formulario by mutableStateOf(FormularioCliente())
        private set

    private var iniciado = false

    // Solo la primera vez: con el cliente a editar, o vacía para uno nuevo
    fun iniciar(cliente: Cliente?) {
        if (iniciado) return
        iniciado = true
        if (cliente != null) formulario = FormularioCliente.desde(cliente)
    }

    fun cambiarCampo(campo: CampoFicha, valor: String) {
        formulario = formulario.conValor(campo, valor)
    }

    fun salirDeCampo(campo: CampoFicha) {
        formulario = formulario.tocar(campo)
    }

    fun confirmar(): Cliente? {
        val (nuevo, cliente) = formulario.confirmar()
        formulario = nuevo
        return cliente
    }

    fun reintentar() {
        formulario = formulario.reintentar()
    }
}
