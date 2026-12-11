package com.example.pizzeriaapp.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

// Rutas de la app
object Rutas {
    const val PRINCIPAL = "principal"
    const val PEDIDOS = "pedidos"
    const val CLIENTES = "clientes"
    const val PRODUCTOS = "productos"
}

// Ancho máximo del contenido de las pantallas (en una tablet no se estira todo)
private val ANCHO_MAXIMO = 600.dp

// Una opción del menú desplegable: texto, ícono y ruta a la que lleva
private data class OpcionMenu(val texto: String, val icono: ImageVector, val ruta: String)

private val opcionesMenu = listOf(
    OpcionMenu("Inicio", Icons.Default.Home, Rutas.PRINCIPAL),
    OpcionMenu("Clientes", Icons.Default.Person, Rutas.CLIENTES),
    OpcionMenu("Pedidos", Icons.Default.ShoppingCart, Rutas.PEDIDOS),
    // Versión que se invierte en idiomas de derecha a izquierda (la de Icons.Default está obsoleta)
    OpcionMenu("Productos", Icons.AutoMirrored.Filled.List, Rutas.PRODUCTOS)
)

// Título de la barra según la pantalla actual
private fun tituloDe(ruta: String?): String = when (ruta) {
    Rutas.PEDIDOS -> "Pedidos"
    Rutas.CLIENTES -> "Clientes"
    Rutas.PRODUCTOS -> "Productos"
    else -> "Inicio"
}

// Barra superior y pantallas; todas usan el mismo ViewModel que llega desde MainActivity
@Composable
fun Navegacion(viewModel: PizzeriaViewModel, modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    // Ruta de la pantalla visible; se actualiza sola cada vez que se navega
    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route

    Scaffold(
        modifier = modifier,
        topBar = {
            BarraSuperior(
                titulo = tituloDe(rutaActual),
                irA = { ruta -> navegarDesdeMenu(navController, ruta) }
            )
        }
    ) { innerPadding ->
        // En pantallas anchas (tablets) el contenido no pasa de ANCHO_MAXIMO y queda centrado;
        // en un teléfono ocupa todo el ancho como antes
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            // Al navegar (ir o volver) la pantalla que sale se desvanece y la que entra aparece
            NavHost(
                navController = navController,
                startDestination = Rutas.PRINCIPAL,
                modifier = Modifier
                    .widthIn(max = ANCHO_MAXIMO)
                    .fillMaxSize(),
                enterTransition = { Animaciones.entrada() },
                exitTransition = { Animaciones.salida() },
                popEnterTransition = { Animaciones.entrada() },
                popExitTransition = { Animaciones.salida() }
            ) {
                composable(Rutas.PRINCIPAL) {
                    PantallaPrincipal(
                        estado = viewModel.estado,
                        cargarResumen = viewModel::cargarResumen,
                        verPedidos = { navController.navigate(Rutas.PEDIDOS) },
                        verClientes = { navController.navigate(Rutas.CLIENTES) }
                    )
                }
                composable(Rutas.PEDIDOS) {
                    PantallaPedidos(
                        estado = viewModel.estado,
                        cargarPedidos = viewModel::cargarPedidos,
                        avanzarEstado = { id -> viewModel.avanzarEstado(id) },
                        cancelarPedido = { id -> viewModel.cancelarPedido(id) },
                        volver = { navController.popBackStack() }
                    )
                }
                composable(Rutas.CLIENTES) {
                    PantallaClientes(
                        estado = viewModel.estado,
                        cargarClientes = viewModel::cargarClientes,
                        volver = { navController.popBackStack() }
                    )
                }
                composable(Rutas.PRODUCTOS) {
                    PantallaProductos(
                        estado = viewModel.estado,
                        cargarProductos = viewModel::cargarProductos,
                        volver = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

// Desde el menú: deja solo Inicio debajo y no repite la pantalla si ya está arriba
private fun navegarDesdeMenu(navController: NavHostController, ruta: String) {
    navController.navigate(ruta) {
        popUpTo(Rutas.PRINCIPAL)
        launchSingleTop = true
    }
}

// Barra café oscuro con el título de la pantalla y el botón del menú
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarraSuperior(titulo: String, irA: (String) -> Unit) {
    // Si el menú está abierto; se recuerda entre recomposiciones
    var expandido by remember { mutableStateOf(false) }

    TopAppBar(
        title = { Text(text = titulo, style = MaterialTheme.typography.titleLarge) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            titleContentColor = MaterialTheme.colorScheme.onTertiary,
            actionIconContentColor = MaterialTheme.colorScheme.onTertiary
        ),
        actions = {
            IconButton(onClick = { expandido = true }) {
                Icon(imageVector = Icons.Default.Menu, contentDescription = "Abrir menú")
            }

            // Sin tamaños fijos: el menú toma el ancho de su opción más larga
            DropdownMenu(
                expanded = expandido,
                onDismissRequest = { expandido = false },
                containerColor = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium
            ) {
                opcionesMenu.forEach { opcion ->
                    DropdownMenuItem(
                        text = { Text(text = opcion.texto, style = MaterialTheme.typography.bodyLarge) },
                        leadingIcon = { Icon(imageVector = opcion.icono, contentDescription = null) },
                        colors = MenuDefaults.itemColors(
                            textColor = MaterialTheme.colorScheme.onSurface,
                            leadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        onClick = {
                            expandido = false
                            irA(opcion.ruta)
                        }
                    )
                }
            }
        }
    )
}
