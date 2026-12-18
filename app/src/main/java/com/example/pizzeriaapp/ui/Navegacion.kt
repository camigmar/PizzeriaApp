package com.example.pizzeriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.pizzeriaapp.logica.ErrorGestion
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController

// Rutas del NavHost de MainActivity
// Pedidos, Nuevo pedido y Repartidores no están aquí: son Activities propias
object Rutas {
    // Acceso, sin sesión
    const val LOGIN = "login"
    const val RECUPERAR = "recuperar"

    // Con sesión
    const val PRINCIPAL = "principal"
    const val CLIENTES = "clientes"
    const val CLIENTE_NUEVO = "cliente_nuevo"
    const val CLIENTE_EDITAR = "cliente/{id}"
    const val PRODUCTOS = "productos"
    const val ACTIVIDAD = "actividad"

    fun editarCliente(id: Long) = "cliente/$id"
}

// Una opción del menú desplegable: texto, ícono y qué hace al elegirla
private data class OpcionMenu(val texto: String, val icono: ImageVector, val alElegir: () -> Unit)

// Título de la barra según la pantalla actual
private fun tituloDe(ruta: String?): String = when (ruta) {
    Rutas.CLIENTES -> "Clientes"
    Rutas.CLIENTE_NUEVO -> "Nuevo cliente"
    Rutas.CLIENTE_EDITAR -> "Editar cliente"
    Rutas.PRODUCTOS -> "Productos"
    Rutas.ACTIVIDAD -> "Actividad"
    else -> "Inicio"
}

// Sin sesión solo existen Login y Recuperar: Inicio y las demás pantallas ni siquiera se crean
// Al iniciar o cerrar sesión se cambia de un grupo a otro con el fade de Animaciones
// abrirPedidos, abrirNuevoPedido y abrirRepartidores los entrega MainActivity: lanzan las otras Activities con un intent
@Composable
fun Navegacion(
    viewModel: PizzeriaViewModel,
    authViewModel: AuthViewModel,
    abrirPedidos: () -> Unit,
    abrirNuevoPedido: () -> Unit,
    abrirRepartidores: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = authViewModel.sesion != null,
        transitionSpec = { Animaciones.entrada() togetherWith Animaciones.salida() },
        label = "sesion",
        modifier = modifier
    ) { conSesion ->
        if (conSesion) {
            NavegacionPrincipal(
                viewModel = viewModel,
                cerrarSesion = authViewModel::cerrarSesion,
                abrirPedidos = abrirPedidos,
                abrirNuevoPedido = abrirNuevoPedido,
                abrirRepartidores = abrirRepartidores,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            NavegacionAcceso(authViewModel, Modifier.fillMaxSize())
        }
    }
}

// Login y "Olvidé mi contraseña", con su barra superior
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NavegacionAcceso(authViewModel: AuthViewModel, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val entradaActual by navController.currentBackStackEntryAsState()
    val enRecuperacion = entradaActual?.destination?.route == Rutas.RECUPERAR

    // Atrás dentro de la recuperación: vuelve un paso; desde el primero, al login
    val volver: () -> Unit = {
        if (!authViewModel.pasoAnterior()) navController.popBackStack()
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (enRecuperacion) "Recuperar contraseña" else "Iniciar sesión",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    if (enRecuperacion) {
                        IconButton(onClick = volver) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    }
                },
                colors = coloresBarraSuperior()
            )
        }
    ) { innerPadding ->
        ContenidoCentrado(innerPadding) {
            NavHost(
                navController = navController,
                startDestination = Rutas.LOGIN,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { Animaciones.entrada() },
                exitTransition = { Animaciones.salida() },
                popEnterTransition = { Animaciones.entrada() },
                popExitTransition = { Animaciones.salida() }
            ) {
                composable(Rutas.LOGIN) {
                    PantallaLogin(
                        estado = authViewModel.login,
                        cambiarCorreo = authViewModel::cambiarCorreo,
                        cambiarContrasena = authViewModel::cambiarContrasena,
                        ingresar = authViewModel::ingresar,
                        olvideContrasena = {
                            authViewModel.empezarRecuperacion()
                            navController.navigate(Rutas.RECUPERAR) { launchSingleTop = true }
                        }
                    )
                }
                composable(Rutas.RECUPERAR) {
                    val estado = authViewModel.recuperacion
                    BackHandler(onBack = volver)

                    // Contraseña cambiada: de vuelta al login, que muestra el aviso
                    LaunchedEffect(estado.terminado) {
                        if (estado.terminado) navController.popBackStack(Rutas.LOGIN, inclusive = false)
                    }

                    PantallaRecuperacion(
                        estado = estado,
                        cambiarCorreo = authViewModel::cambiarCorreoRecuperacion,
                        solicitarCodigo = authViewModel::solicitarCodigo,
                        cambiarCodigo = authViewModel::cambiarCodigo,
                        verificarCodigo = authViewModel::verificarCodigo,
                        cambiarNueva = authViewModel::cambiarNueva,
                        cambiarConfirmacion = authViewModel::cambiarConfirmacion,
                        guardarContrasena = authViewModel::guardarContrasena
                    )
                }
            }
        }
    }
}

