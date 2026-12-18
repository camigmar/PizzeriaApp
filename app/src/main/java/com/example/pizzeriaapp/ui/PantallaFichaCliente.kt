package com.example.pizzeriaapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType

// Ficha para agregar un cliente o editar uno existente (con la opción de eliminarlo)
// Solo muestra y avisa; las reglas están en FormularioCliente y en el repositorio
@Composable
fun PantallaFichaCliente(
    formulario: FormularioCliente,
    cambiarCampo: (CampoFicha, String) -> Unit,
    salirDeCampo: (CampoFicha) -> Unit,
    guardar: () -> Unit,
    eliminar: () -> Unit,
    cancelar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val aparicion = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { aparicion.targetState = true }

    // Diálogo de confirmación antes de eliminar; rememberSaveable lo mantiene al girar
    var confirmarEliminar by rememberSaveable { mutableStateOf(false) }

    AnimatedVisibility(
        visibleState = aparicion,
        enter = Animaciones.entrada(),
        exit = Animaciones.salida(),
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Espacios.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
        ) {
            SubtituloPantalla(
                if (formulario.esEdicion) "Cambia los datos y guarda" else "Datos del cliente nuevo"
            )

            CampoFichaTexto(
                "Nombre", CampoFicha.NOMBRE, formulario, cambiarCampo, salirDeCampo,
                KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
            )
            CampoFichaTexto(
                "Teléfono", CampoFicha.TELEFONO, formulario, cambiarCampo, salirDeCampo,
                KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                ayuda = "Ejemplo: 912345678 o +56 9 1234 5678"
            )
            CampoFichaTexto(
                "Dirección", CampoFicha.DIRECCION, formulario, cambiarCampo, salirDeCampo,
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
            )
            CampoFichaTexto(
                "Correo (opcional)", CampoFicha.CORREO, formulario, cambiarCampo, salirDeCampo,
                KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next)
            )
            CampoFichaTexto(
                "Preferencias de compra (opcional)", CampoFicha.PREFERENCIAS, formulario, cambiarCampo, salirDeCampo,
                KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                ayuda = "Por ejemplo: masa delgada, sin cebolla, paga con tarjeta",
                unaLinea = false
            )

            BotonPrincipal(
                texto = if (formulario.esEdicion) "Guardar cambios" else "Agregar cliente",
                alPresionar = guardar,
                habilitado = !formulario.enviado
            )
            BotonContorno(texto = "Cancelar", alPresionar = cancelar)

            if (formulario.esEdicion) {
                TextButton(
                    onClick = { confirmarEliminar = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Eliminar cliente", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmarEliminar) {
        DialogoConfirmacion(
            titulo = "¿Eliminar cliente?",
            texto = "Se eliminará a ${formulario.valor(CampoFicha.NOMBRE).trim()}. " +
                "Sus pedidos entregados o cancelados se conservan. Esta acción no se puede deshacer.",
            textoConfirmar = "Sí, eliminar",
            textoDescartar = "No",
            alConfirmar = {
                confirmarEliminar = false
                eliminar()
            },
            alDescartar = { confirmarEliminar = false }
        )
    }
}

// Campo con su error debajo (solo si ya se tocó); si no hay error muestra la ayuda
@Composable
private fun CampoFichaTexto(
    etiqueta: String,
    campo: CampoFicha,
    formulario: FormularioCliente,
    cambiarCampo: (CampoFicha, String) -> Unit,
    salirDeCampo: (CampoFicha) -> Unit,
    teclado: KeyboardOptions,
    ayuda: String? = null,
    unaLinea: Boolean = true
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
        supportingText = (error ?: ayuda)?.let { { Text(it) } },
        singleLine = unaLinea,
        minLines = if (unaLinea) 1 else 2,
        maxLines = if (unaLinea) 1 else 4,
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
