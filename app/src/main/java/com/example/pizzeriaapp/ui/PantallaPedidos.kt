package com.example.pizzeriaapp.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.logica.OrdenPedidos
import com.example.pizzeriaapp.logica.motivoNoEditarPedido
import com.example.pizzeriaapp.logica.motivoNoEliminarPedido
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega

// Etiquetas para encontrar la lista y cada tarjeta en las pruebas instrumentadas (no se ven en pantalla)
const val TAG_LISTA_PEDIDOS = "lista_pedidos"

fun tagPedido(id: Long): String = "pedido_$id"

// Pedidos agrupados por estado, en el orden en que avanzan (los grupos vacíos no se muestran)
fun agruparPorEstado(pedidos: List<Pedido>): List<Pair<EstadoPedido, List<Pedido>>> {
    val porEstado = pedidos.groupBy { it.estado }
    return EstadoPedido.entries.mapNotNull { estado -> porEstado[estado]?.let { estado to it } }
}

// Lista de los pedidos del día, agrupada por estado con un encabezado por grupo
// Arriba: búsqueda, contador "N pedidos", "Limpiar filtros" y un panel plegable con los filtros
// (estado, entrega, repartidor) y el orden. Lo que se muestra es estado.pedidosFiltrados, que
// calcula el ViewModel con logica/Filtros.kt: la pantalla no filtra ni ordena
// Cada tarjeta: cliente, estado y acciones (avanzar, cancelar, editar, eliminar, compartir)
// La pantalla solo muestra y avisa; las reglas (qué se puede hacer y cómo) están en el modelo,
// en logica/Gestion.kt y en el repositorio. Las acciones llegan como lambdas desde PedidosActivity
// Si una acción no se permite en ese estado, se explica con avisar (Snackbar) en vez de no hacer nada
@Composable
fun PantallaPedidos(
    estado: EstadoPizzeria,
    cargarPedidos: () -> Unit,
    avanzarEstado: (Long) -> Unit,
    cancelarPedido: (Long) -> Unit,
    compartirPedido: (Pedido) -> Unit,
    exportarPedidos: () -> Unit,
    volver: () -> Unit,
    modifier: Modifier = Modifier,
    editarPedido: (Long) -> Unit = {},
    eliminarPedido: (Long) -> Unit = {},
    avisar: (String) -> Unit = {},
    buscar: (String) -> Unit = {},
    alternarEstado: (EstadoPedido) -> Unit = {},
    alternarEntrega: (PreferenciaEntrega) -> Unit = {},
    alternarRepartidor: (String) -> Unit = {},
    ordenar: (OrdenPedidos) -> Unit = {},
    limpiarFiltros: () -> Unit = {},
    verDetalle: (Long) -> Unit = {}
) {
    // Parte oculta y al abrir la pantalla pasa a visible: la lista aparece con Fade In
    val aparicion = remember { MutableTransitionState(false) }

    // Id del pedido a cancelar o eliminar mientras se muestra la confirmación (null: sin diálogo)
    // rememberSaveable: el diálogo sigue abierto si se gira la pantalla
    var idACancelar by rememberSaveable { mutableStateOf<Long?>(null) }
    var idAEliminar by rememberSaveable { mutableStateOf<Long?>(null) }

    // Panel de filtros abierto o cerrado (los filtros en sí viven en el ViewModel)
    var panelAbierto by rememberSaveable { mutableStateOf(false) }

    // Se agrupa solo cuando cambia la lista filtrada, no en cada recomposición
    val grupos = remember(estado.pedidosFiltrados) { agruparPorEstado(estado.pedidosFiltrados) }
    val filtro = estado.filtroPedidos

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

        CampoBusqueda(
            texto = filtro.busqueda,
            etiqueta = "Buscar por cliente, N° o producto",
            alCambiar = buscar
        )
        Column {
            BarraResultados(
                cantidad = estado.pedidosFiltrados.size,
                singular = "pedido",
                plural = "pedidos",
                filtrando = filtro.activo,
                alLimpiar = limpiarFiltros,
                panelAbierto = panelAbierto,
                alAlternarPanel = { panelAbierto = !panelAbierto }
            )
            PanelFiltrosPedidos(
                visible = panelAbierto,
                filtro = filtro,
                repartidores = estado.repartidoresEnPedidos,
                alternarEstado = alternarEstado,
                alternarEntrega = alternarEntrega,
                alternarRepartidor = alternarRepartidor,
                ordenar = ordenar
            )
        }

        // weight(1f) deja este espacio entre los filtros y el botón;
        // el indicador y la lista comparten el lugar para que no salte al cambiar
        Box(modifier = Modifier.weight(1f)) {
            // Indicador mientras se cargan los pedidos; se va rápido cuando llegan
            // Va primero en el Box para quedar DETRÁS de la lista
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

            // Lista vacía: sin pedidos en el día, o ninguno coincide con la búsqueda y los filtros
            androidx.compose.animation.AnimatedVisibility(
                visible = estado.datosListos && !estado.cargando && estado.pedidosFiltrados.isEmpty(),
                enter = Animaciones.entrada(),
                exit = Animaciones.salidaRapida(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                if (estado.pedidos.isEmpty()) {
                    MensajeListaVacia(
                        titulo = "Todavía no hay pedidos",
                        detalle = "Los pedidos nuevos aparecerán aquí."
                    )
                } else {
                    MensajeListaVacia(
                        titulo = "Ningún pedido coincide",
                        detalle = "Prueba con otra búsqueda o quita algunos filtros.",
                        textoBoton = "Limpiar filtros",
                        alPresionar = limpiarFiltros
                    )
                }
            }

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
                    grupos.forEach { (estadoGrupo, pedidos) ->
                        item(key = "grupo_${estadoGrupo.name}") {
                            EncabezadoGrupo(
                                texto = estadoGrupo.texto,
                                cantidad = pedidos.size,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = Animaciones.fadeFila(),
                                    fadeOutSpec = Animaciones.fadeFila()
                                )
                            )
                        }
                        // El id único del pedido sirve de clave: al cambiar de estado la tarjeta
                        // se desvanece de un grupo y aparece en el otro
                        items(pedidos, key = { it.id }) { pedido ->
                            TarjetaPedido(
                                pedido = pedido,
                                alAvanzar = { avanzarEstado(pedido.id) },
                                alCancelar = { idACancelar = pedido.id },
                                alCompartir = { compartirPedido(pedido) },
                                alVerDetalle = { verDetalle(pedido.id) },
                                alEditar = {
                                    val motivo = motivoNoEditarPedido(pedido)
                                    if (motivo == null) editarPedido(pedido.id) else avisar(motivo.mensaje)
                                },
                                alEliminar = {
                                    val motivo = motivoNoEliminarPedido(pedido)
                                    if (motivo == null) idAEliminar = pedido.id else avisar(motivo.mensaje)
                                },
                                modifier = Modifier
                                    .animateItem(
                                        fadeInSpec = Animaciones.fadeFila(),
                                        fadeOutSpec = Animaciones.fadeFila()
                                    )
                                    .testTag(tagPedido(pedido.id))
                            )
                        }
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
        val deQuien = if (cliente != null) " de $cliente" else ""
        DialogoConfirmacion(
            titulo = "¿Cancelar el pedido?",
            texto = "El pedido$deQuien quedará cancelado y no se podrá volver a activar.",
            textoConfirmar = "Sí, cancelar",
            textoDescartar = "No",
            alConfirmar = {
                cancelarPedido(id)
                idACancelar = null
            },
            alDescartar = { idACancelar = null }
        )
    }

    // Confirmación antes de eliminar: el pedido desaparece de la lista (no queda como cancelado)
    idAEliminar?.let { id ->
        val cliente = estado.pedidos.find { it.id == id }?.cliente?.nombre
        val deQuien = if (cliente != null) " de $cliente" else ""
        DialogoConfirmacion(
            titulo = "¿Eliminar el pedido?",
            texto = "El pedido N° $id$deQuien se borrará de la lista. Esta acción no se puede deshacer.",
            textoConfirmar = "Sí, eliminar",
            textoDescartar = "No",
            alConfirmar = {
                eliminarPedido(id)
                idAEliminar = null
            },
            alDescartar = { idAEliminar = null }
        )
    }
}

// Tarjeta de un pedido: el cliente como título (al tocarlo se abre el detalle) con Editar, Eliminar
// y Compartir, su estado y dos botones
// Avanzar y Cancelar se habilitan según el estado; Editar y Eliminar explican por qué no se puede
@Composable
private fun TarjetaPedido(
    pedido: Pedido,
    alAvanzar: () -> Unit,
    alCancelar: () -> Unit,
    alCompartir: () -> Unit,
    alEditar: () -> Unit,
    alEliminar: () -> Unit,
    alVerDetalle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nombre = pedido.cliente.nombre
    TarjetaPizzeria(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Espacios.tarjeta),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Tocar el nombre o el resumen abre el detalle con su historial
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClickLabel = "Ver detalle del pedido de $nombre", role = Role.Button, onClick = alVerDetalle)
                ) {
                    Text(text = nombre, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "N° ${pedido.id} · ${pedido.resumirProductos()}" +
                            (pedido.repartidor?.let { " · Lo lleva $it" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                // Atenuados cuando el estado no lo permite (al tocarlos se explica el motivo)
                val colorEditar = if (pedido.estado.admiteEditar) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline
                val colorEliminar = if (pedido.estado.admiteEliminar) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline
                IconButton(onClick = alEditar) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar pedido de $nombre", tint = colorEditar)
                }
                IconButton(onClick = alEliminar) {
                    Icon(Icons.Default.Delete, contentDescription = "Eliminar pedido de $nombre", tint = colorEliminar)
                }
                IconButton(onClick = alCompartir) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Compartir pedido de $nombre",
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
