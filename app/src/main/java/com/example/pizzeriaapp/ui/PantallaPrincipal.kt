package com.example.pizzeriaapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pizzeriaapp.R
import com.example.pizzeriaapp.data.ResumenGeneral
import com.example.pizzeriaapp.logica.textoUltimaSincronizacion
import com.example.pizzeriaapp.ui.theme.Crema
import com.example.pizzeriaapp.ui.theme.LilitaOne
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

// Resumen general de la pizzería con accesos a pedidos, clientes, repartidores y actividad
@Composable
fun PantallaPrincipal(
    estado: EstadoPizzeria,
    cargarResumen: () -> Unit,
    verPedidos: () -> Unit,
    nuevoPedido: () -> Unit,
    verClientes: () -> Unit,
    verRepartidores: () -> Unit,
    verActividad: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Parte oculto (false) y al abrir la pantalla pasa a visible (true): eso dispara el Fade In
    val aparicion = remember { MutableTransitionState(false) }

    // Al abrir la pantalla: se muestra el contenido y se pide el resumen
    LaunchedEffect(Unit) {
        aparicion.targetState = true
        cargarResumen()
    }

    AnimatedVisibility(
        visibleState = aparicion,
        enter = Animaciones.entrada(),
        exit = Animaciones.salida(),
        modifier = modifier
    ) {
        // En pantallas bajas el contenido se puede desplazar; en las normales ocupa al menos
        // todo el alto (heightIn), así el Spacer con weight sigue dejando los botones abajo
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(Espacios.pantalla),
                verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
            ) {
                // Está dentro del mismo AnimatedVisibility: aparece con el Fade In de la pantalla
                EncabezadoDestacado()

                // Qué permite hacer la aplicación, en pocas palabras
                Text(
                    text = "Gestiona los pedidos del día, consulta a tus clientes y organiza los repartos, todo desde un mismo lugar.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Etiqueta "HOY" pegada a las tarjetas de totales
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "HOY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ContenedorResumen(estado)

                    // Línea discreta con la hora de la última sincronización por Wi-Fi
                    Text(
                        text = textoUltimaSincronizacion(estado.ultimaSincronizacion),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Empuja los botones hacia abajo de la pantalla
                Spacer(modifier = Modifier.weight(1f))

                BotonPrincipal(texto = "Nuevo pedido", alPresionar = nuevoPedido)
                BotonPrincipal(texto = "Ver pedidos", alPresionar = verPedidos)
                BotonPrincipal(texto = "Ver clientes", alPresionar = verClientes)
                BotonPrincipal(texto = "Ver repartidores", alPresionar = verRepartidores)
                BotonContorno(texto = "Ver actividad", alPresionar = verActividad)
            }
        }
    }
}

// Encabezado rojo tomate con el lema y círculos decorativos tipo pepperoni
@Composable
private fun EncabezadoDestacado() {
    val forma = MaterialTheme.shapes.extraLarge
    val rojo = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 200.dp) // mínimo, no fijo: si el texto necesita más, crece
            .clip(forma)            // los círculos quedan cortados por las esquinas redondeadas
            .background(rojo)
    ) {
        // Decoración dibujada con Canvas (sin imágenes): círculos semitransparentes,
        // más claros y más oscuros que el rojo, en la esquina superior derecha
        Canvas(modifier = Modifier.matchParentSize()) {
            val claro = Color.White.copy(alpha = 0.12f)
            val oscuro = Color.Black.copy(alpha = 0.10f)
            val ancho = size.width

            // Uno grande cortado por la esquina
            drawCircle(color = claro, radius = 92.dp.toPx(), center = Offset(ancho - 16.dp.toPx(), 4.dp.toPx()))
            // Otro grande más oscuro, asomando por el borde derecho
            drawCircle(color = oscuro, radius = 56.dp.toPx(), center = Offset(ancho + 8.dp.toPx(), 130.dp.toPx()))
            // Dos pequeños sueltos, como trozos de pepperoni
            drawCircle(color = claro, radius = 22.dp.toPx(), center = Offset(ancho - 118.dp.toPx(), 112.dp.toPx()))
            drawCircle(color = oscuro, radius = 12.dp.toPx(), center = Offset(ancho - 150.dp.toPx(), 40.dp.toPx()))
        }

        // Logo y textos abajo a la izquierda, en crema
        // El logo va dentro de la misma Column: si el texto crece, el encabezado crece con él
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Espacios.pantalla + 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Logo propio (res/drawable/logo_pizzeria.xml): porción de pizza sobre un círculo crema
            Image(
                painter = painterResource(R.drawable.logo_pizzeria),
                contentDescription = "Logo de la pizzería",
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .size(64.dp)
            )
            Text(
                text = "La mejor pizzería de la ciudad",
                fontFamily = LilitaOne,
                fontSize = 40.sp,
                lineHeight = 44.sp,
                color = Crema
            )
            Text(
                text = "Tus pedidos y clientes de hoy",
                style = MaterialTheme.typography.bodyLarge,
                color = Crema.copy(alpha = 0.85f)
            )
        }
    }
}

