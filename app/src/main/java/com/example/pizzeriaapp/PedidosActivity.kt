package com.example.pizzeriaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.pizzeriaapp.ui.PantallaConVolver
import com.example.pizzeriaapp.ui.PantallaPedidos
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.activarBordeABorde
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Listado de pedidos del día con sus acciones (avanzar estado y cancelar con confirmación)
// Usa el mismo repositorio que MainActivity: los cambios se ven también en Inicio al volver
// Compartir abre el selector del sistema con un Intent implícito (CompartirPedido.kt)
class PedidosActivity : ComponentActivity() {

    private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarBordeABorde()
        setContent {
            PizzeriaAppTheme {
                PantallaConVolver(titulo = "Pedidos", alVolver = { finish() }) {
                    PantallaPedidos(
                        estado = viewModel.estado,
                        cargarPedidos = viewModel::cargarPedidos,
                        avanzarEstado = { id -> viewModel.avanzarEstado(id) },
                        cancelarPedido = { id -> viewModel.cancelarPedido(id) },
                        compartirPedido = { pedido -> compartirPedido(pedido) },
                        volver = { finish() }
                    )
                }
            }
        }
    }
}