// Barra superior y pantallas con sesión; todas usan el mismo ViewModel que llega desde MainActivity
@Composable
private fun NavegacionPrincipal(
    viewModel: PizzeriaViewModel,
    cerrarSesion: () -> Unit,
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
        OpcionMenu("Actividad", Icons.Default.DateRange) { navegarDesdeMenu(navController, Rutas.ACTIVIDAD) },
        // Versión que se invierte en idiomas de derecha a izquierda (la de Icons.Default está obsoleta)
        OpcionMenu("Productos", Icons.AutoMirrored.Filled.List) { navegarDesdeMenu(navController, Rutas.PRODUCTOS) }
    )

    // Snackbar común a todas las pantallas del NavHost (sigue visible al volver a la lista)
    val estadoSnackbar = remember { SnackbarHostState() }
    MostrarAvisos(viewModel.estado.aviso, estadoSnackbar, viewModel::avisoMostrado)

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(estadoSnackbar) },
        topBar = {
            BarraSuperior(titulo = tituloDe(rutaActual), opciones = opcionesMenu, cerrarSesion = cerrarSesion)
        }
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
                        verRepartidores = abrirRepartidores,
                        verActividad = { navController.navigate(Rutas.ACTIVIDAD) { launchSingleTop = true } }
                    )
                }
                composable(Rutas.CLIENTES) {
                    PantallaClientes(
                        estado = viewModel.estado,
                        cargarClientes = viewModel::cargarClientes,
                        agregarCliente = { navController.navigate(Rutas.CLIENTE_NUEVO) { launchSingleTop = true } },
                        editarCliente = { id -> navController.navigate(Rutas.editarCliente(id)) { launchSingleTop = true } },
                        buscar = viewModel::buscarClientes,
                        ordenar = viewModel::ordenarClientes,
                        volver = { navController.popBackStack() }
                    )
                }
                composable(Rutas.CLIENTE_NUEVO) {
                    FichaCliente(viewModel, idCliente = null, cerrar = { navController.popBackStack() })
                }
                composable(
                    Rutas.CLIENTE_EDITAR,
                    arguments = listOf(navArgument("id") { type = NavType.LongType })
                ) { entrada ->
                    val id = entrada.arguments?.getLong("id")
                    FichaCliente(viewModel, idCliente = id, cerrar = { navController.popBackStack() })
                }
                composable(Rutas.ACTIVIDAD) {
                    PantallaActividad(estado = viewModel.estado, volver = { navController.popBackStack() })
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

// Ficha del cliente: idCliente null = nuevo; si el cliente ya no existe se avisa y se vuelve
// La ficha vive en su propio ViewModel (uno por entrada de navegación)
@Composable
private fun FichaCliente(pizzeria: PizzeriaViewModel, idCliente: Long?, cerrar: () -> Unit) {
    val ficha: FichaClienteViewModel = viewModel()
    val cliente = idCliente?.let { pizzeria.buscarCliente(it) }

    // Abierta con un id que no existe (por ejemplo, se eliminó en otra pantalla)
    if (idCliente != null && cliente == null && !ficha.formulario.esEdicion) {
        LaunchedEffect(Unit) {
            pizzeria.mostrarAviso(ErrorGestion.ClienteNoExiste.mensaje)
            cerrar()
        }
        return
    }
    // Se llena una sola vez (FichaClienteViewModel lo controla), antes de mostrar la ficha
    remember { ficha.iniciar(cliente) }

    PantallaFichaCliente(
        formulario = ficha.formulario,
        cambiarCampo = ficha::cambiarCampo,
        salirDeCampo = ficha::salirDeCampo,
        guardar = {
            val datos = ficha.confirmar()
            if (datos != null) {
                val listo = if (ficha.formulario.esEdicion) pizzeria.editarCliente(datos) else pizzeria.agregarCliente(datos)
                // Con error (por ejemplo, teléfono repetido) se queda en la ficha para corregir
                if (listo) cerrar() else ficha.reintentar()
            }
        },
        eliminar = {
            val id = ficha.formulario.idCliente
            if (id != null && pizzeria.eliminarCliente(id)) cerrar()
        },
        cancelar = cerrar
    )
}

// Desde el menú: deja solo Inicio debajo y no repite la pantalla si ya está arriba
private fun navegarDesdeMenu(navController: NavHostController, ruta: String) {
    navController.navigate(ruta) {
        popUpTo(Rutas.PRINCIPAL)
        launchSingleTop = true
    }
}

// Barra café oscuro con el título de la pantalla, el botón del menú y el de cerrar sesión
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarraSuperior(titulo: String, opciones: List<OpcionMenu>, cerrarSesion: () -> Unit) {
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

            IconButton(onClick = cerrarSesion) {
                // Versión que se invierte en idiomas de derecha a izquierda
                Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Cerrar sesión")
            }
        }
    )
}
