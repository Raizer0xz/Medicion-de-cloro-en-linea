package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Alignment
import com.example.medicindecloroenlnea.ui.theme.LocalThemeMode
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel

@Composable
fun PerfilScreen(
    usuarioViewModel: UsuarioViewModel,
    onIrAPuntos: () -> Unit
){
    val usuario by usuarioViewModel.uiState.collectAsState()
    val themeMode = LocalThemeMode.current
    var nombre by remember(usuario.id, usuario.nombre) { mutableStateOf(usuario.nombre) }
    var direccion by remember(usuario.id, usuario.direccion) { mutableStateOf(usuario.direccion) }
    var telefono by remember(usuario.id, usuario.telefono) { mutableStateOf(usuario.telefono) }
    var correoNuevo by remember(usuario.id, usuario.correo) { mutableStateOf("") }
    var claveActual by remember { mutableStateOf("") }
    var claveNueva by remember { mutableStateOf("") }
    var confirmarClave by remember { mutableStateOf("") }
    var resultado by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Button(onClick = onIrAPuntos) {
            Text("Ir a Puntos")
        }
        Text("Mi perfil", style = MaterialTheme.typography.headlineMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Apariencia", style = MaterialTheme.typography.titleMedium)
                    Text("Usar modo oscuro", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = themeMode.isDark,
                    onCheckedChange = themeMode.onChange,
                    modifier = Modifier.width(56.dp)
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Datos personales", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre y apellido") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(direccion, { direccion = it }, label = { Text("Dirección") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(telefono, { telefono = it }, label = { Text("Teléfono") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                DatoResumen(etiqueta = "Correo actual", valor = usuario.correo)
                Button(onClick = { usuarioViewModel.guardarPerfil(nombre, direccion, telefono) { ok, message -> resultado = message ?: if (ok) "Perfil sincronizado." else "No se pudo guardar." } }, modifier = Modifier.fillMaxWidth()) {
                    Text("Guardar datos del perfil")
                }
                Text("Correo y contraseña", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(claveActual, { claveActual = it }, label = { Text("Contraseña actual") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(correoNuevo, { correoNuevo = it }, label = { Text("Correo nuevo (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(claveNueva, { claveNueva = it }, label = { Text("Contraseña nueva (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(confirmarClave, { confirmarClave = it }, label = { Text("Repite la contraseña nueva") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
                Button(onClick = {
                    if (claveNueva != confirmarClave) resultado = "Las contraseñas nuevas no coinciden."
                    else usuarioViewModel.cambiarCredenciales(claveActual, correoNuevo, claveNueva) { ok, message ->
                        resultado = message ?: if (ok) "Credenciales actualizadas; la sesión anterior se cerró." else "No se pudieron actualizar."
                        if (ok) { claveActual = ""; correoNuevo = ""; claveNueva = ""; confirmarClave = "" }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Actualizar correo o contraseña") }
                if (resultado.isNotBlank()) Text(resultado, style = MaterialTheme.typography.bodyMedium)
                DatoResumen(etiqueta = "Rol", valor = usuario.rol.name)
                DatoResumen(
                    etiqueta = "Granjas asignadas",
                    valor = usuario.granjasIds.joinToString().ifBlank { "Sin asignación" }
                )
            }
        }
        Text(
            "La cuenta se conserva en la base local de este dispositivo.",
            style = MaterialTheme.typography.bodyMedium
        )
        if (usuario.rol.name in setOf("JEFATURA", "ADMINISTRADOR", "ADMINISTRADOR_PLATAFORMA")) {
            AdministracionServidor(usuario.correo)
        }
        CuentaServidor(usuario.correo, generarCodigo = true)
        CamaraGaleriaScreen(
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DatoResumen(etiqueta: String, valor: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.titleSmall)
        Text(valor, style = MaterialTheme.typography.bodyLarge)
    }
}
