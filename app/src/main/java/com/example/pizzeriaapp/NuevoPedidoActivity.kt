package com.example.pizzeriaapp

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.pizzeriaapp.ui.NuevoPedidoViewModel
import com.example.pizzeriaapp.ui.PantallaConVolver
import com.example.pizzeriaapp.ui.PantallaNuevoPedido
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.activarBordeABorde
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Formulario para crear un pedido nuevo
// El formulario vive en NuevoPedidoViewModel (sobrevive a girar la pantalla);
// los productos y agregarPedido vienen de PizzeriaViewModel, con el repositorio compartido
class NuevoPedidoActivity : ComponentActivity() {

    private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }
    private val formularioViewModel: NuevoPedidoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarBordeABorde()
        setContent {
            PizzeriaAppTheme {
                PantallaConVolver(titulo = "Nuevo pedido", alVolver = { finish() }) {
                    PantallaNuevoPedido(
                        formulario = formularioViewModel.formulario,
                        estado = viewModel.estado,
                        cargarProductos = viewModel::cargarProductos,
                        cambiarCampo = formularioViewModel::cambiarCampo,
                        salirDeCampo = formularioViewModel::salirDeCampo,
                        cambiarNotas = formularioViewModel::cambiarNotas,
                        sumar = formularioViewModel::sumar,
                        restar = formularioViewModel::restar,
                        confirmar = { confirmarPedido() }
                    )
                }
            }
        }
    }

    // Agrega el pedido al repositorio compartido, avisa con un mensaje y cierra la pantalla
    // (el Toast sigue visible después de cerrar, por eso se usa en vez de un Snackbar)
    private fun confirmarPedido() {
        val pedido = formularioViewModel.confirmar() ?: return
        viewModel.agregarPedido(pedido)
        Toast.makeText(this, "Pedido de ${pedido.cliente.nombre} agregado", Toast.LENGTH_SHORT).show()
        finish()
    }
}
