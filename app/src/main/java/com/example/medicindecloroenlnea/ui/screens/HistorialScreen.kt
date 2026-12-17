package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.domain.model.formatearNivel
import com.example.medicindecloroenlnea.domain.model.puedeRegistrarMediciones
import com.example.medicindecloroenlnea.ui.viewmodels.HistorialViewModel
import com.example.medicindecloroenlnea.ui.notifications.NotificacionesCloro

@Composable
fun HistorialScreen(
    puntoId: Int,
    usuario: UsuarioUiState,
    onVolver: () -> Unit,
    historialViewModel: HistorialViewModel = viewModel()
) {
    val state by historialViewModel.uiState.collectAsStateWithLifecycle()
    val notificar = NotificacionesCloro.rememberNotificador()
    var mostrarFormulario by rememberSaveable(puntoId) { mutableStateOf(false) }
    var mensaje by rememberSaveable(puntoId) { mutableStateOf<String?>(null) }
    var medicionEnEdicion by rememberSaveable(puntoId) { mutableStateOf<Int?>(null) }

    LaunchedEffect(puntoId, usuario.id, usuario.granjasIds) {
        historialViewModel.configurar(puntoId, usuario.id, usuario.granjasIds)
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
                "Cloro libre en mg/L. Los datos se guardan en este dispositivo y quedan pendientes de sincronización.",
                style = MaterialTheme.typography.bodyMedium
            )
            if (usuario.rol.puedeRegistrarMediciones()) {
                Button(onClick = { mostrarFormulario = true }) { Text("Registrar medición") }
            }
            mensaje?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }

            if (state.cargando) {
                Text("Cargando historial...")
            } else if (state.mediciones.isEmpty()) {
                Text("Aún no hay mediciones para este punto.")
            } else {
                TarjetaTendencia(state.mediciones)
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.mediciones, key = Medicion::id) { measurement ->
                        MedicionItem(
                            medicion = measurement,
                            puedeEditar = usuario.rol.puedeRegistrarMediciones(),
                            onEditar = { medicionEnEdicion = measurement.id }
                        )
                    }
                }
            }
        }
    }

    val medicionEditada = state.mediciones.firstOrNull { it.id == medicionEnEdicion }
    if (medicionEditada != null && usuario.rol.puedeRegistrarMediciones()) {
        EditarMedicionDialog(
            medicion = medicionEditada,
            onDismiss = { medicionEnEdicion = null },
            onSave = { value ->
                historialViewModel.actualizarMedicion(medicionEditada.id, value) { saved, status ->
                    medicionEnEdicion = null
                    mensaje = if (saved) {
                        "Medición actualizada localmente."
                    } else {
                        "No se pudo actualizar. Revisa el rango permitido (0 a 20 mg/L) y tu acceso al punto."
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

    if (mostrarFormulario && usuario.rol.puedeRegistrarMediciones()) {
        NuevaMedicionDialog(
            onDismiss = { mostrarFormulario = false },
            onSave = { value ->
                historialViewModel.registrarMedicion(puntoId, value) { saved, status ->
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
}

@Composable
private fun TarjetaTendencia(mediciones: List<Medicion>) {
    val colors = MaterialTheme.colorScheme
    val visibles = mediciones.asReversed().takeLast(30)
    val valores = visibles.map(Medicion::nivelCloro)
    val promedio = valores.average()
    val minimo = valores.minOrNull() ?: return
    val maximo = valores.maxOrNull() ?: return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Tendencia de cloro · últimas ${visibles.size}", style = MaterialTheme.typography.titleMedium)
            Text(
                "Promedio ${formatearNivel(promedio)} · mínimo ${formatearNivel(minimo)} · máximo ${formatearNivel(maximo)} mg/L",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
                    .semantics { contentDescription = "Gráfico de tendencia con ${visibles.size} mediciones reales de cloro" }
            ) {
                val left = 10f
                val right = size.width - 10f
                val top = 10f
                val bottom = size.height - 10f
                val spread = (maximo - minimo).takeIf { it > 0.0001 } ?: 1.0
                val colorGrid = colors.outline.copy(alpha = 0.35f)
                repeat(4) { index ->
                    val y = top + (bottom - top) * index / 3f
                    drawLine(colorGrid, androidx.compose.ui.geometry.Offset(left, y), androidx.compose.ui.geometry.Offset(right, y), 1f)
                }
                val path = Path()
                visibles.forEachIndexed { index, measurement ->
                    val x = if (visibles.size == 1) (left + right) / 2f else left + (right - left) * index / (visibles.size - 1)
                    val y = bottom - ((measurement.nivelCloro - minimo) / spread).toFloat() * (bottom - top)
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, colors.primary, style = Stroke(width = 4f, cap = StrokeCap.Round))
                visibles.forEachIndexed { index, measurement ->
                    val x = if (visibles.size == 1) (left + right) / 2f else left + (right - left) * index / (visibles.size - 1)
                    val y = bottom - ((measurement.nivelCloro - minimo) / spread).toFloat() * (bottom - top)
                    drawCircle(colors.tertiary, radius = 4f, center = androidx.compose.ui.geometry.Offset(x, y))
                }
            }
        }
    }
}

@Composable
private fun MedicionItem(
    medicion: Medicion,
    puedeEditar: Boolean,
    onEditar: () -> Unit
) {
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
            if (puedeEditar) {
                TextButton(onClick = onEditar) { Text("Editar medición") }
            }
        }
    }
}

@Composable
private fun EditarMedicionDialog(
    medicion: Medicion,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var rawValue by rememberSaveable(medicion.id) {
        mutableStateOf(formatearNivel(medicion.nivelCloro))
    }
    var error by rememberSaveable(medicion.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar medición") },
        text = {
            CampoValidado(
                value = rawValue,
                onValueChange = { rawValue = it.replace(',', '.'); error = null },
                label = "Cloro libre (mg/L)",
                leadingIcon = Icons.Default.Edit,
                errorMessage = error,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        },
        confirmButton = {
            Button(onClick = {
                val value = ValidacionFormulario.validarMedicion(rawValue)
                if (value == null) {
                    error = ValidacionFormulario.MENSAJE_MEDICION_INVALIDA
                } else {
                    onSave(value)
                }
            }) {
                Text("Guardar cambios")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun NuevaMedicionDialog(onDismiss: () -> Unit, onSave: (Double) -> Unit) {
    var rawValue by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva medición") },
        text = {
            CampoValidado(
                value = rawValue,
                onValueChange = { rawValue = it.replace(',', '.'); error = null },
                label = "Cloro libre (mg/L)",
                leadingIcon = Icons.Default.Edit,
                errorMessage = error,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        },
        confirmButton = {
            Button(onClick = {
                val value = ValidacionFormulario.validarMedicion(rawValue)
                if (value == null) {
                    error = ValidacionFormulario.MENSAJE_MEDICION_INVALIDA
                } else {
                    onSave(value)
                }
            }) {
                Text("Guardar")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
