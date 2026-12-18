package com.example.pizzeriaapp.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.logica.textoDia
import com.example.pizzeriaapp.logica.textoHoraYUsuario
import com.example.pizzeriaapp.modelo.EventoPedido
import com.example.pizzeriaapp.modelo.TipoEvento
import java.time.LocalDate

const val TAG_LISTA_ACTIVIDAD = "lista_actividad"

// Registro general de actividad: todos los eventos de todos los pedidos, agrupados por día
// (el más reciente primero). Los datos ya vienen agrupados en estado.actividad (lo calcula el
// ViewModel) y se actualizan solos cuando alguien cambia un pedido
@Composable
fun PantallaActividad(
    estado: EstadoPizzeria,
    volver: () -> Unit,
    modifier: Modifier = Modifier,
    hoy: LocalDate = LocalDate.now()
) {
    // Parte oculta y al abrir la pantalla pasa a visible: la lista aparece con Fade In
    val aparicion = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { aparicion.targetState = true }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Espacios.pantalla),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
    ) {
        SubtituloPantalla("Historial de todos los pedidos")

        Box(modifier = Modifier.weight(1f)) {
            androidx.compose.animation.AnimatedVisibility(
                visible = estado.actividad.isEmpty(),
                enter = Animaciones.entrada(),
                exit = Animaciones.salidaRapida(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                MensajeListaVacia(
                    titulo = "Sin actividad todavía",
                    detalle = "Cuando se cree, edite, avance, cancele o elimine un pedido, quedará anotado aquí."
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visibleState = aparicion,
                enter = Animaciones.entrada(),
                exit = Animaciones.salida()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(TAG_LISTA_ACTIVIDAD),
                    verticalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)
                ) {
                    estado.actividad.forEach { (dia, eventos) ->
                        item(key = "dia_$dia") {
                            EncabezadoGrupo(
                                texto = textoDia(dia, hoy),
                                cantidad = eventos.size,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = Animaciones.fadeFila(),
                                    fadeOutSpec = Animaciones.fadeFila()
                                )
                            )
                        }
                        // El id del evento es único: cada evento nuevo aparece con fade arriba de su día
                        items(eventos, key = { "evento_${it.id}" }) { evento ->
                            TarjetaPizzeria(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = Animaciones.fadeFila(),
                                        fadeOutSpec = Animaciones.fadeFila()
                                    )
                            ) {
                                FilaEvento(evento = evento, mostrarPedido = true, modifier = Modifier.padding(Espacios.tarjeta))
                            }
                        }
                    }
                }
            }
        }

        BotonContorno(texto = "Volver", alPresionar = volver)
    }
}

// Sección "Historial" del detalle del pedido: su línea de tiempo, el más reciente primero
// Sin LazyColumn: va dentro de una pantalla que ya se desplaza (y un pedido tiene pocos eventos)
@Composable
fun HistorialPedido(eventos: List<EventoPedido>, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(text = "Historial", style = MaterialTheme.typography.titleMedium)
        if (eventos.isEmpty()) {
            Text(
                text = "Todavía no hay movimientos registrados para este pedido.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        eventos.forEach { evento -> FilaEvento(evento = evento, mostrarPedido = false) }
    }
}

// Un evento: punto de color según el tipo, el tipo (y N° de pedido), el detalle y "hora · usuario"
@Composable
fun FilaEvento(evento: EventoPedido, mostrarPedido: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(10.dp)
                .background(colorDe(evento.tipo), CircleShape)
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (mostrarPedido) "${evento.tipo} · Pedido N° ${evento.pedidoId}" else evento.tipo.texto,
                style = MaterialTheme.typography.titleSmall
            )
            Text(text = evento.detalle, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = textoHoraYUsuario(evento),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun colorDe(tipo: TipoEvento): Color = when (tipo) {
    TipoEvento.CREADO -> MaterialTheme.colorScheme.primary
    TipoEvento.EDITADO, TipoEvento.REPARTIDOR_ASIGNADO -> MaterialTheme.colorScheme.tertiary
    TipoEvento.ESTADO_CAMBIADO -> MaterialTheme.colorScheme.secondary
    TipoEvento.CANCELADO, TipoEvento.ELIMINADO -> MaterialTheme.colorScheme.error
}
