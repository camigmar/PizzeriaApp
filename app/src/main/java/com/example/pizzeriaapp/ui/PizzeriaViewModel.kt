package com.example.pizzeriaapp.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pizzeriaapp.PizzeriaApp
import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.data.ResumenGeneral
import com.example.pizzeriaapp.logica.AsignacionRepartos
import com.example.pizzeriaapp.logica.Resultado
import com.example.pizzeriaapp.logica.asignarPedidosEnCamino
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.modelo.Repartidor
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDateTime

// Resultado de buscar el pedido que pide un enlace (pantalla de detalle)
sealed interface DetallePedido {
    data object Buscando : DetallePedido
    data class Encontrado(val pedido: Pedido) : DetallePedido
    data object NoEncontrado : DetallePedido
}

// Mensaje de un solo uso para el Snackbar; el id distingue dos mensajes con el mismo texto
data class Aviso(val texto: String, val id: Long)

// Todo lo que la pantalla necesita mostrar
data class EstadoPizzeria(
    val cargando: Boolean = false,
    val mensaje: String = "",
    val resumen: ResumenGeneral? = null,
    val pedidos: List<Pedido> = emptyList(),
    val clientes: List<Cliente> = emptyList(),
    val productos: List<Producto> = emptyList(),
    val repartidores: List<Repartidor> = emptyList(),
    val detalle: DetallePedido = DetallePedido.Buscando,
    // Hora de la última sincronización por Wi-Fi (null: todavía no hubo)
    val ultimaSincronizacion: LocalDateTime? = null,
    // Mensaje para el Snackbar (resultado de agregar, editar o eliminar); null si no hay
    val aviso: Aviso? = null,
    // true cuando ya terminó la primera carga (para distinguir "cargando" de "lista vacía")
    val datosListos: Boolean = false
) {
    // Pedidos "En camino" de cada repartidor, según la regla de logica/Repartos.kt
    // Se calcula la primera vez que se pide y queda guardado en este estado
    // (con copy() se crea un estado nuevo, que lo vuelve a calcular con los datos nuevos)
    val asignacion: AsignacionRepartos by lazy { asignarPedidosEnCamino(pedidos, repartidores) }
}

