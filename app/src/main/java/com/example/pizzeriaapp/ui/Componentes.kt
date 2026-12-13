package com.example.pizzeriaapp.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.ui.theme.VerdeProfundo
import com.example.pizzeriaapp.ui.theme.VerdeSuave

// Piezas visuales comunes para que las tres pantallas se vean iguales

// Márgenes y espacios de todas las pantallas
object Espacios {
    val pantalla = 20.dp      // margen exterior de cada pantalla
    val entreBloques = 16.dp  // entre título, contenido y botones
    val entreTarjetas = 12.dp // entre tarjetas de una lista
    val tarjeta = 16.dp       // relleno dentro de una tarjeta
}

// Tarjeta plana: sin sombra, con borde fino y esquinas redondeadas (forma "medium" del tema)
@Composable
fun TarjetaPizzeria(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        content = contenido
    )
}

// Título grande de cada pantalla
@Composable
fun TituloPantalla(texto: String, modifier: Modifier = Modifier) {
    Text(
        text = texto,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier
    )
}

// Texto corto bajo la barra superior, cuando la barra ya muestra el nombre de la pantalla
@Composable
fun SubtituloPantalla(texto: String, modifier: Modifier = Modifier) {
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

// Indicador circular con un mensaje debajo, por ejemplo "Cargando pedidos..."
@Composable
fun IndicadorCarga(mensaje: String, modifier: Modifier = Modifier) {
    // El ViewModel borra el mensaje al terminar la carga, pero el indicador aún se está
    // desvaneciendo: se guarda el último mensaje no vacío para que el texto no se corte antes
    var ultimoMensaje by remember { mutableStateOf(mensaje) }
    LaunchedEffect(mensaje) {
        if (mensaje.isNotEmpty()) ultimoMensaje = mensaje
    }
    val texto = mensaje.ifEmpty { ultimoMensaje }.ifEmpty { "Cargando..." }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 4.dp
        )
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// Etiqueta píldora con el estado de un pedido; cada estado tiene su par de colores
// (fondo suave y texto oscuro del mismo tono, para que se lea bien)
@Composable
fun EtiquetaEstado(estado: EstadoPedido, modifier: Modifier = Modifier) {
    val colores = MaterialTheme.colorScheme
    val (fondo, texto) = when (estado) {
        EstadoPedido.EN_PREPARACION -> colores.secondaryContainer to colores.onSecondaryContainer // naranja
        EstadoPedido.LISTO -> colores.primaryContainer to colores.onPrimaryContainer              // rojo
        EstadoPedido.EN_CAMINO -> colores.outlineVariant to colores.tertiary                       // café
        EstadoPedido.ENTREGADO -> VerdeSuave to VerdeProfundo                                      // verde
        EstadoPedido.CANCELADO -> colores.surfaceVariant to colores.onSurfaceVariant               // gris
    }

    Text(
        text = estado.texto,
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.3.sp),
        color = texto,
        modifier = modifier
            .background(fondo, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

// Botón píldora con el color primario
@Composable
fun BotonPrincipal(
    texto: String,
    alPresionar: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true
) {
    Button(
        onClick = alPresionar,
        enabled = habilitado,
        shape = CircleShape,
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Text(texto, style = MaterialTheme.typography.labelLarge.copy(fontSize = 17.sp))
    }
}

// Botón píldora con borde, para acciones secundarias como "Volver"
@Composable
fun BotonContorno(texto: String, alPresionar: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = alPresionar,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Text(texto)
    }
}
