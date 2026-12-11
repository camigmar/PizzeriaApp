package com.example.pizzeriaapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.example.pizzeriaapp.ui.PantallaConVolver
import com.example.pizzeriaapp.ui.PantallaRepartidores
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.activarBordeABorde
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Seguimiento de repartidores: cada uno con los pedidos que lleva "En camino"
// Usa el mismo repositorio que las demás Activities
class RepartidoresActivity : ComponentActivity() {

    private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarBordeABorde()
        setContent {
            PizzeriaAppTheme {
                PantallaConVolver(titulo = "Repartidores", alVolver = { finish() }) {
                    PantallaRepartidores(
                        estado = viewModel.estado,
                        cargarSeguimiento = viewModel::cargarSeguimiento,
                        volver = { finish() }
                    )
                }
            }
        }
    }
}