// Pide los datos al repositorio compartido (el de PizzeriaApp) y guarda el estado;
// Compose se redibuja cuando cambia
class PizzeriaViewModel(
    private val repositorio: PizzeriaRepositorio
) : ViewModel() {

    companion object {
        // Factory común para todas las Activities: cada una crea su ViewModel con
        //     private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }
        // y todas reciben el MISMO repositorio, el que guarda PizzeriaApp
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val aplicacion = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as PizzeriaApp
                PizzeriaViewModel(aplicacion.repositorio)
            }
        }
    }

    // Solo el ViewModel puede cambiar el estado
    var estado by mutableStateOf(EstadoPizzeria())
        private set

    init {
        // Cada vez que cambian los pedidos o los clientes del repositorio (desde aquí o desde
        // otra parte de la app) se actualizan pedidos, clientes y resumen
        // Antes de la primera carga no se toca nada: así se sigue viendo el indicador
        viewModelScope.launch {
            val cambios = combine(repositorio.pedidos, repositorio.clientes) { pedidos, clientes -> pedidos to clientes }
            cambios.collect { (pedidos, clientes) ->
                if (repositorio.datosEnCache) {
                    estado = estado.copy(
                        pedidos = pedidos,
                        clientes = clientes,
                        resumen = PizzeriaRepositorio.resumenDe(pedidos, clientes),
                        // Si se está mostrando un pedido, se muestra su versión nueva
                        detalle = when (val detalle = estado.detalle) {
                            is DetallePedido.Encontrado -> pedidos.find { it.id == detalle.pedido.id }
                                ?.let { DetallePedido.Encontrado(it) } ?: DetallePedido.NoEncontrado
                            else -> detalle
                        }
                    )
                }
            }
        }

        // La hora de la última sincronización (la registra RedReceiver a través del repositorio)
        viewModelScope.launch {
            repositorio.ultimaSincronizacion.collect { hora ->
                estado = estado.copy(ultimaSincronizacion = hora)
            }
        }
    }

    // ---------- Cargas ----------
    // Solo la primera espera la demora del repositorio; luego los datos salen de la caché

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

    // El seguimiento necesita los repartidores y también los pedidos (para ver cuáles van en camino)
    fun cargarSeguimiento() {
        cargar(
            mensaje = "Cargando repartidores...",
            obtener = { repositorio.cargarRepartidores() to repositorio.cargarPedidos() },
            guardar = { estado, (repartidores, pedidos) ->
                estado.copy(repartidores = repartidores, pedidos = pedidos)
            }
        )
    }

    fun cargarProductos() {
        cargar(
            mensaje = "Cargando productos...",
            obtener = { repositorio.cargarProductos() },
            guardar = { estado, productos -> estado.copy(productos = productos) }
        )
    }

    // ---------- Cambios en los pedidos ----------
    // El repositorio actualiza su StateFlow y el collect de init refresca el estado

    fun agregarPedido(pedido: Pedido) = repositorio.agregarPedido(pedido)

    fun avanzarEstado(id: Long): Boolean = repositorio.avanzarEstado(id)

    fun cancelarPedido(id: Long): Boolean = repositorio.cancelarPedido(id)

    fun buscarPedido(id: Long): Pedido? = repositorio.buscarPedido(id)

    fun buscarCliente(id: Long): Cliente? = repositorio.buscarCliente(id)

    // ---------- Agregar, editar y eliminar ----------
    // Cada operación deja un aviso para el Snackbar (éxito o el motivo del error)
    // y devuelve true si se hizo, para que la pantalla sepa si cerrar el formulario

    fun agregarCliente(cliente: Cliente): Boolean =
        avisar(repositorio.agregarCliente(cliente)) { "Cliente ${it.nombre} agregado" }

    fun editarCliente(cliente: Cliente): Boolean =
        avisar(repositorio.editarCliente(cliente)) { "Cambios de ${it.nombre} guardados" }

    fun eliminarCliente(id: Long): Boolean {
        val nombre = repositorio.buscarCliente(id)?.nombre
        return avisar(repositorio.eliminarCliente(id)) { "Cliente $nombre eliminado" }
    }

    fun editarPedido(pedido: Pedido): Boolean =
        avisar(repositorio.editarPedido(pedido)) { "Pedido N° ${it.id} actualizado" }

    fun eliminarPedido(id: Long): Boolean =
        avisar(repositorio.eliminarPedido(id)) { "Pedido N° $id eliminado" }

    // Muestra un mensaje sin hacer ninguna operación (por ejemplo, por qué no se puede editar)
    fun mostrarAviso(texto: String) {
        siguienteAviso++
        estado = estado.copy(aviso = Aviso(texto, siguienteAviso))
    }

    // La pantalla avisa que ya mostró el Snackbar, para no repetirlo al girar
    fun avisoMostrado(id: Long) {
        if (estado.aviso?.id == id) estado = estado.copy(aviso = null)
    }

    private var siguienteAviso = 0L

    private fun <T> avisar(resultado: Resultado<T>, textoExito: (T) -> String): Boolean {
        return when (resultado) {
            is Resultado.Exito -> {
                mostrarAviso(textoExito(resultado.valor))
                true
            }
            is Resultado.Error -> {
                mostrarAviso(resultado.error.mensaje)
                false
            }
        }
    }

    // ---------- Detalle de un pedido abierto desde un enlace ----------

    // id es lo que se leyó del enlace (null si no era válido)
    // Se espera la carga inicial como en las demás pantallas y luego se busca con buscarPedido
    fun cargarDetalle(id: Long?) {
        if (id == null) {
            estado = estado.copy(detalle = DetallePedido.NoEncontrado)
            return
        }
        cargar(
            mensaje = "Buscando el pedido...",
            obtener = {
                repositorio.cargarPedidos()
                repositorio.buscarPedido(id)
            },
            guardar = { estado, pedido ->
                estado.copy(
                    detalle = if (pedido != null) DetallePedido.Encontrado(pedido) else DetallePedido.NoEncontrado
                )
            }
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
                conDatos = { guardar(it, datos).copy(datosListos = true) }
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
