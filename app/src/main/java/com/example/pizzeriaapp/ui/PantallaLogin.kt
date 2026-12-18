package com.example.pizzeriaapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.R
import com.example.pizzeriaapp.ui.theme.VerdeProfundo
import com.example.pizzeriaapp.ui.theme.VerdeSuave

// Inicio de sesión: correo, contraseña con mostrar/ocultar y enlace a "Olvidé mi contraseña"
// Solo muestra el estado y avisa los eventos; las reglas están en AuthViewModel y Autenticacion
@Composable
fun PantallaLogin(
    estado: EstadoLogin,
    cambiarCorreo: (String) -> Unit,
    cambiarContrasena: (String) -> Unit,
    ingresar: () -> Unit,
    olvideContrasena: () -> Unit,
    modifier: Modifier = Modifier
) {
    val foco = LocalFocusManager.current
    val aparicion = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { aparicion.targetState = true }

    AnimatedVisibility(
        visibleState = aparicion,
        enter = Animaciones.entrada(),
        exit = Animaciones.salida(),
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Espacios.pantalla),
            verticalArrangement = Arrangement.spacedBy(Espacios.entreBloques),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(R.drawable.logo_pizzeria),
                contentDescription = null,
                modifier = Modifier.size(96.dp)
            )
            TituloPantalla("Bienvenido")
            SubtituloPantalla("Ingresa con tu cuenta de la pizzería")

            estado.aviso?.let { AvisoExito(it) }

            OutlinedTextField(
                value = estado.correo,
                onValueChange = cambiarCorreo,
                label = { Text("Correo") },
                isError = estado.errorCorreo != null,
                supportingText = estado.errorCorreo?.let { { Text(it) } },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { foco.moveFocus(FocusDirection.Down) }),
                modifier = Modifier.fillMaxWidth()
            )

            CampoContrasena(
                etiqueta = "Contraseña",
                valor = estado.contrasena,
                cambiar = cambiarContrasena,
                error = estado.errorContrasena,
                alTerminar = {
                    foco.clearFocus()
                    ingresar()
                }
            )

            // Mensaje general: bloqueo o credenciales inválidas (sin decir cuál de los dos falló)
            when {
                estado.segundosBloqueo > 0 -> MensajeError(
                    "Demasiados intentos fallidos. Intenta de nuevo en ${estado.segundosBloqueo} s."
                )
                estado.mensaje != null -> MensajeError(estado.mensaje)
            }

            BotonPrincipal(
                texto = if (estado.procesando) "Ingresando..." else "Ingresar",
                alPresionar = {
                    foco.clearFocus()
                    ingresar()
                },
                habilitado = estado.puedeIngresar
            )

            TextButton(onClick = olvideContrasena) {
                Text("¿Olvidaste tu contraseña?")
            }
        }
    }
}

// Campo de contraseña con el botón del ojo para mostrarla u ocultarla
// rememberSaveable: sigue igual al girar la pantalla
@Composable
fun CampoContrasena(
    etiqueta: String,
    valor: String,
    cambiar: (String) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    ayuda: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    alTerminar: () -> Unit = {}
) {
    val foco = LocalFocusManager.current
    var visible by rememberSaveable { mutableStateOf(false) }

    OutlinedTextField(
        value = valor,
        onValueChange = cambiar,
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = (error ?: ayuda)?.let { { Text(it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(
            onNext = { foco.moveFocus(FocusDirection.Down) },
            onDone = { alTerminar() }
        ),
        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    painter = painterResource(if (visible) R.drawable.ic_ocultar else R.drawable.ic_mostrar),
                    contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña"
                )
            }
        },
        modifier = modifier.fillMaxWidth()
    )
}

// Texto de error general, en el color de error del tema
@Composable
fun MensajeError(texto: String, modifier: Modifier = Modifier) {
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = modifier.fillMaxWidth()
    )
}

// Recuadro verde con un aviso positivo
@Composable
fun AvisoExito(texto: String, modifier: Modifier = Modifier) {
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyMedium,
        color = VerdeProfundo,
        modifier = modifier
            .fillMaxWidth()
            .background(VerdeSuave, MaterialTheme.shapes.small)
            .padding(Espacios.entreTarjetas)
    )
}
