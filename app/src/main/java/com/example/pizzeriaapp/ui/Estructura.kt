package com.example.pizzeriaapp.ui

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

// Estructura común de las Activities: barras del sistema, barra superior y ancho máximo

// Ancho máximo del contenido de las pantallas (en una tablet no se estira todo)
val ANCHO_MAXIMO = 600.dp

// Arriba la barra es café oscuro: íconos claros en la barra de estado
// Abajo el fondo es crema: íconos oscuros en la barra de navegación
// (igual aunque el teléfono esté en modo oscuro)
fun ComponentActivity.activarBordeABorde() {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    )
}

// Colores de la barra superior: café oscuro con texto e íconos crema
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun coloresBarraSuperior(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.tertiary,
    titleContentColor = MaterialTheme.colorScheme.onTertiary,
    navigationIconContentColor = MaterialTheme.colorScheme.onTertiary,
    actionIconContentColor = MaterialTheme.colorScheme.onTertiary
)

// Deja el contenido bajo la barra superior, centrado y con ANCHO_MAXIMO como tope
// En un teléfono ocupa todo el ancho
@Composable
fun ContenidoCentrado(innerPadding: PaddingValues, contenido: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .padding(innerPadding)
            .fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = ANCHO_MAXIMO)
                .fillMaxSize(),
            content = contenido
        )
    }
}

// Pantalla de una Activity secundaria: barra con título y flecha para volver, y el contenido debajo
// estadoSnackbar: si se entrega, los Snackbar aparecen abajo de la pantalla
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaConVolver(
    titulo: String,
    alVolver: () -> Unit,
    modifier: Modifier = Modifier,
    estadoSnackbar: SnackbarHostState? = null,
    contenido: @Composable () -> Unit
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { estadoSnackbar?.let { SnackbarHost(it) } },
        topBar = {
            TopAppBar(
                title = { Text(text = titulo, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = alVolver) {
                        // Versión que se invierte en idiomas de derecha a izquierda
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = coloresBarraSuperior()
            )
        }
    ) { innerPadding ->
        ContenidoCentrado(innerPadding) { contenido() }
    }
}
