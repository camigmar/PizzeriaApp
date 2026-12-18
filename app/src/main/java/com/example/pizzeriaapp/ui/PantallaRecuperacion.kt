package com.example.pizzeriaapp.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.pizzeriaapp.logica.LARGO_MINIMO_CONTRASENA

// "Olvidé mi contraseña" en tres pasos: correo → código → contraseña nueva
// Cada paso aparece con el mismo fade de Animaciones
@Composable
fun PantallaRecuperacion(
    estado: EstadoRecuperacion,
    cambiarCorreo: (String) -> Unit,
    solicitarCodigo: () -> Unit,
    cambiarCodigo: (String) -> Unit,
    verificarCodigo: () -> Unit,
    cambiarNueva: (String) -> Unit,
    cambiarConfirmacion: (String) -> Unit,
    guardarContrasena: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = estado.paso,
        transitionSpec = { Animaciones.entrada() togetherWith Animaciones.salida() },
        label = "pasoRecuperacion",
        modifier = modifier.fillMaxSize()
    ) { paso ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Espacios.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques)
        ) {
            when (paso) {
                PasoRecuperacion.CORREO -> PasoCorreo(estado, cambiarCorreo, solicitarCodigo)
                PasoRecuperacion.CODIGO -> PasoCodigo(estado, cambiarCodigo, verificarCodigo, solicitarCodigo)
                PasoRecuperacion.NUEVA -> PasoNueva(estado, cambiarNueva, cambiarConfirmacion, guardarContrasena)
            }
        }
    }
}

@Composable
private fun PasoCorreo(estado: EstadoRecuperacion, cambiarCorreo: (String) -> Unit, solicitarCodigo: () -> Unit) {
    val foco = LocalFocusManager.current
    TituloPantalla("Paso 1 de 3")
    SubtituloPantalla("Escribe el correo de tu cuenta y te enviaremos un código para crear una contraseña nueva.")

    OutlinedTextField(
        value = estado.correo,
        onValueChange = cambiarCorreo,
        label = { Text("Correo") },
        isError = estado.errorCorreo != null,
        supportingText = estado.errorCorreo?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = {
            foco.clearFocus()
            solicitarCodigo()
        }),
        modifier = Modifier.fillMaxWidth()
    )

    BotonPrincipal(
        texto = if (estado.procesando) "Enviando..." else "Enviar código",
        alPresionar = {
            foco.clearFocus()
            solicitarCodigo()
        },
        habilitado = !estado.procesando
    )
}

@Composable
private fun PasoCodigo(
    estado: EstadoRecuperacion,
    cambiarCodigo: (String) -> Unit,
    verificarCodigo: () -> Unit,
    solicitarCodigo: () -> Unit
) {
    val foco = LocalFocusManager.current
    TituloPantalla("Paso 2 de 3")
    estado.info?.let { SubtituloPantalla(it) }

    // Sin permiso de notificaciones el código se muestra aquí, para no quedar bloqueado
    estado.codigoDemo?.let { AvisoModoDemo(it) }

    OutlinedTextField(
        value = estado.codigo,
        onValueChange = cambiarCodigo,
        label = { Text("Código de 6 dígitos") },
        isError = estado.errorCodigo != null,
        supportingText = estado.errorCodigo?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            foco.clearFocus()
            verificarCodigo()
        }),
        modifier = Modifier.fillMaxWidth()
    )

    BotonPrincipal(
        texto = "Verificar código",
        alPresionar = {
            foco.clearFocus()
            verificarCodigo()
        }
    )

    TextButton(onClick = solicitarCodigo, enabled = !estado.procesando) {
        Text("Reenviar código")
    }
}

@Composable
private fun PasoNueva(
    estado: EstadoRecuperacion,
    cambiarNueva: (String) -> Unit,
    cambiarConfirmacion: (String) -> Unit,
    guardarContrasena: () -> Unit
) {
    val foco = LocalFocusManager.current
    TituloPantalla("Paso 3 de 3")
    SubtituloPantalla("Crea tu contraseña nueva.")

    CampoContrasena(
        etiqueta = "Contraseña nueva",
        valor = estado.nueva,
        cambiar = cambiarNueva,
        error = estado.errorNueva,
        ayuda = "Mínimo $LARGO_MINIMO_CONTRASENA caracteres, con letras y números",
        imeAction = ImeAction.Next
    )
    CampoContrasena(
        etiqueta = "Repite la contraseña",
        valor = estado.confirmacion,
        cambiar = cambiarConfirmacion,
        error = estado.errorConfirmacion,
        alTerminar = {
            foco.clearFocus()
            guardarContrasena()
        }
    )

    BotonPrincipal(
        texto = if (estado.procesando) "Guardando..." else "Guardar contraseña",
        alPresionar = {
            foco.clearFocus()
            guardarContrasena()
        },
        habilitado = !estado.procesando
    )
}

// Recuadro con el código cuando no se pudo enviar la notificación
@Composable
private fun AvisoModoDemo(codigo: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small)
            .padding(Espacios.tarjeta),
        verticalArrangement = Arrangement.spacedBy(Espacios.entreTarjetas / 2)
    ) {
        Text(
            text = "Modo demo: las notificaciones están desactivadas",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Text(
            text = "En una app real el código llegaría por correo o SMS. Tu código es:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
        Text(
            text = codigo,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}
