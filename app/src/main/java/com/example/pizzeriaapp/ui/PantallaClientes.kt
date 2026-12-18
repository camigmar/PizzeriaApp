package com.example.pizzeriaapp.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.logica.OrdenClientes
import com.example.pizzeriaapp.logica.textoCantidad
import com.example.pizzeriaapp.modelo.Cliente

// Etiqueta de cada tarjeta para las pruebas instrumentadas (no se ve en pantalla)
fun tagCliente(id: Long): String = "cliente_$id"

// Lista de los clientes registrados; tocar uno abre su ficha para editarlo o eliminarlo
// Búsqueda por nombre o teléfono (el teléfono se encuentra aunque se escriba con +56 o espacios)
// y orden por nombre o por cantidad de pedidos; lo calcula el ViewModel (estado.clientesFiltrados)
// Todo va en UN solo LazyColumn (buscador y orden, mensaje vacío, clientes y botones al final):
// nada queda fuera de alcance en pantallas chicas, en horizontal ni con el teclado abierto
@Composable
fun PantallaClientes(
    estado: EstadoPizzeria,
    cargarClientes: () -> Unit,
    agregarCliente: () -> Unit,
    editarCliente: (Long) -> Unit,
    volver: () -> Unit,
    modifier: Modifier = Modifier,
    buscar: (String) -> Unit = {},
    ordenar: (OrdenClientes) -> Unit = {}
) {
    // Parte oculta y al abrir la pantalla pasa a visible: la lista aparece con Fade In
    val aparicion = remember { MutableTransitionState(false) }
    val filtro = estado.filtroClientes
    val sinResultados = estado.datosListos && !estado.cargando && estado.clientesFiltrados.isEmpty()

    // Al abrir la pantalla: se muestra la lista y se piden los clientes
    LaunchedEffect(Unit) {
        aparicion.targetState = true
        cargarClientes()
    }

    androidx.compose.animation.AnimatedVisibility(
        visibleState = aparicion,
        enter = Animaciones.entrada(),
        exit = Animaciones.salida(),
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(Espacios.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)
        ) {
            // Buscador, orden y contador: primer ítem, se desplaza junto con la lista
            item(key = "filtros") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SubtituloPantalla("Toca un cliente para editarlo")
                    CampoBusqueda(texto = filtro.busqueda, etiqueta = "Buscar por nombre o teléfono", alCambiar = buscar)
                    FilaOrdenClientes(orden = filtro.orden, ordenar = ordenar)
                    BarraResultados(
                        cantidad = estado.clientesFiltrados.size,
                        singular = "cliente",
                        plural = "clientes",
                        filtrando = filtro.activo,
                        alLimpiar = { buscar("") },
                        textoLimpiar = "Limpiar búsqueda"
                    )
                }
            }

            // Indicador mientras llega la primera carga
            if (estado.cargando && estado.clientes.isEmpty()) {
                item(key = "cargando") {
                    IndicadorCarga(
                        mensaje = estado.mensaje,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                            .animateItem(fadeInSpec = Animaciones.fadeFila(), fadeOutSpec = Animaciones.fadeFila())
                    )
                }
            }

            // Sin clientes, o ninguno coincide: el mensaje queda justo debajo de la búsqueda
            if (sinResultados) {
                item(key = "vacio") {
                    val modificador = Modifier.animateItem(
                        fadeInSpec = Animaciones.fadeFila(),
                        fadeOutSpec = Animaciones.fadeFila()
                    )
                    if (estado.clientes.isEmpty()) {
                        MensajeListaVacia(
                            titulo = "Todavía no hay clientes",
                            detalle = "Agrega el primero con el botón de abajo.",
                            modifier = modificador
                        )
                    } else {
                        MensajeListaVacia(
                            titulo = "Ningún cliente coincide",
                            detalle = "Revisa el nombre o el teléfono escrito.",
                            textoBoton = "Limpiar búsqueda",
                            alPresionar = { buscar("") },
                            modifier = modificador
                        )
                    }
                }
            }

            // Clave = id: al agregar, eliminar o filtrar, solo esa tarjeta aparece o se desvanece
            items(estado.clientesFiltrados, key = { it.cliente.id }) { (cliente, pedidos) ->
                TarjetaCliente(
                    cliente = cliente,
                    pedidos = pedidos,
                    alTocar = { editarCliente(cliente.id) },
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = Animaciones.fadeFila(),
                            fadeOutSpec = Animaciones.fadeFila()
                        )
                        .testTag(tagCliente(cliente.id))
                )
            }

            // Botones al final del contenido (no fijos abajo): siempre se puede llegar a ellos
            item(key = "botones") {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)
                ) {
                    BotonPrincipal(texto = "Agregar cliente", alPresionar = agregarCliente)
                    BotonContorno(texto = "Volver", alPresionar = volver)
                }
            }
        }
    }
}

// Inicial en un círculo, nombre, teléfono, dirección, cantidad de pedidos y preferencias (si tiene)
@Composable
private fun TarjetaCliente(cliente: Cliente, pedidos: Int, alTocar: () -> Unit, modifier: Modifier = Modifier) {
    TarjetaPizzeria(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "Editar a ${cliente.nombre}", role = Role.Button, onClick = alTocar)
                .padding(Espacios.tarjeta),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Espacios.tarjeta)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = cliente.nombre.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = cliente.nombre, style = MaterialTheme.typography.titleMedium)
                TextoSecundario(cliente.contacto)
                TextoSecundario(cliente.direccion)
                TextoSecundario(textoCantidad(pedidos, "pedido", "pedidos"))
                if (cliente.preferencias.isNotBlank()) {
                    Text(
                        text = "Prefiere: ${cliente.preferencias}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TextoSecundario(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
