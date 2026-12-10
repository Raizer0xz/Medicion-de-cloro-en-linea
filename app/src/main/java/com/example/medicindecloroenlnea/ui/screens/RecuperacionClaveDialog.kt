package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.medicindecloroenlnea.ui.components.CampoValidado
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel

@Composable
internal fun RecuperacionClaveDialog(
    viewModel: UsuarioViewModel,
    generar: Boolean,
    correoInicial: String = "",
    onCerrar: () -> Unit
) {
    val estado by viewModel.recuperacion.collectAsStateWithLifecycle()
    var correo by remember { mutableStateOf(correoInicial) }
    var codigo by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    val terminado = estado.codigo != null || estado.completada
    val cerrar = {
        if (!estado.procesando) {
            viewModel.limpiarRecuperacion()
            onCerrar()
        }
    }
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(if (generar) "Código de recuperación" else "Recuperar contraseña") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    estado.codigo != null -> {
                        Text("Guarda este código en un lugar seguro. Solo se puede usar una vez.")
                        SelectionContainer { Text(estado.codigo.orEmpty()) }
                    }
                    estado.completada -> Text("Contraseña actualizada. Inicia sesión con la nueva contraseña.")
                    else -> {
                        if (generar) {
                            Text("Un código nuevo invalida cualquier código anterior.")
                        } else {
                            Text("Usa el código de un solo uso que guardaste desde tu perfil.")
                            CampoValidado(correo, { correo = it }, "Correo electrónico", Icons.Default.Email)
                            CampoValidado(codigo, { codigo = it }, "Código de recuperación", Icons.Default.Lock,
                                visualTransformation = PasswordVisualTransformation())
                        }
                        CampoValidado(clave, { clave = it },
                            if (generar) "Contraseña actual" else "Contraseña nueva", Icons.Default.Lock,
                            visualTransformation = PasswordVisualTransformation())
                        estado.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !estado.procesando, onClick = {
                when {
                    terminado -> cerrar()
                    generar -> viewModel.crearCodigoRecuperacion(clave)
                    else -> viewModel.recuperarClave(correo, codigo, clave)
                }
            }) {
                Text(when {
                    estado.procesando -> "Procesando…"
                    terminado -> "Cerrar"
                    generar -> "Generar código"
                    else -> "Cambiar contraseña"
                })
            }
        },
        dismissButton = {
            if (!terminado) TextButton(enabled = !estado.procesando, onClick = cerrar) { Text("Cancelar") }
        }
    )
}
