package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.medicindecloroenlnea.ui.components.CampoValidado
import com.example.medicindecloroenlnea.domain.model.ValidacionFormulario
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel

@Composable
fun InicioSesionScreen(
    usuarioViewModel: UsuarioViewModel,
    onInicioExitoso: () -> Unit,
    onCrearCuenta: () -> Unit
) {
    var correo by rememberSaveable { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var errorCorreo by rememberSaveable { mutableStateOf<String?>(null) }
    var errorClave by rememberSaveable { mutableStateOf<String?>(null) }
    var errorOperacion by rememberSaveable { mutableStateOf<String?>(null) }
    var iniciandoSesion by remember { mutableStateOf(false) }
    var modoDemostracion by rememberSaveable { mutableStateOf(false) }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(28.dp))
            ) {
                Image(
                    painter = painterResource(com.example.medicindecloroenlnea.R.drawable.aqua_farm_monitoring),
                    contentDescription = "Técnico midiendo la calidad del agua en una granja",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xE60B2942), Color(0x120B2942))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(androidx.compose.ui.Alignment.BottomStart)
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("AQUA · CONTROL DE CALIDAD", style = MaterialTheme.typography.labelMedium, color = Color.White)
                    Text("Medición de cloro\nen línea", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text("Datos claros para cada punto de agua.", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
            }
            Text(
                text = "Inicia sesión con tu cuenta de medición de cloro.",
                style = MaterialTheme.typography.bodyMedium
            )
            CampoValidado(
                value = correo,
                onValueChange = {
                    correo = it
                    errorCorreo = null
                    errorClave = null
                    errorOperacion = null
                },
                label = "Correo electrónico",
                leadingIcon = Icons.Default.Email,
                errorMessage = errorCorreo,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )
            CampoValidado(
                value = clave,
                onValueChange = {
                    clave = it
                    errorCorreo = null
                    errorClave = null
                    errorOperacion = null
                },
                label = "Contraseña",
                leadingIcon = Icons.Default.Lock,
                errorMessage = errorClave,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                )
            )
            Row(
                modifier = Modifier.toggleable(modoDemostracion, role = Role.Checkbox) { modoDemostracion = it },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = modoDemostracion, onCheckedChange = null)
                Text("Usar modo de demostración local (sin servidor)")
            }
            Button(
                onClick = {
                    val correoValido = ValidacionFormulario.validarCorreo(correo)
                    val claveValida = ValidacionFormulario.validarClave(clave)
                    errorCorreo = if (correoValido) {
                        null
                    } else {
                        ValidacionFormulario.MENSAJE_CORREO_INVALIDO
                    }
                    errorClave = if (claveValida) {
                        null
                    } else {
                        ValidacionFormulario.MENSAJE_CLAVE_VACIA
                    }
                    if (correoValido && claveValida && !iniciandoSesion) {
                        iniciandoSesion = true
                        usuarioViewModel.iniciarSesion(correo, clave, modoDemostracion) { autenticado, error ->
                            iniciandoSesion = false
                            if (autenticado) {
                                errorCorreo = null
                                errorClave = null
                                errorOperacion = null
                                onInicioExitoso()
                            } else if (error != null) {
                                errorOperacion = error
                            } else {
                                val errorCredenciales =
                                    "Correo o contraseña incorrectos. Revisa ambos campos."
                                errorCorreo = errorCredenciales
                                errorClave = errorCredenciales
                            }
                        }
                    }
                },
                enabled = !iniciandoSesion,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (iniciandoSesion) {
                    CircularProgressIndicator()
                } else {
                    Text("Iniciar sesión")
                }
            }
            errorOperacion?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            CuentaServidor(correo)
            TextButton(
                onClick = onCrearCuenta,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Crear cuenta")
            }
        }
    }
}
