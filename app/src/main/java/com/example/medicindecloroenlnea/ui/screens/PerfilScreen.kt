package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.medicindecloroenlnea.ui.components.CampoValidado
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel

@Composable
fun PerfilScreen(usuarioViewModel: UsuarioViewModel) {
    val usuario by usuarioViewModel.uiState.collectAsState()
    val token by usuarioViewModel.token.collectAsState()
    val edicion by usuarioViewModel.perfil.collectAsState()
    var editar by rememberSaveable(usuario.id) { mutableStateOf(false) }
    var mostrarCodigo by rememberSaveable(usuario.id) { mutableStateOf(false) }
    var nombre by rememberSaveable(usuario.id) { mutableStateOf(usuario.nombre) }
    var direccion by rememberSaveable(usuario.id) { mutableStateOf(usuario.direccion) }

    LaunchedEffect(edicion.guardado) {
        if (edicion.guardado) editar = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Mi perfil", style = MaterialTheme.typography.headlineMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DatoResumen(etiqueta = "Nombre", valor = usuario.nombre)
                DatoResumen(etiqueta = "Correo", valor = usuario.correo)
                DatoResumen(etiqueta = "Dirección", valor = usuario.direccion)
                DatoResumen(etiqueta = "Rol", valor = usuario.rol.name)
                DatoResumen(
                    etiqueta = "Granjas asignadas",
                    valor = usuario.granjasIds.joinToString().ifBlank { "Sin asignación" }
                )
            }
        }
        if (token != null) {
            Button(onClick = {
                usuarioViewModel.limpiarEdicionPerfil()
                nombre = usuario.nombre
                direccion = usuario.direccion
                editar = true
            }) { Text("Editar perfil") }
            if (edicion.guardado) Text("Perfil actualizado.")
            TextButton(onClick = {
                usuarioViewModel.limpiarRecuperacion()
                mostrarCodigo = true
            }) { Text("Código de recuperación") }
        } else {
            Text("La cuenta se conserva en la base local de este dispositivo.")
        }
        CamaraGaleriaScreen(
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (editar && token != null) {
        AlertDialog(
            onDismissRequest = { if (!edicion.guardando) editar = false },
            title = { Text("Editar perfil") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CampoValidado(nombre, { nombre = it }, "Nombre", Icons.Default.Person, edicion.errorNombre)
                    CampoValidado(direccion, { direccion = it }, "Dirección", Icons.Default.LocationOn,
                        edicion.errorDireccion)
                    edicion.errorServidor?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(
                    onClick = { usuarioViewModel.guardarPerfil(nombre, direccion) },
                    enabled = !edicion.guardando
                ) { Text(if (edicion.guardando) "Guardando…" else "Guardar") }
            },
            dismissButton = {
                TextButton(onClick = { editar = false }, enabled = !edicion.guardando) { Text("Cancelar") }
            }
        )
    }
    if (mostrarCodigo && token != null) {
        RecuperacionClaveDialog(usuarioViewModel, generar = true) { mostrarCodigo = false }
    }
}

@Composable
private fun DatoResumen(etiqueta: String, valor: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.titleSmall)
        Text(valor, style = MaterialTheme.typography.bodyLarge)
    }
}