// El indicador y los datos ocupan el mismo lugar,
// así uno se desvanece mientras el otro aparece sin que la pantalla salte
@Composable
private fun ContenedorResumen(estado: EstadoPizzeria) {
    Box(modifier = Modifier.fillMaxWidth()) {
        // Indicador mientras se genera el resumen; se va rápido cuando llega
        // (si ya hay un resumen en pantalla no se muestra, para no taparlo)
        // Va antes que el resumen en el Box, así queda DETRÁS: mientras se desvanece
        // no lo tapa, y como es más bajo que el resumen no agranda el contenedor
        // Dentro de un Box se usa la versión general de AnimatedVisibility
        // (la de ColumnScope no se puede llamar aquí)
        androidx.compose.animation.AnimatedVisibility(
            visible = estado.cargando && estado.resumen == null,
            enter = Animaciones.entrada(),
            exit = Animaciones.salidaRapida()
        ) {
            TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
                IndicadorCarga(
                    mensaje = estado.mensaje,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Espacios.tarjeta + 8.dp)
                )
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = estado.resumen != null,
            enter = Animaciones.entrada(),
            exit = Animaciones.salida()
        ) {
            // Se revisa de nuevo por si el resumen desaparece durante el Fade Out
            val resumen = estado.resumen ?: return@AnimatedVisibility
            BloqueResumen(resumen)
        }
    }
}

// Los dos totales lado a lado con números grandes y, debajo, el último cliente
@Composable
private fun BloqueResumen(resumen: ResumenGeneral) {
    Column(verticalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas)) {
            TarjetaTotal(etiqueta = "CLIENTES", valor = resumen.totalClientes, modifier = Modifier.weight(1f))
            TarjetaTotal(etiqueta = "PEDIDOS", valor = resumen.totalPedidos, modifier = Modifier.weight(1f))
        }

        // Zona de énfasis en café oscuro, con la misma forma que las tarjetas
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.tertiary, MaterialTheme.shapes.medium)
                .padding(Espacios.tarjeta + 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "ÚLTIMO CLIENTE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onTertiary.copy(alpha = 0.75f)
            )
            Text(
                text = resumen.ultimoCliente,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onTertiary
            )
        }
    }
}

// Tarjeta con una etiqueta pequeña y un número grande en rojo tomate
@Composable
private fun TarjetaTotal(etiqueta: String, valor: Int, modifier: Modifier = Modifier) {
    TarjetaPizzeria(modifier = modifier) {
        Column(modifier = Modifier.padding(Espacios.tarjeta + 4.dp)) {
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valor.toString(),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFF8F0)
@Composable
fun PantallaPrincipalPreview() {
    PizzeriaAppTheme {
        PantallaPrincipal(
            estado = EstadoPizzeria(resumen = ResumenGeneral(5, 5, "Valentina Díaz")),
            cargarResumen = {},
            verPedidos = {},
            nuevoPedido = {},
            verClientes = {},
            verRepartidores = {}
        )
    }
}
