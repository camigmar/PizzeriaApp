package com.example.pizzeriaapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.logica.MAX_UNIDADES_PEDIDO
import com.example.pizzeriaapp.modelo.Categoria
import com.example.pizzeriaapp.modelo.INGREDIENTES_EXTRA
import com.example.pizzeriaapp.modelo.PRECIO_INGREDIENTE_EXTRA
import com.example.pizzeriaapp.modelo.PreferenciaEntrega
import com.example.pizzeriaapp.modelo.Producto
import com.example.pizzeriaapp.modelo.TamanoPizza
import com.example.pizzeriaapp.util.formatearMonto

// Formulario de pedido: datos del cliente, productos con su cantidad, opciones y total en vivo
// Sirve para crear un pedido y para editar uno (formulario.esEdicion): al editar, el cliente
// se muestra pero no se cambia aquí (se edita en Clientes)
// Solo muestra el formulario y avisa cada evento; las reglas están en FormularioPedido
@Composable
fun PantallaNuevoPedido(
    formulario: FormularioPedido,
    estado: EstadoPizzeria,
    cargarProductos: () -> Unit,
    cambiarCampo: (CampoCliente, String) -> Unit,
    salirDeCampo: (CampoCliente) -> Unit,
    cambiarNotas: (String) -> Unit,
    sumar: (Producto) -> Unit,
    restar: (Producto) -> Unit,
    confirmar: () -> Unit,
    modifier: Modifier = Modifier,
    cambiarTamano: (TamanoPizza) -> Unit = {},
    alternarExtra: (String) -> Unit = {},
    cambiarEntrega: (PreferenciaEntrega) -> Unit = {}
) {
    LaunchedEffect(Unit) { cargarProductos() }

    val foco = LocalFocusManager.current

    // imePadding: con el teclado abierto el contenido se achica y se puede desplazar hasta el final
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Espacios.pantalla),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
    ) {
        Etiqueta("CLIENTE")

        val editando = formulario.editando
        if (editando != null) {
            ClienteDelPedido(editando.cliente.nombre, editando.cliente.contacto, editando.cliente.direccion)
        } else {
            CamposCliente(formulario, cambiarCampo, salirDeCampo)
        }

        Etiqueta("PRODUCTOS")
        SeccionProductos(formulario, estado, sumar, restar)

        Etiqueta("TAMAÑO DE LAS PIZZAS")
        FilaOpciones {
            TamanoPizza.entries.forEach { tamano ->
                val recargo = if (tamano.recargo > 0) " (+${formatearMonto(tamano.recargo)} c/u)" else ""
                FilterChip(
                    selected = formulario.tamano == tamano,
                    onClick = { cambiarTamano(tamano) },
                    label = { Text(tamano.texto + recargo) }
                )
            }
        }

        Etiqueta("INGREDIENTES EXTRA (+${formatearMonto(PRECIO_INGREDIENTE_EXTRA)} POR PIZZA)")
        FilaOpciones {
            INGREDIENTES_EXTRA.forEach { ingrediente ->
                FilterChip(
                    selected = ingrediente in formulario.extras,
                    onClick = { alternarExtra(ingrediente) },
                    label = { Text(ingrediente.replaceFirstChar { it.uppercase() }) }
                )
            }
        }

        Etiqueta("ENTREGA")
        FilaOpciones {
            PreferenciaEntrega.entries.forEach { entrega ->
                FilterChip(
                    selected = formulario.entrega == entrega,
                    onClick = { cambiarEntrega(entrega) },
                    label = { Text(entrega.texto) }
                )
            }
        }

        // Notas: opcionales, sin validación; "Hecho" cierra el teclado
        OutlinedTextField(
            value = formulario.notas,
            onValueChange = cambiarNotas,
            label = { Text("Notas (opcional)") },
            supportingText = { Text("Por ejemplo: sin cebolla, tocar el timbre") },
            minLines = 2,
            maxLines = 4,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { foco.clearFocus() }),
            modifier = Modifier.fillMaxWidth()
        )

        // Total en vivo con los cálculos de Pedido
        formulario.totales?.let { BloqueTotales(it) }

        BotonPrincipal(
            texto = if (formulario.esEdicion) "Guardar cambios" else "Confirmar pedido",
            alPresionar = confirmar,
            habilitado = formulario.puedeConfirmar
        )
    }
}

// Campos del cliente para un pedido nuevo
@Composable
private fun CamposCliente(
    formulario: FormularioPedido,
    cambiarCampo: (CampoCliente, String) -> Unit,
    salirDeCampo: (CampoCliente) -> Unit
) {
    CampoTexto(
        etiqueta = "Nombre",
        campo = CampoCliente.NOMBRE,
        formulario = formulario,
        cambiarCampo = cambiarCampo,
        salirDeCampo = salirDeCampo,
        teclado = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next
        )
    )
    CampoTexto(
        etiqueta = "Correo",
        campo = CampoCliente.CORREO,
        formulario = formulario,
        cambiarCampo = cambiarCampo,
        salirDeCampo = salirDeCampo,
        teclado = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
    )
    CampoTexto(
        etiqueta = "Teléfono",
        campo = CampoCliente.TELEFONO,
        formulario = formulario,
        cambiarCampo = cambiarCampo,
        salirDeCampo = salirDeCampo,
        teclado = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next)
    )
    CampoTexto(
        etiqueta = "Dirección",
        campo = CampoCliente.DIRECCION,
        formulario = formulario,
        cambiarCampo = cambiarCampo,
        salirDeCampo = salirDeCampo,
        teclado = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Next
        )
    )
}

