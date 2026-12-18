package com.example.pizzeriaapp.data

import com.example.pizzeriaapp.logica.DatosEjemplo
import com.example.pizzeriaapp.logica.ErrorGestion
import com.example.pizzeriaapp.logica.Resultado
import com.example.pizzeriaapp.logica.clienteConTelefono
import com.example.pizzeriaapp.logica.motivoNoEditarPedido
import com.example.pizzeriaapp.logica.motivoNoEliminarCliente
import com.example.pizzeriaapp.logica.motivoNoEliminarPedido
import com.example.pizzeriaapp.logica.validarDatosCliente
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.modelo.Repartidor
import com.example.pizzeriaapp.util.normalizarTelefono
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
// Clientes y pedidos viven en memoria en dos StateFlow, iniciados con los de DatosEjemplo
// Los pedidos apuntan a su cliente (mismo id); al editar un cliente sus pedidos se actualizan
// La primera carga simula una demora (como si los datos vinieran de internet);
// después todo sale de la caché en memoria, sin volver a esperar
// sincronizar() simula enviar los pedidos pendientes a un servidor (demoraSincronizacionMs) y
// registra la hora con reloj (en las pruebas se usa un reloj fijo)
class PizzeriaRepositorio(
    private val demoraMs: Long = 2000,
    private val demoraSincronizacionMs: Long = 1000,
    private val reloj: () -> LocalDateTime = LocalDateTime::now
) {

    private val clientesIniciales = DatosEjemplo.crearClientes()

    // Clientes registrados: solo el repositorio los cambia, los demás los observan
    private val _clientes = MutableStateFlow(clientesIniciales)
    val clientes: StateFlow<List<Cliente>> = _clientes.asStateFlow()

    // Lista de pedidos: solo el repositorio la cambia, los demás la observan
    private val _pedidos = MutableStateFlow(DatosEjemplo.crearPedidosDelDia(clientesIniciales))
    val pedidos: StateFlow<List<Pedido>> = _pedidos.asStateFlow()

    // Algunos cambios tocan las dos listas (editar un cliente cambia sus pedidos):
    // todos los cambios pasan por este candado para que nunca se pisen entre hilos
    private val candado = Any()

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

    // Clientes registrados, en el orden en que se agregaron
    suspend fun cargarClientes(): List<Cliente> {
        esperarCargaInicial()
        return _clientes.value
    }

    // Totales y nombre del último cliente, o "Sin clientes" si no hay
    suspend fun cargarResumen(): ResumenGeneral {
        esperarCargaInicial()
        return resumenDe(_pedidos.value, _clientes.value)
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

    // Cliente con ese id, o null si no existe
    fun buscarCliente(id: Long): Cliente? {
        return _clientes.value.find { it.id == id }
    }

    // ---------- Clientes ----------

    // Agrega un cliente al final; no se aceptan datos inválidos ni un teléfono repetido
    fun agregarCliente(cliente: Cliente): Resultado<Cliente> = synchronized(candado) {
        validarDatosCliente(cliente)?.let { return@synchronized Resultado.Error(ErrorGestion.DatosInvalidos(it)) }
        clienteConTelefono(_clientes.value, cliente.contacto)?.let {
            return@synchronized Resultado.Error(ErrorGestion.TelefonoDuplicado(it.nombre))
        }
        val nuevo = conTelefonoNormalizado(cliente)
        _clientes.value = _clientes.value + nuevo
        Resultado.Exito(nuevo)
    }

    // Reemplaza los datos del cliente con el mismo id; sus pedidos pasan a mostrar los datos nuevos
    fun editarCliente(cliente: Cliente): Resultado<Cliente> = synchronized(candado) {
        val actuales = _clientes.value
        val indice = actuales.indexOfFirst { it.id == cliente.id }
        if (indice == -1) return@synchronized Resultado.Error(ErrorGestion.ClienteNoExiste)
        validarDatosCliente(cliente)?.let { return@synchronized Resultado.Error(ErrorGestion.DatosInvalidos(it)) }
        clienteConTelefono(actuales, cliente.contacto, excepto = cliente.id)?.let {
            return@synchronized Resultado.Error(ErrorGestion.TelefonoDuplicado(it.nombre))
        }

        val nuevo = conTelefonoNormalizado(cliente)
        _clientes.value = actuales.toMutableList().apply { set(indice, nuevo) }
        _pedidos.value = _pedidos.value.map { if (it.cliente.id == nuevo.id) it.copiar(cliente = nuevo) else it }
        Resultado.Exito(nuevo)
    }

    // Elimina el cliente si no tiene pedidos pendientes
    // Sus pedidos entregados o cancelados se mantienen (guardan los datos que tenía el cliente)
    fun eliminarCliente(id: Long): Resultado<Unit> = synchronized(candado) {
        if (_clientes.value.none { it.id == id }) return@synchronized Resultado.Error(ErrorGestion.ClienteNoExiste)
        motivoNoEliminarCliente(id, _pedidos.value)?.let { return@synchronized Resultado.Error(it) }
        _clientes.value = _clientes.value.filterNot { it.id == id }
        Resultado.Exito(Unit)
    }

    // ---------- Pedidos ----------

    // Agrega un pedido al final de la lista; no se aceptan dos pedidos con el mismo id
    // El cliente queda registrado: si ya hay uno con ese teléfono, el pedido usa ese cliente
    // (con sus datos guardados); si no, el cliente del pedido se agrega a la lista
    fun agregarPedido(pedido: Pedido) {
        synchronized(candado) {
            require(_pedidos.value.none { it.id == pedido.id }) { "Ya existe un pedido con el id ${pedido.id}" }
            val registrado = _clientes.value.find { it.id == pedido.cliente.id }
                ?: clienteConTelefono(_clientes.value, pedido.cliente.contacto)
            val final = if (registrado == null || registrado === pedido.cliente) pedido else pedido.copiar(cliente = registrado)
            if (registrado == null) _clientes.value = _clientes.value + pedido.cliente
            _pedidos.value = _pedidos.value + final
        }
    }

    // Reemplaza el pedido con el mismo id, solo si sigue "En preparación"
    // El cliente, la fecha y el estado no cambian: se editan productos, tamaño, extras y entrega
    fun editarPedido(editado: Pedido): Resultado<Pedido> = synchronized(candado) {
        val actuales = _pedidos.value
        val indice = actuales.indexOfFirst { it.id == editado.id }
        if (indice == -1) return@synchronized Resultado.Error(ErrorGestion.PedidoNoExiste)
        val original = actuales[indice]
        motivoNoEditarPedido(original)?.let { return@synchronized Resultado.Error(it) }
        if (editado.productos.isEmpty()) {
            return@synchronized Resultado.Error(ErrorGestion.DatosInvalidos("El pedido debe tener al menos un producto"))
        }

        val nuevo = Pedido(
            original.cliente, editado.productos, editado.notas, original.fecha, original.id,
            editado.tamano, editado.extras, editado.entrega
        )
        _pedidos.value = actuales.toMutableList().apply { set(indice, nuevo) }
        Resultado.Exito(nuevo)
    }

    // Elimina el pedido salvo que vaya "En camino"
    fun eliminarPedido(id: Long): Resultado<Unit> = synchronized(candado) {
        val pedido = buscarPedido(id) ?: return@synchronized Resultado.Error(ErrorGestion.PedidoNoExiste)
        motivoNoEliminarPedido(pedido)?.let { return@synchronized Resultado.Error(it) }
        _pedidos.value = _pedidos.value.filterNot { it.id == id }
        Resultado.Exito(Unit)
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
    private fun cambiarPedido(id: Long, cambio: (Pedido) -> Boolean): Boolean = synchronized(candado) {
        val actuales = _pedidos.value
        val indice = actuales.indexOfFirst { it.id == id }
        if (indice == -1) return@synchronized false
        val copia = actuales[indice].copiar()
        if (!cambio(copia)) return@synchronized false
        _pedidos.value = actuales.toMutableList().apply { set(indice, copia) }
        true
    }

    // Mismo cliente, sin espacios sobrantes y con el teléfono en su forma única (912345678)
    private fun conTelefonoNormalizado(cliente: Cliente) = Cliente(
        cliente.nombre.trim(),
        normalizarTelefono(cliente.contacto),
        cliente.correo.trim(),
        cliente.direccion.trim(),
        cliente.preferencias.trim(),
        cliente.id
    )

    companion object {
        // Totales del día y el último cliente registrado
        fun resumenDe(pedidos: List<Pedido>, clientes: List<Cliente>): ResumenGeneral {
            return ResumenGeneral(
                totalClientes = clientes.size,
                totalPedidos = pedidos.size,
                ultimoCliente = clientes.lastOrNull()?.nombre ?: "Sin clientes"
            )
        }
    }
}
