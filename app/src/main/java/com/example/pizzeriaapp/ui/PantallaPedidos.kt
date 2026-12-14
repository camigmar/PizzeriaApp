package com.example.pizzeriaapp.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.modelo.Pedido

// Etiquetas para encontrar la lista y cada tarjeta en las pruebas instrumentadas (no se ven en pantalla)
const val TAG_LISTA_PEDIDOS = "lista_pedidos"

fun tagPedido(id: Long): String = "pedido_$id"

// Lista de los pedidos del día: cliente, estado y acciones para avanzar o cancelar
// La pantalla solo muestra y avisa; las reglas (qué se puede hacer y cómo) están en el modelo
// y en el repositorio, y las acciones llegan como lambdas desde PedidosActivity (compartir crea el Intent allí)
// "Exportar pedidos" también solo avisa: la consulta al provider y el CSV se hacen en la Activity
@Composable
fun PantallaPedidos(
    estado: EstadoPizzeria,
    cargarPedidos: () -> Unit,
    avanzarEstado: (Long) -> Unit,
    cancelarPedido: (Long) -> Unit,
    compartirPedido: (Pedido) -> Unit,
    exportarPedidos: () -> Unit,
    volver: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Parte oculta y al abrir la pantalla pasa a visible: la lista aparece con Fade In
    val aparicion = remember { MutableTransitionState(false) }

    // Id del pedido que se quiere cancelar mientras se muestra la confirmación (null: sin diálogo)
    // rememberSaveable: el diálogo sigue abierto si se gira la pantalla
    var idACancelar by rememberSaveable { mutableStateOf<Long?>(null) }

    // Al abrir la pantalla: se muestra la lista y se piden los pedidos
    LaunchedEffect(Unit) {
        aparicion.targetState = true
        cargarPedidos()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Espacios.pantalla),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
    ) {
        SubtituloPantalla("Del día de hoy")

        // weight(1f) deja este espacio entre el subtítulo y el botón;
        // el indicador y la lista comparten el lugar para que no salte al cambiar
        Box(modifier = Modifier.weight(1f)) {
            // Indicador mientras se cargan los pedidos; se va rápido cuando llegan
            // (si ya hay pedidos en pantalla no se muestra, para no tapar la lista)
            // Va primero en el Box para quedar DETRÁS de la lista: mientras se
            // desvanece no tapa las tarjetas que aparecen ni ocupa espacio propio
            // Dentro de un Box se usa la versión general de AnimatedVisibility
            // (la de ColumnScope no se puede llamar aquí)
            androidx.compose.animation.AnimatedVisibility(
                visible = estado.cargando && estado.pedidos.isEmpty(),
                enter = Animaciones.entrada(),
                exit = Animaciones.salidaRapida(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                IndicadorCarga(mensaje = estado.mensaje)
            }

            // Dentro de un Box se usa la versión general de AnimatedVisibility
            // (la de ColumnScope no se puede llamar aquí)
            androidx.compose.animation.AnimatedVisibility(
                visibleState = aparicion,
                enter = Animaciones.entrada(),
                exit = Animaciones.salida()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(TAG_LISTA_PEDIDOS),
                    verticalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)
                ) {
                    // El id único del pedido sirve de clave para que Compose no confunda las tarjetas
                    items(estado.pedidos, key = { it.id }) { pedido ->
                        TarjetaPedido(
                            pedido = pedido,
                            alAvanzar = { avanzarEstado(pedido.id) },
                            alCancelar = { idACancelar = pedido.id },
                            alCompartir = { compartirPedido(pedido) },
                            modifier = Modifier.testTag(tagPedido(pedido.id))
                        )
                    }
                }
            }
        }

        // Exportar todos los pedidos en CSV (la Activity hace la consulta y el Intent)
        // Deshabilitado mientras no hay pedidos que exportar
        BotonPrincipal(
            texto = "Exportar pedidos",
            alPresionar = exportarPedidos,
            habilitado = estado.pedidos.isNotEmpty()
        )
        BotonContorno(texto = "Volver", alPresionar = volver)
    }

    // Confirmación antes de cancelar: solo al aceptar se llama a cancelarPedido
    idACancelar?.let { id ->
        val cliente = estado.pedidos.find { it.id == id }?.cliente?.nombre
        DialogoCancelar(
            cliente = cliente,
            alConfirmar = {
                cancelarPedido(id)
                idACancelar = null
            },
            alDescartar = { idACancelar = null }
        )
    }
}

// Tarjeta de un pedido: el cliente como título con el botón Compartir, su estado y los dos botones
// Cada botón se habilita según lo que permite el estado (admiteAvanzar / admiteCancelar)
@Composable
private fun TarjetaPedido(
    pedido: Pedido,
    alAvanzar: () -> Unit,
    alCancelar: () -> Unit,
    alCompartir: () -> Unit,
    modifier: Modifier = Modifier
) {
    TarjetaPizzeria(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Espacios.tarjeta),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cliente a la izquierda y el botón Compartir arriba a la derecha
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = pedido.cliente.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = alCompartir) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Compartir pedido de ${pedido.cliente.nombre}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            EtiquetaEstado(estado = pedido.estado)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)
            ) {
                Button(
                    onClick = alAvanzar,
                    enabled = pedido.estado.admiteAvanzar,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text("Avanzar estado", maxLines = 1)
                }
                OutlinedButton(
                    onClick = alCancelar,
                    enabled = pedido.estado.admiteCancelar,
                    shape = CircleShape,
                    border = BorderStroke(
                        1.dp,
                        if (pedido.estado.admiteCancelar) MaterialTheme.colorScheme.outline
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text("Cancelar", maxLines = 1)
                }
            }
        }
    }
}

// Diálogo de Material 3 para confirmar la cancelación
@Composable
private fun DialogoCancelar(cliente: String?, alConfirmar: () -> Unit, alDescartar: () -> Unit) {
    val deQuien = if (cliente != null) " de $cliente" else ""
    AlertDialog(
        onDismissRequest = alDescartar,
        title = { Text("¿Cancelar el pedido?") },
        text = { Text("El pedido$deQuien quedará cancelado y no se podrá volver a activar.") },
        confirmButton = {
            TextButton(
                onClick = alConfirmar,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("Sí, cancelar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = alDescartar,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
            ) {
                Text("No")
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge
    )
}
