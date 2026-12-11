package com.example.pizzeriaapp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pizzeriaapp.ui.Navegacion
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

class MainActivity : ComponentActivity() {

    // Un solo ViewModel para toda la app; sobrevive a los giros de pantalla
    // Recibe el repositorio compartido que guarda PizzeriaApp
    private val viewModel: PizzeriaViewModel by viewModels {
        viewModelFactory {
            initializer { PizzeriaViewModel((application as PizzeriaApp).repositorio) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Arriba la barra es café oscuro: íconos claros en la barra de estado
        // Abajo el fondo es crema: íconos oscuros en la barra de navegación
        // (igual aunque el teléfono esté en modo oscuro)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        setContent {
            PizzeriaAppTheme {
                // El Scaffold con la barra superior está en Navegacion
                Navegacion(viewModel = viewModel, modifier = Modifier.fillMaxSize())
            }
        }
    }
}
