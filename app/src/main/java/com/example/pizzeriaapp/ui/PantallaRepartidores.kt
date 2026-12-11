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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.Repartidor

// Seguimiento de repartidores: cada repartidor con los pedidos que lleva "En camino"
// La asignación ya viene calculada en el estado (estado.asignacion, regla de logica/Repartos.kt)
@Composable
fun PantallaRepartidores(
    estado: EstadoPizzeria,
    cargarSeguimiento: () -> Unit,
    volver: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Parte oculta y al abrir la pantalla pasa a visible: la lista aparece con Fade In
    val aparicion = remember { MutableTransitionState(false) }

    // Al abrir la pantalla: se muestra la lista y se piden repartidores y pedidos
    LaunchedEffect(Unit) {
        aparicion.targetState = true
        cargarSeguimiento()
    }

    val asignacion = estado.asignacion

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Espacios.pantalla),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
    ) {
        SubtituloPantalla("Pedidos en camino por repartidor")

        // weight(1f) deja este espacio entre el subtítulo y el botón;
        // el indicador y la lista comparten el lugar para que no salte al cambiar
        Box(modifier = Modifier.weight(1f)) {
            // Indicador mientras se cargan los datos (solo la primera vez: luego salen de la caché)
            // Va primero en el Box para quedar DETRÁS de la lista
            // Dentro de un Box se usa la versión general de AnimatedVisibility
            // (la de ColumnScope no se puede llamar aquí)
            androidx.compose.animation.AnimatedVisibility(
                visible = estado.cargando && estado.repartidores.isEmpty(),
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
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)
                ) {
                    items(asignacion.porRepartidor) { seguimiento ->
                        TarjetaRepartidor(repartidor = seguimiento.repartidor, pedidos = seguimiento.pedidos)
                    }

                    // Solo aparece si hay pedidos en camino y ningún repartidor disponible
                    if (asignacion.sinAsignar.isNotEmpty()) {
                        item {
                            TarjetaSinAsignar(pedidos = asignacion.sinAsignar)
                        }
                    }
                }
            }
        }

        BotonContorno(texto = "Volver", alPresionar = volver)
    }
}

// Tarjeta de un repartidor: inicial, nombre, distancia y disponibilidad, y debajo sus pedidos
@Composable
private fun TarjetaRepartidor(repartidor: Repartidor, pedidos: List<Pedido>) {
    TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Espacios.tarjeta),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Espacios.tarjeta)
            ) {
                // Círculo con la inicial; más apagado si el repartidor no está disponible
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            if (repartidor.disponible) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = repartidor.nombre.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (repartidor.disponible) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(text = repartidor.nombre, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "A ${repartidor.distanciaKm} km · " +
                            if (repartidor.disponible) "Disponible" else "No disponible",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Cantidad de pedidos que lleva, destacada como los totales
                Text(
                    text = pedidos.size.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (pedidos.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary
                )
            }

            ListaPedidosEnCamino(pedidos)
        }
    }
}

// Tarjeta para los pedidos en camino que no tienen repartidor
@Composable
private fun TarjetaSinAsignar(pedidos: List<Pedido>) {
    TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Espacios.tarjeta),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = "Sin repartidor disponible", style = MaterialTheme.typography.titleMedium)
            ListaPedidosEnCamino(pedidos)
        }
    }
}

// Cliente y dirección de cada pedido en camino, o un aviso si no hay ninguno
@Composable
private fun ListaPedidosEnCamino(pedidos: List<Pedido>) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

    if (pedidos.isEmpty()) {
        Text(
            text = "Sin pedidos en camino",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    pedidos.forEach { pedido ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(text = pedido.cliente.nombre, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = pedido.cliente.direccion,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            EtiquetaEstado(estado = pedido.estado)
        }
    }
}
