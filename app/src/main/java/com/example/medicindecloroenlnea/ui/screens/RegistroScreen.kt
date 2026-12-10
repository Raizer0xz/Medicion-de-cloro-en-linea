package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.medicindecloroenlnea.BuildConfig
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.ui.components.CampoValidado
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel

@Composable
fun RegistroScreen(
    usuarioViewModel: UsuarioViewModel,
    onRegistroExitoso: () -> Unit,
    onIniciarSesion: () -> Unit
) {
    val usuario by usuarioViewModel.uiState.collectAsState()
    val errores by usuarioViewModel.errores.collectAsState()
    val granjasRegistro by usuarioViewModel.granjasRegistro.collectAsState()
    var errorRegistro by remember { mutableStateOf<String?>(null) }
    var registrando by remember { mutableStateOf(false) }
    val demo = BuildConfig.CLORO_DEMO_LOCAL
    LaunchedEffect(usuarioViewModel) { usuarioViewModel.cargarGranjasRegistro() }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Registro de usuario",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Usa datos ficticios para esta demostración.",
                style = MaterialTheme.typography.bodyMedium
            )

            CampoValidado(
                value = usuario.nombre,
                onValueChange = usuarioViewModel::actualizarNombre,
                label = "Nombre",
                leadingIcon = Icons.Default.Person,
                errorMessage = errores.nombre,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )
            CampoValidado(
                value = usuario.correo,
                onValueChange = usuarioViewModel::actualizarCorreo,
                label = "Correo electrónico",
                leadingIcon = Icons.Default.Email,
                errorMessage = errores.correo,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )
            )
            CampoValidado(
                value = usuario.clave,
                onValueChange = usuarioViewModel::actualizarClave,
                label = "Contraseña",
                leadingIcon = Icons.Default.Lock,
                errorMessage = errores.clave,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )
            )
            CampoValidado(
                value = usuario.direccion,
                onValueChange = usuarioViewModel::actualizarDireccion,
                label = "Dirección",
                leadingIcon = Icons.Default.LocationOn,
                errorMessage = errores.direccion,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
            )

            Text("Rol", style = MaterialTheme.typography.titleMedium)
            val roles = if (demo) RolUsuario.entries.filter { it != RolUsuario.AUDITOR }
                else listOf(RolUsuario.OPERARIO, RolUsuario.AUDITOR)
            roles.forEach { rol ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = usuario.rol == rol,
                        onClick = { usuarioViewModel.actualizarRol(rol) }
                    )
                    Text(
                        text = when (rol) {
                            RolUsuario.OPERARIO -> "Operario"
                            RolUsuario.SUPERVISOR -> "Supervisor"
                            RolUsuario.JEFATURA -> "Jefatura"
                            RolUsuario.AUDITOR -> "Auditor"
                        }
                    )
                }
            }
            Text("Granjas asignadas", style = MaterialTheme.typography.titleMedium)
            if (granjasRegistro.cargando) Text("Cargando granjas…")
            granjasRegistro.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = usuarioViewModel::cargarGranjasRegistro) { Text("Reintentar") }
            }
            val granjas = if (demo) listOf(
                Granja(1, "Granja Los Aromos"),
                Granja(2, "Granja El Roble"),
                Granja(3, "Granja Santa Rosa")
            ) else granjasRegistro.granjas
            granjas.forEach { (id, name) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = id in usuario.granjasIds,
                        onCheckedChange = { usuarioViewModel.alternarGranja(id) }
                    )
                    Text(name)
                }
            }
            errores.granjas?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = usuario.aceptaTerminos,
                    onCheckedChange = usuarioViewModel::actualizarAceptaTerminos
                )
                Text(
                    text = "Acepto los términos de esta demostración.",
                    modifier = Modifier.clickable {
                        usuarioViewModel.actualizarAceptaTerminos(!usuario.aceptaTerminos)
                    }
                )
            }
            errores.aceptaTerminos?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            errorRegistro?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    if (usuarioViewModel.validarFormulario()) {
                        registrando = true
                        usuarioViewModel.registrarUsuario { registrado, error ->
                            registrando = false
                            if (registrado) {
                                errorRegistro = null
                                onRegistroExitoso()
                            } else {
                                errorRegistro = error ?: "Ya existe una cuenta con ese correo."
                            }
                        }
                    }
                },
                enabled = !registrando && granjas.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (registrando) "Creando cuenta…" else "Continuar")
            }
            TextButton(
                onClick = onIniciarSesion,
                enabled = !registrando,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("¿Ya tienes cuenta? Iniciar sesión")
            }
        }
    }
}
