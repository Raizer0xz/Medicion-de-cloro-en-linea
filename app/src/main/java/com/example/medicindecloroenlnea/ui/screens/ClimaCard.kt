package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medicindecloroenlnea.domain.model.descripcionCodigoClima
import com.example.medicindecloroenlnea.ui.components.CampoValidado
import com.example.medicindecloroenlnea.ui.viewmodels.ClimaViewModel
import java.util.Locale

@Composable
fun ClimaCard(viewModel: ClimaViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var mostrarUbicacion by rememberSaveable { mutableStateOf(false) }
    var latitud by rememberSaveable(state.ubicacion?.latitud) {
        mutableStateOf(state.ubicacion?.latitud?.toString().orEmpty())
    }
    var longitud by rememberSaveable(state.ubicacion?.longitud) {
        mutableStateOf(state.ubicacion?.longitud?.toString().orEmpty())
    }

    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Clima de la granja", style = MaterialTheme.typography.titleMedium)
            when {
                state.cargando -> CircularProgressIndicator()
                state.clima != null -> {
                    val clima = requireNotNull(state.clima)
                    Text(
                        "${descripcionCodigoClima(clima.codigo)} · " +
                            "${String.format(Locale.ROOT, "%.1f", clima.temperaturaCelsius)} °C"
                    )
                    Text(
                        "Humedad ${clima.humedadRelativa}% · " +
                            "Precipitación ${String.format(Locale.ROOT, "%.1f", clima.precipitacionMm)} mm"
                    )
                }
                else -> Text("Configura las coordenadas fijas de la granja.")
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Fuente: Open-Meteo", style = MaterialTheme.typography.labelSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { mostrarUbicacion = true }) {
                    Text(if (state.ubicacion == null) "Configurar ubicación" else "Cambiar ubicación")
                }
                if (state.ubicacion != null) {
                    OutlinedButton(
                        onClick = viewModel::actualizarClima,
                        enabled = !state.cargando
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualizar clima"
                        )
                    }
                }
            }
        }
    }

    if (mostrarUbicacion) {
        AlertDialog(
            onDismissRequest = { mostrarUbicacion = false },
            title = { Text("Ubicación fija de la granja") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Usa coordenadas de la granja. La app no consulta ni guarda el GPS del teléfono.")
                    CampoValidado(
                        value = latitud,
                        onValueChange = { latitud = it.replace(',', '.') },
                        label = "Latitud",
                        leadingIcon = Icons.Default.LocationOn,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    CampoValidado(
                        value = longitud,
                        onValueChange = { longitud = it.replace(',', '.') },
                        label = "Longitud",
                        leadingIcon = Icons.Default.LocationOn,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    state.errorUbicacion?.let {
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (viewModel.configurarUbicacion(latitud, longitud)) {
                        mostrarUbicacion = false
                    }
                }) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { mostrarUbicacion = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
