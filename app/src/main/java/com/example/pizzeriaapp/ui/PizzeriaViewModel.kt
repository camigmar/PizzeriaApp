package com.example.pizzeriaapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.data.ResumenGeneral
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.Pedido
import kotlinx.coroutines.launch

// Todo lo que la pantalla necesita mostrar
data class EstadoPizzeria(
    val cargando: Boolean = false,
    val mensaje: String = "",
    val resumen: ResumenGeneral? = null,
    val pedidos: List<Pedido> = emptyList(),
    val clientes: List<Cliente> = emptyList()
)

// Pide los datos al repositorio y guarda el estado; Compose se redibuja cuando cambia
class PizzeriaViewModel(
    private val repositorio: PizzeriaRepositorio = PizzeriaRepositorio()
) : ViewModel() {

    // Solo el ViewModel puede cambiar el estado
    var estado by mutableStateOf(EstadoPizzeria())
        private set

    fun cargarResumen() {
        cargar(
            mensaje = "Generando resumen...",
            obtener = { repositorio.cargarResumen() },
            guardar = { estado, resumen -> estado.copy(resumen = resumen) }
        )
    }

    fun cargarPedidos() {
        cargar(
            mensaje = "Cargando pedidos...",
            obtener = { repositorio.cargarPedidos() },
            guardar = { estado, pedidos -> estado.copy(pedidos = pedidos) }
        )
    }

    fun cargarClientes() {
        cargar(
            mensaje = "Cargando clientes...",
            obtener = { repositorio.cargarClientes() },
            guardar = { estado, clientes -> estado.copy(clientes = clientes) }
        )
    }

    // Cantidad de cargas en curso: cargando es true mientras haya al menos una
    // (todo corre en el hilo principal, así que no hay problemas al sumar y restar)
    private var cargasActivas = 0

    // Muestra la carga con su mensaje y pide los datos al repositorio
    // Al terminar (aunque falle) la descuenta y, en UNA sola actualización del estado,
    // guarda los datos y, si ya no queda ninguna carga, apaga cargando y borra el mensaje:
    // así nunca hay un momento con los datos ya en pantalla y el indicador todavía activo
    private fun <T> cargar(
        mensaje: String,
        obtener: suspend () -> T,
        guardar: (EstadoPizzeria, T) -> EstadoPizzeria
    ) {
        viewModelScope.launch {
            cargasActivas++
            estado = estado.copy(cargando = true, mensaje = mensaje)

            // Si obtener() falla, no hay datos que guardar y el estado queda igual
            var conDatos: (EstadoPizzeria) -> EstadoPizzeria = { it }
            try {
                val datos = obtener()
                conDatos = { guardar(it, datos) }
            } finally {
                cargasActivas--
                val siguiente = conDatos(estado)
                estado = if (cargasActivas == 0) {
                    siguiente.copy(cargando = false, mensaje = "")
                } else {
                    siguiente
                }
            }
        }
    }
}
