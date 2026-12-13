package com.example.pizzeriaapp.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

// Rutas del NavHost de MainActivity
// Pedidos, Nuevo pedido y Repartidores no están aquí: son Activities propias
object Rutas {
    const val PRINCIPAL = "principal"
    const val CLIENTES = "clientes"
    const val PRODUCTOS = "productos"
}

// Una opción del menú desplegable: texto, ícono y qué hace al elegirla
private data class OpcionMenu(val texto: String, val icono: ImageVector, val alElegir: () -> Unit)

// Título de la barra según la pantalla actual
private fun tituloDe(ruta: String?): String = when (ruta) {
    Rutas.CLIENTES -> "Clientes"
    Rutas.PRODUCTOS -> "Productos"
    else -> "Inicio"
}

// Barra superior y pantallas de MainActivity; todas usan el mismo ViewModel que llega desde ella
// abrirPedidos, abrirNuevoPedido y abrirRepartidores los entrega MainActivity: lanzan las otras Activities con un intent
@Composable
fun Navegacion(
    viewModel: PizzeriaViewModel,
    abrirPedidos: () -> Unit,
    abrirNuevoPedido: () -> Unit,
    abrirRepartidores: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()

    // Ruta de la pantalla visible; se actualiza sola cada vez que se navega
    val entradaActual by navController.currentBackStackEntryAsState()
    val rutaActual = entradaActual?.destination?.route

    // Las opciones dentro del NavHost navegan; Pedidos, Nuevo pedido y Repartidores abren su Activity
    val opcionesMenu = listOf(
        OpcionMenu("Inicio", Icons.Default.Home) { navegarDesdeMenu(navController, Rutas.PRINCIPAL) },
        OpcionMenu("Clientes", Icons.Default.Person) { navegarDesdeMenu(navController, Rutas.CLIENTES) },
        OpcionMenu("Pedidos", Icons.Default.ShoppingCart, abrirPedidos),
        OpcionMenu("Nuevo pedido", Icons.Default.Add, abrirNuevoPedido),
        OpcionMenu("Repartidores", Icons.Default.LocationOn, abrirRepartidores),
        // Versión que se invierte en idiomas de derecha a izquierda (la de Icons.Default está obsoleta)
        OpcionMenu("Productos", Icons.AutoMirrored.Filled.List) { navegarDesdeMenu(navController, Rutas.PRODUCTOS) }
    )

    Scaffold(
        modifier = modifier,
        topBar = { BarraSuperior(titulo = tituloDe(rutaActual), opciones = opcionesMenu) }
    ) { innerPadding ->
        // En pantallas anchas (tablets) el contenido no pasa de ANCHO_MAXIMO y queda centrado
        ContenidoCentrado(innerPadding) {
            // Al navegar (ir o volver) la pantalla que sale se desvanece y la que entra aparece
            NavHost(
                navController = navController,
                startDestination = Rutas.PRINCIPAL,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { Animaciones.entrada() },
                exitTransition = { Animaciones.salida() },
                popEnterTransition = { Animaciones.entrada() },
                popExitTransition = { Animaciones.salida() }
            ) {
                composable(Rutas.PRINCIPAL) {
                    PantallaPrincipal(
                        estado = viewModel.estado,
                        cargarResumen = viewModel::cargarResumen,
                        verPedidos = abrirPedidos,
                        nuevoPedido = abrirNuevoPedido,
                        verClientes = { navController.navigate(Rutas.CLIENTES) },
                        verRepartidores = abrirRepartidores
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
private fun BarraSuperior(titulo: String, opciones: List<OpcionMenu>) {
    // Si el menú está abierto; se recuerda entre recomposiciones
    var expandido by remember { mutableStateOf(false) }

    TopAppBar(
        title = { Text(text = titulo, style = MaterialTheme.typography.titleLarge) },
        colors = coloresBarraSuperior(),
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
                opciones.forEach { opcion ->
                    DropdownMenuItem(
                        text = { Text(text = opcion.texto, style = MaterialTheme.typography.bodyLarge) },
                        leadingIcon = { Icon(imageVector = opcion.icono, contentDescription = null) },
                        colors = MenuDefaults.itemColors(
                            textColor = MaterialTheme.colorScheme.onSurface,
                            leadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        onClick = {
                            expandido = false
                            opcion.alElegir()
                        }
                    )
                }
            }
        }
    )
}
