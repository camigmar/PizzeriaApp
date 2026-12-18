package com.example.pizzeriaapp.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.logica.lineasDe
import com.example.pizzeriaapp.modelo.EventoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.util.formatearMonto

// Detalle de un pedido abierto desde un enlace (pizzeriaapp://pedido/3)
// Muestra el indicador mientras se busca, el detalle si existe o "Pedido no encontrado" si no
@Composable
fun PantallaDetallePedido(
    estado: EstadoPizzeria,
    cargarDetalle: () -> Unit,
    compartirPedido: (Pedido) -> Unit,
    volver: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) { cargarDetalle() }

    when (val detalle = estado.detalle) {
        DetallePedido.Buscando -> Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (estado.cargando) IndicadorCarga(mensaje = estado.mensaje)
        }
        DetallePedido.NoEncontrado -> PedidoNoEncontrado(volver, modifier)
        is DetallePedido.Encontrado -> DetalleEncontrado(detalle.pedido, estado.historial, compartirPedido, volver, modifier)
    }
}

@Composable
private fun DetalleEncontrado(
    pedido: Pedido,
    historial: List<EventoPedido>,
    compartirPedido: (Pedido) -> Unit,
    volver: () -> Unit,
    modifier: Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Espacios.pantalla),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
    ) {
        SubtituloPantalla("Pedido N° ${pedido.id}")

        // Cliente y estado
        TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(Espacios.tarjeta),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = pedido.cliente.nombre, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = pedido.cliente.direccion,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                pedido.repartidor?.let { repartidor ->
                    Text(
                        text = "Repartidor: $repartidor",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                EtiquetaEstado(estado = pedido.estado, modifier = Modifier.padding(top = 8.dp))
            }
        }

        // Productos: cantidad, nombre y lo que suman
        Text(
            text = "PRODUCTOS",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                lineasDe(pedido).forEachIndexed { indice, linea ->
                    if (indice > 0) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = Espacios.tarjeta)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Espacios.tarjeta, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${linea.cantidad} × ${linea.nombre}",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Text(text = formatearMonto(linea.subtotal), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        // Opciones del pedido: tamaño (con su recargo), ingredientes extra y forma de entrega
        val extras = if (pedido.extras.isEmpty()) "sin ingredientes extra" else "extra: ${pedido.extras.joinToString(", ")}"
        Text(
            text = "Pizzas ${pedido.tamano.texto.lowercase()}, $extras · ${pedido.entrega.texto}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (pedido.calcularRecargos() > 0) {
            Text(
                text = "Recargo por tamaño y extras: ${formatearMonto(pedido.calcularRecargos())}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        pedido.notas?.let { notas ->
            Text(
                text = "Notas: $notas",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Mismo bloque de totales que el formulario de nuevo pedido
        BloqueTotales(TotalesPedido.de(pedido))

        // Línea de tiempo del pedido (más reciente primero); se actualiza sola si cambia mientras se mira
        TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
            HistorialPedido(eventos = historial, modifier = Modifier.padding(Espacios.tarjeta))
        }

        BotonPrincipal(texto = "Compartir pedido", alPresionar = { compartirPedido(pedido) })
        BotonContorno(texto = "Volver", alPresionar = volver)
    }
}

// Mensaje claro cuando el enlace no es válido o el pedido no existe
@Composable
private fun PedidoNoEncontrado(volver: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Espacios.pantalla),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Pedido no encontrado",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            text = "El enlace no corresponde a ningún pedido. Revisa que el número sea correcto.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        BotonContorno(texto = "Volver", alPresionar = volver)
    }
}
