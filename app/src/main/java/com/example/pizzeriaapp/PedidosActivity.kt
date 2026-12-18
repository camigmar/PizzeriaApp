package com.example.pizzeriaapp

import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import com.example.pizzeriaapp.logica.URI_PEDIDOS
import com.example.pizzeriaapp.logica.aCsv
import com.example.pizzeriaapp.logica.enlaceDePedido
import com.example.pizzeriaapp.ui.MostrarAvisos
import com.example.pizzeriaapp.ui.PantallaConVolver
import com.example.pizzeriaapp.ui.PantallaPedidos
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.activarBordeABorde
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme
import java.time.LocalDate

// Listado de pedidos del día agrupado por estado, con sus acciones (avanzar, cancelar y eliminar
// con confirmación; editar abre NuevoPedidoActivity en modo edición)
// Usa el mismo repositorio que MainActivity: los cambios se ven también en Inicio al volver
// Compartir abre el selector del sistema con un Intent implícito (CompartirPedido.kt)
// Exportar lee los pedidos desde PedidosProvider y los comparte como CSV
class PedidosActivity : ComponentActivity() {

    private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarBordeABorde()
        setContent {
            PizzeriaAppTheme {
                // Snackbar con el resultado de eliminar o el motivo por el que algo no se puede hacer
                val estadoSnackbar = remember { SnackbarHostState() }
                MostrarAvisos(viewModel.estado.aviso, estadoSnackbar, viewModel::avisoMostrado)

                PantallaConVolver(titulo = "Pedidos", alVolver = { finish() }, estadoSnackbar = estadoSnackbar) {
                    PantallaPedidos(
                        editarPedido = { id -> startActivity(NuevoPedidoActivity.editar(this, id)) },
                        eliminarPedido = { id -> viewModel.eliminarPedido(id) },
                        avisar = viewModel::mostrarAviso,
                        buscar = viewModel::buscarPedidos,
                        alternarEstado = viewModel::alternarEstadoFiltro,
                        alternarEntrega = viewModel::alternarEntregaFiltro,
                        alternarRepartidor = viewModel::alternarRepartidorFiltro,
                        ordenar = viewModel::ordenarPedidos,
                        limpiarFiltros = viewModel::limpiarFiltrosPedidos,
                        verDetalle = { id -> abrirDetalle(id) },
                        estado = viewModel.estado,
                        cargarPedidos = viewModel::cargarPedidos,
                        avanzarEstado = { id -> viewModel.avanzarEstado(id) },
                        cancelarPedido = { id -> viewModel.cancelarPedido(id) },
                        compartirPedido = { pedido -> compartirPedido(pedido) },
                        exportarPedidos = { exportarPedidos() },
                        volver = { finish() }
                    )
                }
            }
        }
    }

    // Abre el detalle del pedido (con su historial) usando el mismo enlace que las notificaciones
    private fun abrirDetalle(id: Long) {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(enlaceDePedido(id)), this, DetalleEnlaceActivity::class.java))
    }

    // Consulta el provider como lo haría otra app (contentResolver.query), arma el CSV con la
    // función pura aCsv y lo comparte con ACTION_SEND
    // La propia app no necesita el permiso LEER_PEDIDOS para leer su provider
    // Se hace en el hilo principal porque el provider está en este mismo proceso y solo copia
    // los pedidos que ya están en memoria (no hay base de datos ni red)
    private fun exportarPedidos() {
        val csv = try {
            // use { } cierra el cursor siempre, también si algo falla al leerlo
            contentResolver.query(Uri.parse(URI_PEDIDOS), null, null, null, null)?.use { cursor ->
                aCsv(cursor.columnNames.toList(), filasDe(cursor))
            }
        } catch (e: RuntimeException) {
            // SecurityException, IllegalArgumentException u otro error del provider
            null
        }

        if (csv == null) {
            Toast.makeText(this, "No se pudieron leer los pedidos para exportar", Toast.LENGTH_SHORT).show()
            return
        }

        compartirTexto(
            asunto = "Pedidos del ${LocalDate.now()}",
            texto = csv,
            tituloSelector = "Exportar pedidos",
            sinApps = "No hay ninguna app para compartir los pedidos"
        )
    }

    // Todas las filas del cursor, cada valor con su tipo (número, texto o null)
    private fun filasDe(cursor: Cursor): List<List<Any?>> {
        val filas = mutableListOf<List<Any?>>()
        while (cursor.moveToNext()) {
            filas += (0 until cursor.columnCount).map { columna ->
                when (cursor.getType(columna)) {
                    Cursor.FIELD_TYPE_NULL -> null
                    Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(columna)
                    Cursor.FIELD_TYPE_FLOAT -> cursor.getDouble(columna)
                    else -> cursor.getString(columna)
                }
            }
        }
        return filas
    }
}
