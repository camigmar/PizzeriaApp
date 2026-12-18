package com.example.pizzeriaapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.logica.FiltroPedidos
import com.example.pizzeriaapp.logica.OrdenClientes
import com.example.pizzeriaapp.logica.OrdenPedidos
import com.example.pizzeriaapp.logica.textoCantidad
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega

// Piezas de búsqueda y filtros de las listas de pedidos y clientes
// Solo muestran el filtro y avisan los cambios: filtrar y ordenar lo hace logica/Filtros.kt en el ViewModel

const val TAG_BUSQUEDA = "busqueda"

// Campo de búsqueda con lupa y una X para borrar lo escrito
@Composable
fun CampoBusqueda(
    texto: String,
    etiqueta: String,
    alCambiar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = texto,
        onValueChange = alCambiar,
        label = { Text(etiqueta) },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (texto.isNotEmpty()) {
                IconButton(onClick = { alCambiar("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Borrar búsqueda")
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier
            .fillMaxWidth()
            .testTag(TAG_BUSQUEDA)
    )
}

// Título pequeño y una fila de chips que se acomodan en varias líneas si no caben
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrupoChips(titulo: String, contenido: @Composable () -> Unit) {
    Column {
        Text(
            text = titulo,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) { contenido() }
    }
}

@Composable
fun Chip(texto: String, elegido: Boolean, alTocar: () -> Unit) {
    FilterChip(selected = elegido, onClick = alTocar, label = { Text(texto) })
}

// Cuántos filtros del panel están puestos (cada estado elegido, la entrega y el repartidor)
// La búsqueda tiene su propio campo a la vista y el orden no oculta pedidos: no cuentan
fun cantidadFiltrosActivos(filtro: FiltroPedidos): Int =
    filtro.estados.size + (if (filtro.entrega != null) 1 else 0) + (if (filtro.repartidor != null) 1 else 0)

// Fila compacta: "Filtros (N)" (abre o cierra el panel, si hay panel), "N pedidos" y
// "Limpiar filtros" (solo si hay algo filtrando)
@Composable
fun BarraResultados(
    cantidad: Int,
    singular: String,
    plural: String,
    filtrando: Boolean,
    alLimpiar: () -> Unit,
    modifier: Modifier = Modifier,
    panelAbierto: Boolean? = null,
    filtrosActivos: Int = 0,
    alAlternarPanel: () -> Unit = {},
    textoLimpiar: String = "Limpiar filtros"
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (panelAbierto != null) {
            FilterChip(
                selected = panelAbierto,
                onClick = alAlternarPanel,
                label = { Text(if (filtrosActivos > 0) "Filtros ($filtrosActivos)" else "Filtros") },
                trailingIcon = {
                    Icon(
                        imageVector = if (panelAbierto) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (panelAbierto) "Ocultar filtros" else "Mostrar filtros"
                    )
                }
            )
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = textoCantidad(cantidad, singular, plural),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f)
        )
        if (filtrando) {
            TextButton(onClick = alLimpiar) { Text(textoLimpiar) }
        }
    }
}

// Panel de filtros de pedidos; aparece y desaparece con el fade de Animaciones
@Composable
fun ColumnScope.PanelFiltrosPedidos(
    visible: Boolean,
    filtro: FiltroPedidos,
    repartidores: List<String>,
    alternarEstado: (EstadoPedido) -> Unit,
    alternarEntrega: (PreferenciaEntrega) -> Unit,
    alternarRepartidor: (String) -> Unit,
    ordenar: (OrdenPedidos) -> Unit
) {
    AnimatedVisibility(visible = visible, enter = Animaciones.entrada(), exit = Animaciones.salidaRapida()) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            GrupoChips("Estado (puedes elegir varios)") {
                EstadoPedido.entries.forEach { estado ->
                    Chip(estado.texto, estado in filtro.estados) { alternarEstado(estado) }
                }
            }
            GrupoChips("Entrega") {
                PreferenciaEntrega.entries.forEach { entrega ->
                    Chip(entrega.texto, filtro.entrega == entrega) { alternarEntrega(entrega) }
                }
            }
            GrupoChips("Repartidor") {
                if (repartidores.isEmpty()) {
                    Text(
                        "Ningún pedido tiene repartidor todavía",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                repartidores.forEach { nombre ->
                    Chip(nombre, filtro.repartidor == nombre) { alternarRepartidor(nombre) }
                }
            }
            GrupoChips("Ordenar por") {
                OrdenPedidos.entries.forEach { orden ->
                    Chip(orden.texto, filtro.orden == orden) { ordenar(orden) }
                }
            }
        }
    }
}

@Composable
fun FilaOrdenClientes(orden: OrdenClientes, ordenar: (OrdenClientes) -> Unit) {
    GrupoChips("Ordenar por") {
        OrdenClientes.entries.forEach { opcion ->
            Chip(opcion.texto, orden == opcion) { ordenar(opcion) }
        }
    }
}

// Mensaje centrado de lista vacía, con un botón opcional (por ejemplo "Limpiar filtros")
@Composable
fun MensajeListaVacia(
    titulo: String,
    detalle: String,
    modifier: Modifier = Modifier,
    textoBoton: String? = null,
    alPresionar: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = titulo, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            text = detalle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (textoBoton != null) TextButton(onClick = alPresionar) { Text(textoBoton) }
    }
}
