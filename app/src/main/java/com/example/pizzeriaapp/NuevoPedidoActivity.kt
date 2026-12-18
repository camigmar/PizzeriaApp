package com.example.pizzeriaapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.example.pizzeriaapp.logica.ErrorGestion
import com.example.pizzeriaapp.logica.motivoNoEditarPedido
import com.example.pizzeriaapp.ui.BotonContorno
import com.example.pizzeriaapp.ui.Espacios
import com.example.pizzeriaapp.ui.MostrarAvisos
import com.example.pizzeriaapp.ui.NuevoPedidoViewModel
import com.example.pizzeriaapp.ui.PantallaConVolver
import com.example.pizzeriaapp.ui.PantallaNuevoPedido
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.activarBordeABorde
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Formulario para crear un pedido nuevo o editar uno "En preparación" (con EXTRA_ID_PEDIDO)
// El formulario vive en NuevoPedidoViewModel (sobrevive a girar la pantalla);
// los productos, agregarPedido y editarPedido vienen de PizzeriaViewModel, con el repositorio compartido
class NuevoPedidoActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ID_PEDIDO = "id_pedido"

        // Intent para abrir el formulario en modo edición
        fun editar(contexto: Context, id: Long): Intent =
            Intent(contexto, NuevoPedidoActivity::class.java).putExtra(EXTRA_ID_PEDIDO, id)
    }

    private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }
    private val formularioViewModel: NuevoPedidoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarBordeABorde()

        // null: pedido nuevo
        val idEditar = intent.getLongExtra(EXTRA_ID_PEDIDO, -1L).takeIf { it != -1L }

        setContent {
            PizzeriaAppTheme {
                val estadoSnackbar = remember { SnackbarHostState() }
                MostrarAvisos(viewModel.estado.aviso, estadoSnackbar, viewModel::avisoMostrado)

                PantallaConVolver(
                    titulo = if (idEditar == null) "Nuevo pedido" else "Editar pedido",
                    alVolver = { finish() },
                    estadoSnackbar = estadoSnackbar
                ) {
                    if (idEditar == null) {
                        Formulario()
                    } else {
                        Edicion(idEditar)
                    }
                }
            }
        }
    }

    // Edición: solo si el pedido existe y sigue "En preparación"; si no, se explica en pantalla
    @Composable
    private fun Edicion(id: Long) {
        val pedido = viewModel.buscarPedido(id)
        val enFormulario = formularioViewModel.formulario.editando
        val motivo = when {
            pedido == null -> ErrorGestion.PedidoNoExiste
            enFormulario == null -> motivoNoEditarPedido(pedido)
            else -> null   // ya se está editando: el repositorio revisa el estado al guardar
        }
        if (motivo != null) {
            NoEditable(motivo.mensaje)
            return
        }
        if (pedido != null) remember { formularioViewModel.iniciarEdicion(pedido) }
        Formulario()
    }

    @Composable
    private fun Formulario() {
        PantallaNuevoPedido(
            formulario = formularioViewModel.formulario,
            estado = viewModel.estado,
            cargarProductos = viewModel::cargarProductos,
            cambiarCampo = formularioViewModel::cambiarCampo,
            salirDeCampo = formularioViewModel::salirDeCampo,
            cambiarNotas = formularioViewModel::cambiarNotas,
            sumar = formularioViewModel::sumar,
            restar = formularioViewModel::restar,
            confirmar = { confirmarPedido() },
            cambiarTamano = formularioViewModel::cambiarTamano,
            alternarExtra = formularioViewModel::alternarExtra,
            cambiarEntrega = formularioViewModel::cambiarEntrega
        )
    }

    // Mensaje claro en vez del formulario (por ejemplo, el pedido ya va en camino)
    @Composable
    private fun NoEditable(mensaje: String) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(Espacios.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "No se puede editar",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center
            )
            Text(
                text = mensaje,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            BotonContorno(texto = "Volver", alPresionar = { finish() })
        }
    }

    // Pedido nuevo: lo agrega al repositorio compartido, avisa con un mensaje y cierra la pantalla
    // Edición: si el repositorio lo rechaza (por ejemplo, otro lo avanzó), el Snackbar dice por qué
    // (el Toast sigue visible después de cerrar, por eso se usa al terminar en vez de un Snackbar)
    private fun confirmarPedido() {
        val pedido = formularioViewModel.confirmar() ?: return
        if (formularioViewModel.formulario.esEdicion) {
            if (viewModel.editarPedido(pedido)) {
                Toast.makeText(this, "Pedido N° ${pedido.id} actualizado", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                formularioViewModel.reintentar()
            }
            return
        }
        viewModel.agregarPedido(pedido)
        Toast.makeText(this, "Pedido de ${pedido.cliente.nombre} agregado", Toast.LENGTH_SHORT).show()
        finish()
    }
}
