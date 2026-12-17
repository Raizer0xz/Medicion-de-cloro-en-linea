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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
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
    val granjasDisponibles by usuarioViewModel.granjasDisponibles.collectAsState(initial = emptyList())
    val errores by usuarioViewModel.errores.collectAsState()
    var errorRegistro by remember { mutableStateOf<String?>(null) }
    var modoDemostracion by remember { mutableStateOf(false) }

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

            Text("Rol de demostración", style = MaterialTheme.typography.titleMedium)
            RolUsuario.entries
                .filter { it == RolUsuario.OPERARIO || it == RolUsuario.AUDITOR }
                .forEach { rol ->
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
                                RolUsuario.AUDITOR -> "Auditor (solo lectura)"
                                RolUsuario.ADMINISTRADOR -> "Administrador"
                                RolUsuario.ADMINISTRADOR_PLATAFORMA -> "Administrador principal"
                            }
                        )
                    }
                }
            Text("Granjas asignadas", style = MaterialTheme.typography.titleMedium)
            granjasDisponibles.forEach { granja ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = granja.id in usuario.granjasIds,
                        onCheckedChange = { usuarioViewModel.alternarGranja(granja.id) }
                    )
                    Text(granja.nombre)
                }
            }
            errores.granjas?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Row(
                modifier = Modifier.toggleable(modoDemostracion, role = Role.Checkbox) { modoDemostracion = it },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = modoDemostracion, onCheckedChange = null)
                Text("Crear cuenta de demostraci\u00f3n solo en este dispositivo")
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
                        usuarioViewModel.registrarUsuario(modoDemostracion) { registrado, error ->
                            if (registrado) {
                                errorRegistro = null
                                onRegistroExitoso()
                            } else {
                                errorRegistro = error ?: "Ya existe una cuenta con ese correo."
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Continuar")
            }
            TextButton(
                onClick = onIniciarSesion,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("¿Ya tienes cuenta? Iniciar sesión")
            }
        }
    }
}
