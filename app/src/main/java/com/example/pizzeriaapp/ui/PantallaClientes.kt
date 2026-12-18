package com.example.pizzeriaapp.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.modelo.Cliente

// Etiqueta de cada tarjeta para las pruebas instrumentadas (no se ve en pantalla)
fun tagCliente(id: Long): String = "cliente_$id"

// Lista de los clientes registrados; tocar uno abre su ficha para editarlo o eliminarlo
@Composable
fun PantallaClientes(
    estado: EstadoPizzeria,
    cargarClientes: () -> Unit,
    agregarCliente: () -> Unit,
    editarCliente: (Long) -> Unit,
    volver: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Parte oculta y al abrir la pantalla pasa a visible: la lista aparece con Fade In
    val aparicion = remember { MutableTransitionState(false) }

    // Al abrir la pantalla: se muestra la lista y se piden los clientes
    LaunchedEffect(Unit) {
        aparicion.targetState = true
        cargarClientes()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Espacios.pantalla),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
    ) {
        SubtituloPantalla("Toca un cliente para editarlo")

        // weight(1f) deja este espacio entre el subtítulo y los botones;
        // el indicador y la lista comparten el lugar para que no salte al cambiar
        Box(modifier = Modifier.weight(1f)) {
            // Indicador mientras se cargan los clientes; se va rápido cuando llegan
            // Va primero en el Box para quedar DETRÁS de la lista
            // Dentro de un Box se usa la versión general de AnimatedVisibility
            // (la de ColumnScope no se puede llamar aquí)
            androidx.compose.animation.AnimatedVisibility(
                visible = estado.cargando && estado.clientes.isEmpty(),
                enter = Animaciones.entrada(),
                exit = Animaciones.salidaRapida(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                IndicadorCarga(mensaje = estado.mensaje)
            }

            // Sin clientes (y sin carga): un mensaje en vez de una lista vacía
            androidx.compose.animation.AnimatedVisibility(
                visible = estado.datosListos && !estado.cargando && estado.clientes.isEmpty(),
                enter = Animaciones.entrada(),
                exit = Animaciones.salidaRapida(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                SubtituloPantalla("Todavía no hay clientes. Agrega el primero.")
            }

            androidx.compose.animation.AnimatedVisibility(
                visibleState = aparicion,
                enter = Animaciones.entrada(),
                exit = Animaciones.salida()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)
                ) {
                    // Clave = id: al agregar o eliminar, solo esa tarjeta aparece o se desvanece
                    items(estado.clientes, key = { it.id }) { cliente ->
                        TarjetaCliente(
                            cliente = cliente,
                            alTocar = { editarCliente(cliente.id) },
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = Animaciones.fadeFila(),
                                    fadeOutSpec = Animaciones.fadeFila()
                                )
                                .testTag(tagCliente(cliente.id))
                        )
                    }
                }
            }
        }

        BotonPrincipal(texto = "Agregar cliente", alPresionar = agregarCliente)
        BotonContorno(texto = "Volver", alPresionar = volver)
    }
}

// Inicial en un círculo, nombre, teléfono, dirección y preferencias (si tiene)
@Composable
private fun TarjetaCliente(cliente: Cliente, alTocar: () -> Unit, modifier: Modifier = Modifier) {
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
