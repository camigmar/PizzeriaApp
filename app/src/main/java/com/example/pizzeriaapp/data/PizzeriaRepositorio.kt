package com.example.pizzeriaapp.data

import com.example.pizzeriaapp.logica.DatosEjemplo
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.modelo.Repartidor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime

// Datos generales para el resumen de la pantalla principal
data class ResumenGeneral(
    val totalClientes: Int,
    val totalPedidos: Int,
    val ultimoCliente: String
)

// Capa de datos compartida por toda la app (la crea PizzeriaApp, una sola vez)
// Los pedidos viven en memoria en un StateFlow, iniciado con los pedidos de ejemplo
// La primera carga simula una demora (como si los datos vinieran de internet);
// después todo sale de la caché en memoria, sin volver a esperar
// sincronizar() simula enviar los pedidos pendientes a un servidor (demoraSincronizacionMs) y
// registra la hora con reloj (en las pruebas se usa un reloj fijo)
class PizzeriaRepositorio(
    private val demoraMs: Long = 2000,
    private val demoraSincronizacionMs: Long = 1000,
    private val reloj: () -> LocalDateTime = LocalDateTime::now
) {

    // Lista de pedidos: solo el repositorio la cambia, los demás la observan
    private val _pedidos = MutableStateFlow(DatosEjemplo.crearPedidosDelDia())
    val pedidos: StateFlow<List<Pedido>> = _pedidos.asStateFlow()

    // Productos de la carta (pizzas y luego bebidas)
    private val productos: List<Producto> = DatosEjemplo.carta + DatosEjemplo.menuBebidas

    // Caché: true cuando la carga inicial ya terminó
    // El Mutex hace que, si dos pantallas piden datos a la vez, se espere UNA sola demora
    private val cargaInicial = Mutex()

    @Volatile
    var datosEnCache = false
        private set

    // Hora de la última sincronización (null: todavía no hubo ninguna)
    private val _ultimaSincronizacion = MutableStateFlow<LocalDateTime?>(null)
    val ultimaSincronizacion: StateFlow<LocalDateTime?> = _ultimaSincronizacion.asStateFlow()

    // ---------- Lectura ----------

    // Pedidos del día
    suspend fun cargarPedidos(): List<Pedido> {
        esperarCargaInicial()
        return _pedidos.value
    }

    // Clientes de los pedidos del día, sin repetidos (usa equals de Cliente)
    suspend fun cargarClientes(): List<Cliente> {
        esperarCargaInicial()
        return clientesDe(_pedidos.value)
    }

    // Totales y nombre del último cliente, o "Sin clientes" si no hay
    suspend fun cargarResumen(): ResumenGeneral {
        esperarCargaInicial()
        return resumenDe(_pedidos.value)
    }

    // Productos de la carta: primero las pizzas y después las bebidas
    suspend fun cargarProductos(): List<Producto> {
        esperarCargaInicial()
        return productos
    }

    // Repartidores del local, en el orden de DatosEjemplo
    suspend fun cargarRepartidores(): List<Repartidor> {
        esperarCargaInicial()
        return DatosEjemplo.repartidores
    }

    // Pedido con ese id, o null si no existe
    fun buscarPedido(id: Long): Pedido? {
        return _pedidos.value.find { it.id == id }
    }

    // ---------- Cambios ----------

    // Agrega un pedido al final de la lista; no se aceptan dos pedidos con el mismo id
    fun agregarPedido(pedido: Pedido) {
        _pedidos.update { actuales ->
            require(actuales.none { it.id == pedido.id }) { "Ya existe un pedido con el id ${pedido.id}" }
            actuales + pedido
        }
    }

    // Pasa el pedido a su siguiente estado
    // Devuelve false si no existe o si ya está en un estado final (Entregado o Cancelado)
    fun avanzarEstado(id: Long): Boolean {
        return cambiarPedido(id) { pedido ->
            val siguiente = pedido.estado.siguiente ?: return@cambiarPedido false
            pedido.cambiarEstado(siguiente)
            true
        }
    }

    // Cancela el pedido si todavía no fue entregado
    // Devuelve false si no existe, si ya se entregó o si ya estaba cancelado
    fun cancelarPedido(id: Long): Boolean {
        return cambiarPedido(id) { pedido ->
            if (pedido.estado.admiteCancelar) {
                pedido.cancelar()
                true
            } else {
                false
            }
        }
    }

    // ---------- Sincronización ----------

    // Sincronización simulada: "envía" los pedidos pendientes (ni entregados ni cancelados),
    // registra la hora en ultimaSincronizacion y devuelve cuántos pedidos sincronizó
    // Es suspend por la demora simulada: quien la llame lo hace desde una corrutina, sin bloquear
    suspend fun sincronizar(): Int {
        val pendientes = _pedidos.value.count { it.estado.esPendiente }
        delay(demoraSincronizacionMs)
        _ultimaSincronizacion.value = reloj()
        return pendientes
    }

    // ---------- Auxiliares ----------

    // Solo la primera llamada espera la demora; las demás pasan directo
    // Si la espera se interrumpe, datosEnCache sigue en false y la próxima vuelve a intentarlo
    private suspend fun esperarCargaInicial() {
        if (datosEnCache) return
        cargaInicial.withLock {
            if (!datosEnCache) {
                delay(demoraMs)
                datosEnCache = true
            }
        }
    }

    // Aplica el cambio sobre una COPIA del pedido y la deja en la lista en lugar del original
    // Si cambio devuelve false la lista queda igual
    private fun cambiarPedido(id: Long, cambio: (Pedido) -> Boolean): Boolean {
        var cambiado = false
        _pedidos.update { actuales ->
            cambiado = false
            val indice = actuales.indexOfFirst { it.id == id }
            if (indice == -1) return@update actuales
            val copia = actuales[indice].copiar()
            if (!cambio(copia)) return@update actuales
            cambiado = true
            actuales.toMutableList().apply { set(indice, copia) }
        }
        return cambiado
    }

    companion object {
        // Clientes en el orden de sus pedidos, sin repetidos
        fun clientesDe(pedidos: List<Pedido>): List<Cliente> {
            return pedidos.map { it.cliente }.distinct()
        }

        // Totales y último cliente calculados a partir de una lista de pedidos
        fun resumenDe(pedidos: List<Pedido>): ResumenGeneral {
            val clientes = clientesDe(pedidos)
            return ResumenGeneral(
                totalClientes = clientes.size,
                totalPedidos = pedidos.size,
                ultimoCliente = clientes.lastOrNull()?.nombre ?: "Sin clientes"
            )
        }
    }
}
