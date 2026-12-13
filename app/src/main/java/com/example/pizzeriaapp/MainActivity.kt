package com.example.pizzeriaapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.example.pizzeriaapp.ui.Navegacion
import com.example.pizzeriaapp.ui.PizzeriaViewModel
import com.example.pizzeriaapp.ui.activarBordeABorde
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Activity principal: Inicio, Clientes y Productos en su NavHost
// Pedidos, Nuevo pedido y Repartidores se abren en sus propias Activities con un intent explícito
class MainActivity : ComponentActivity() {

    // Sobrevive a los giros de pantalla; recibe el repositorio compartido de PizzeriaApp
    private val viewModel: PizzeriaViewModel by viewModels { PizzeriaViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activarBordeABorde()
        setContent {
            PizzeriaAppTheme {
                // El Scaffold con la barra superior está en Navegacion
                Navegacion(
                    viewModel = viewModel,
                    abrirPedidos = { startActivity(Intent(this, PedidosActivity::class.java)) },
                    abrirNuevoPedido = { startActivity(Intent(this, NuevoPedidoActivity::class.java)) },
                    abrirRepartidores = { startActivity(Intent(this, RepartidoresActivity::class.java)) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
