package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.medicindecloroenlnea.domain.model.ValidacionFormulario
import com.example.medicindecloroenlnea.ui.components.CampoValidado
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medicindecloroenlnea.domain.model.DireccionDesviacion
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.Medicion
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.domain.model.formatearNivel
import com.example.medicindecloroenlnea.ui.viewmodels.HistorialViewModel
import com.example.medicindecloroenlnea.ui.notifications.NotificacionesCloro

@Composable
fun HistorialScreen(
    puntoId: Int,
    usuario: UsuarioUiState,
    onVolver: () -> Unit,
    token: String? = null,
    historialViewModel: HistorialViewModel = viewModel()
) {
    val state by historialViewModel.uiState.collectAsStateWithLifecycle()
    val notificar = NotificacionesCloro.rememberNotificador()
    var mostrarFormulario by rememberSaveable(puntoId) { mutableStateOf(false) }
    var mensaje by rememberSaveable(puntoId) { mutableStateOf<String?>(null) }
    var editarId by rememberSaveable(puntoId) { mutableStateOf<Int?>(null) }
    var eliminarId by rememberSaveable(puntoId) { mutableStateOf<Int?>(null) }
    val editando = state.mediciones.firstOrNull { it.id == editarId }
    val eliminando = state.mediciones.firstOrNull { it.id == eliminarId }

    LaunchedEffect(puntoId, usuario.id, usuario.granjasIds, token) {
        historialViewModel.configurar(puntoId, usuario.id, usuario.granjasIds, token)
    }
    LaunchedEffect(state.medicionConfirmada) {
        val medicion = state.medicionConfirmada ?: return@LaunchedEffect
        mostrarFormulario = false
        mensaje = "Medición guardada en el servidor."
        historialViewModel.reconocerMedicionConfirmada()
        if (medicion.estado != EstadoCloro.NORMAL) {
            notificar(puntoId, "Punto $puntoId: ${formatearNivel(medicion.nivelCloro)} mg/L " +
                "(${medicion.estado.name.lowercase()}).")
        }
    }
    LaunchedEffect(state.mensajeCambio) {
        val resultado = state.mensajeCambio ?: return@LaunchedEffect
        editarId = null
        eliminarId = null
        mensaje = resultado
        historialViewModel.limpiarResultadoCambio()
    }
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Historial · Punto $puntoId", style = MaterialTheme.typography.headlineSmall)
                TextButton(onClick = onVolver) { Text("Volver") }
            }
            Text(
                if (token == null) "Cloro libre en mg/L. Las mediciones se guardan localmente."
                else "Cloro libre en mg/L. Las mediciones se guardan en el servidor.",
                style = MaterialTheme.typography.bodyMedium
            )
            if (usuario.rol != RolUsuario.AUDITOR) {
                Button(
                    onClick = {
                        historialViewModel.limpiarResultadoCambio()
                        mostrarFormulario = true
                    },
                    enabled = token == null || (!state.cargando && state.errorCarga == null && !state.guardando)
                ) { Text("Registrar medición") }
            }
            mensaje?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
            state.errorCarga?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = historialViewModel::recargar) { Text("Reintentar") }
            }

            if (state.cargando) {
                Text("Cargando historial...")
            } else if (state.mediciones.isEmpty() && state.errorCarga == null) {
                Text("Aún no hay mediciones para este punto.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.mediciones, key = Medicion::id) { measurement ->
                        MedicionItem(
                            measurement,
                            onEditar = if (token != null && usuario.rol != RolUsuario.AUDITOR) ({
                                historialViewModel.limpiarResultadoCambio()
                                editarId = measurement.id
                            }) else null,
                            onEliminar = if (token != null && usuario.rol == RolUsuario.JEFATURA) ({
                                historialViewModel.limpiarResultadoCambio()
                                eliminarId = measurement.id
                            }) else null
                        )
                    }
                }
            }
        }
    }

    if (mostrarFormulario) {
        NuevaMedicionDialog(
            onDismiss = { mostrarFormulario = false },
            guardando = state.guardando,
            errorServidor = state.errorGuardado,
            onSave = { value ->
                mensaje = null
                historialViewModel.registrarMedicion(puntoId, value) { saved, status ->
                    if (token != null) return@registrarMedicion
                    mostrarFormulario = false
                    mensaje = if (saved) {
                        "Medición guardada localmente."
                    } else {
                        "No se pudo guardar. Revisa el rango permitido (0 a 20 mg/L) y tu acceso al punto."
                    }
                    if (saved && status != null && status != EstadoCloro.NORMAL) {
                        notificar(
                            puntoId,
                            "Punto $puntoId: ${formatearNivel(value)} mg/L (${status.name.lowercase()})."
                        )
                    }
                }
            }
        )
    }
    if (editando != null) {
        NuevaMedicionDialog(
            titulo = "Editar medición",
            valorInicial = editando.nivelCloro.toString(),
            onDismiss = { editarId = null },
            guardando = state.guardando,
            errorServidor = state.errorGuardado,
            onSave = { historialViewModel.editarMedicion(editando, it) }
        )
    }
    if (eliminando != null) {
        AlertDialog(
            onDismissRequest = { if (!state.guardando) eliminarId = null },
            title = { Text("Eliminar medición") },
            text = { Text(state.errorGuardado ?: "Se eliminará este registro del historial del punto.") },
            confirmButton = {
                TextButton(enabled = !state.guardando, onClick = { historialViewModel.eliminarMedicion(eliminando) }) {
                    Text(if (state.guardando) "Eliminando…" else "Eliminar")
                }
            },
            dismissButton = {
                TextButton(enabled = !state.guardando, onClick = { eliminarId = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun MedicionItem(medicion: Medicion, onEditar: (() -> Unit)?, onEliminar: (() -> Unit)?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("${formatearNivel(medicion.nivelCloro)} mg/L", style = MaterialTheme.typography.titleMedium)
            Text("Estado: ${medicion.estado.name.lowercase().replaceFirstChar(Char::uppercase)}")
            medicion.direccion?.let {
                Text(
                    if (it == DireccionDesviacion.INSUFICIENTE) "Cloro insuficiente" else "Cloro excesivo"
                )
            }
            Text(medicion.fechaHora, style = MaterialTheme.typography.bodySmall)
            if (!medicion.sincronizada) {
                Text("Pendiente de sincronización", color = MaterialTheme.colorScheme.secondary)
            }
            if (onEditar != null || onEliminar != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    onEditar?.let { TextButton(onClick = it) { Text("Editar") } }
                    onEliminar?.let { TextButton(onClick = it) { Text("Eliminar") } }
                }
            }
        }
    }
}

@Composable
private fun NuevaMedicionDialog(
    titulo: String = "Nueva medición",
    valorInicial: String = "",
    onDismiss: () -> Unit,
    guardando: Boolean,
    errorServidor: String?,
    onSave: (Double) -> Unit
) {
    var rawValue by rememberSaveable(valorInicial) { mutableStateOf(valorInicial) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!guardando) onDismiss() },
        title = { Text(titulo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoValidado(
                    value = rawValue,
                    onValueChange = { if (!guardando) { rawValue = it.replace(',', '.'); error = null } },
                    label = "Cloro libre (mg/L)",
                    leadingIcon = Icons.Default.Edit,
                    errorMessage = error,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                errorServidor?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = !guardando, onClick = {
                val value = ValidacionFormulario.validarMedicion(rawValue)
                if (value == null) {
                    error = ValidacionFormulario.MENSAJE_MEDICION_INVALIDA
                } else {
                    onSave(value)
                }
            }) {
                Text(if (guardando) "Guardando…" else if (errorServidor != null) "Reintentar" else "Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !guardando) { Text("Cancelar") } }
    )
}
