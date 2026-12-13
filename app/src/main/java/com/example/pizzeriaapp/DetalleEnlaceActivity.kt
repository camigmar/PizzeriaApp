package com.example.pizzeriaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.pizzeriaapp.logica.idDePedidoDesdeEnlace
import com.example.pizzeriaapp.ui.PantallaConVolver
import com.example.pizzeriaapp.ui.PantallaDetallePedido
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.activarBordeABorde
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Detalle de un pedido abierto desde un enlace pizzeriaapp://pedido/<id>
// Es la ÚNICA Activity exportada (ver el intent-filter en AndroidManifest.xml): cualquier app
// puede abrirla, así que el enlace se trata como dato no confiable. idDePedidoDesdeEnlace valida
// el formato y luego el ViewModel revisa con buscarPedido que el pedido exista; si algo falla
// se muestra "Pedido no encontrado" en vez de cerrarse con error
//
// Para probarlo con el emulador o un teléfono conectado:
//     adb shell am start -a android.intent.action.VIEW -d "pizzeriaapp://pedido/1"
// Y un enlace inválido:
//     adb shell am start -a android.intent.action.VIEW -d "pizzeriaapp://pedido/abc"
class DetalleEnlaceActivity : ComponentActivity() {

    private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarBordeABorde()

        // dataString es el enlace tal como llegó (puede ser null si la abren sin enlace)
        val id = idDePedidoDesdeEnlace(intent?.dataString)

        setContent {
            PizzeriaAppTheme {
                PantallaConVolver(titulo = "Detalle del pedido", alVolver = { finish() }) {
                    PantallaDetallePedido(
                        estado = viewModel.estado,
                        cargarDetalle = { viewModel.cargarDetalle(id) },
                        compartirPedido = { pedido -> compartirPedido(pedido) },
                        volver = { finish() }
                    )
                }
            }
        }
    }
}
