package com.example.pizzeriaapp.ui

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.modelo.Categoria
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.util.formatearMonto

// Productos de la carta (pizzas y bebidas) con su precio
// Se piden al repositorio a través del ViewModel, igual que pedidos y clientes
@Composable
fun PantallaProductos(
    estado: EstadoPizzeria,
    cargarProductos: () -> Unit,
    volver: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Parte oculta y al abrir la pantalla pasa a visible: la lista aparece con Fade In
    val aparicion = remember { MutableTransitionState(false) }

    // Al abrir la pantalla: se muestra la lista y se piden los productos
    LaunchedEffect(Unit) {
        aparicion.targetState = true
        cargarProductos()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(Espacios.pantalla),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
    ) {
        SubtituloPantalla("Carta y bebidas")

        // weight(1f) deja este espacio entre el subtítulo y el botón;
        // el indicador y la lista comparten el lugar para que no salte al cambiar
        Box(modifier = Modifier.weight(1f)) {
            // Indicador solo si es la primera carga de la app (después salen de la caché)
            // Va primero en el Box para quedar DETRÁS de la lista
            // Dentro de un Box se usa la versión general de AnimatedVisibility
            // (la de ColumnScope no se puede llamar aquí)
            androidx.compose.animation.AnimatedVisibility(
                visible = estado.cargando && estado.productos.isEmpty(),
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
                    // Sin productos todavía no se muestran las etiquetas de sección
                    if (estado.productos.isNotEmpty()) {
                        seccionProductos("PIZZAS", estado.productos.filter { it.categoria == Categoria.PIZZA })
                        seccionProductos("BEBIDAS", estado.productos.filter { it.categoria == Categoria.BEBIDA })
                    }
                }
            }
        }

        BotonContorno(texto = "Volver", alPresionar = volver)
    }
}

// Etiqueta de la sección y una tarjeta por producto
private fun LazyListScope.seccionProductos(titulo: String, productos: List<Producto>) {
    item {
        Text(
            text = titulo,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
    items(productos) { producto ->
        TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
            // Nombre a la izquierda, precio destacado a la derecha
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Espacios.tarjeta),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = producto.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatearMonto(producto.precio),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
