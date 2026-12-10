package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.ui.viewmodels.GranjasViewModel
import com.example.medicindecloroenlnea.ui.notifications.NotificacionesCloro
import com.example.medicindecloroenlnea.utils.obtenerWindowSizeClass
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.formatearNivel
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.ui.viewmodels.ClimaViewModel

@Composable
fun PuntosScreen(
    usuario: UsuarioUiState,
    onIrAlHistorial: (Int) -> Unit,
    onGestionarPuntos: () -> Unit = {},
    token: String? = null,
    viewModel: GranjasViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val windowSizeClass = obtenerWindowSizeClass()
    val notificar = NotificacionesCloro.rememberNotificador()

    LaunchedEffect(usuario.id, usuario.granjasIds, token) {
        viewModel.configurarAcceso(usuario.granjasIds, usuario.id, token)
    }

    Column(Modifier.fillMaxSize()) {
        if (token != null) ClimaDeReferencia()
        if (state.pendientesSincronizacion > 0) {
            Text(
                "${state.pendientesSincronizacion} mediciones guardadas localmente pendientes de sincronización.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.secondary
            )
        }
        state.error?.let {
            Text(
                it,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.error
            )
            if (token != null) {
                TextButton(onClick = viewModel::recargar) { Text("Reintentar") }
            }
        }
        if (token != null && state.cargando) {
            Text("Cargando puntos…", modifier = Modifier.padding(16.dp))
        }
        if (token != null && !state.cargando && state.error == null && state.puntos.isEmpty()) {
            Text("No hay puntos para esta selección.", modifier = Modifier.padding(16.dp))
        }
        if (usuario.rol == RolUsuario.JEFATURA || (token == null && usuario.rol == RolUsuario.SUPERVISOR)) {
            Button(
                onClick = onGestionarPuntos,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Administrar puntos")
            }
        }
        Box(Modifier.weight(1f)) {
            val onMeasure: (Int, Double) -> Unit = { pointId, value ->
                val point = state.puntos.firstOrNull { it.id == pointId }
                val status = point?.rango?.estado(value)
                viewModel.registrarMedicion(pointId, value) { saved ->
                    if (saved && status != null && status != EstadoCloro.NORMAL) {
                        val detail = "${point.codigo}: ${formatearNivel(value)} mg/L (${status.name.lowercase()})."
                        notificar(pointId, detail)
                    }
                }
            }
            when (windowSizeClass.widthSizeClass) {
                WindowWidthSizeClass.Compact ->
                    PuntosScreenCompacta(
                        state,
                        viewModel::seleccionarGranja,
                        onIrAlHistorial,
                        onMeasure.takeIf { token == null }
                    )

                WindowWidthSizeClass.Medium ->
                    PuntosScreenMediana(
                        state,
                        viewModel::seleccionarGranja,
                        onIrAlHistorial,
                        onMeasure.takeIf { token == null }
                    )

                else ->
                    PuntosScreenExpandida(
                        state,
                        viewModel::seleccionarGranja,
                        onIrAlHistorial,
                        onMeasure.takeIf { token == null }
                    )
            }
        }
    }
}

@Composable
private fun ClimaDeReferencia(viewModel: ClimaViewModel = viewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.cargar() }
    val texto = when (val actual = estado) {
        is ResultadoApi.Exito -> "Santiago · ${actual.valor.temperatura} °C · " +
            "Precipitación: ${actual.valor.precipitation} mm · Open-Meteo"
        is ResultadoApi.Error -> actual.mensaje
        null -> "Consultando clima de Santiago…"
    }
    Text(texto, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        style = MaterialTheme.typography.bodySmall)
}