// Al editar: el cliente solo se muestra (sus datos se cambian en Clientes)
@Composable
private fun ClienteDelPedido(nombre: String, telefono: String, direccion: String) {
    TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Espacios.tarjeta), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = nombre, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "$telefono · $direccion",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Para cambiar sus datos, edítalo en Clientes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// Chips en varias filas si no caben en una
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilaOpciones(contenido: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        contenido()
    }
}

// Etiqueta en mayúsculas sobre cada sección, como "HOY" en Inicio
@Composable
private fun Etiqueta(texto: String) {
    Text(
        text = texto,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp)
    )
}

// Campo de un dato del cliente con su error debajo (solo si ya se tocó)
@Composable
private fun CampoTexto(
    etiqueta: String,
    campo: CampoCliente,
    formulario: FormularioPedido,
    cambiarCampo: (CampoCliente, String) -> Unit,
    salirDeCampo: (CampoCliente) -> Unit,
    teclado: KeyboardOptions
) {
    val error = formulario.errorVisible(campo)

    // Al aparecer el campo, onFocusChanged avisa "sin foco" aunque nadie lo haya tocado:
    // por eso solo se avisa la salida si antes tuvo el foco
    var tuvoFoco by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = formulario.valor(campo),
        onValueChange = { cambiarCampo(campo, it) },
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = teclado,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { estadoFoco ->
                if (estadoFoco.isFocused) {
                    tuvoFoco = true
                } else if (tuvoFoco) {
                    salirDeCampo(campo)
                }
            }
    )
}

// Pizzas y bebidas con sus botones − y +; indicador mientras llegan del repositorio
@Composable
private fun SeccionProductos(
    formulario: FormularioPedido,
    estado: EstadoPizzeria,
    sumar: (Producto) -> Unit,
    restar: (Producto) -> Unit
) {
    if (estado.productos.isEmpty()) {
        if (estado.cargando) {
            TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
                IndicadorCarga(
                    mensaje = estado.mensaje,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Espacios.tarjeta + 8.dp)
                )
            }
        }
        return
    }

    TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            val pizzas = estado.productos.filter { it.categoria == Categoria.PIZZA }
            val bebidas = estado.productos.filter { it.categoria == Categoria.BEBIDA }
            (pizzas + bebidas).forEachIndexed { indice, producto ->
                if (indice > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = Espacios.tarjeta)
                    )
                }
                FilaProducto(
                    producto = producto,
                    cantidad = formulario.cantidad(producto),
                    puedeSumar = formulario.puedeAgregarMas,
                    alSumar = { sumar(producto) },
                    alRestar = { restar(producto) }
                )
            }
        }
    }

    // Aviso del tope, en vez de un botón + que no responde sin explicación
    val texto = if (formulario.puedeAgregarMas) {
        "${formulario.totalUnidades} de $MAX_UNIDADES_PEDIDO unidades"
    } else {
        "Llegaste al tope de $MAX_UNIDADES_PEDIDO unidades por pedido"
    }
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyMedium,
        color = if (formulario.puedeAgregarMas) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.primary
    )
}

// Nombre y precio a la izquierda; −, cantidad y + a la derecha
@Composable
private fun FilaProducto(
    producto: Producto,
    cantidad: Int,
    puedeSumar: Boolean,
    alSumar: () -> Unit,
    alRestar: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Espacios.tarjeta, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = producto.nombre, style = MaterialTheme.typography.titleMedium)
            Text(
                text = formatearMonto(producto.precio),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FilledTonalIconButton(
            onClick = alRestar,
            enabled = cantidad > 0,
            modifier = Modifier
                .size(40.dp)
                .semantics { contentDescription = "Quitar ${producto.nombre}" }
        ) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            text = cantidad.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = if (cantidad > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 28.dp)
        )
        FilledTonalIconButton(
            onClick = alSumar,
            enabled = puedeSumar,
            modifier = Modifier
                .size(40.dp)
                .semantics { contentDescription = "Agregar ${producto.nombre}" }
        ) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}

// Subtotal, descuento e impuesto, y el total destacado en la zona café oscuro
// (también lo usa el detalle del pedido)
@Composable
fun BloqueTotales(totales: TotalesPedido) {
    TarjetaPizzeria(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Espacios.tarjeta),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilaMonto("Subtotal", formatearMonto(totales.subtotal))
            // El descuento se resta: se muestra con signo menos solo si hay descuento
            FilaMonto(
                "Descuento",
                if (totales.descuento > 0) "− ${formatearMonto(totales.descuento)}" else formatearMonto(0.0)
            )
            FilaMonto("Impuesto (19%)", formatearMonto(totales.impuesto))

            // Total en la zona de énfasis café oscuro, como "ÚLTIMO CLIENTE" en Inicio
            Row(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.tertiary, MaterialTheme.shapes.small)
                    .padding(horizontal = Espacios.tarjeta, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TOTAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onTertiary.copy(alpha = 0.75f),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatearMonto(totales.total),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onTertiary
                )
            }
        }
    }
}

// Una línea con etiqueta a la izquierda y monto a la derecha
@Composable
private fun FilaMonto(etiqueta: String, monto: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(text = monto, style = MaterialTheme.typography.bodyLarge)
    }
}
