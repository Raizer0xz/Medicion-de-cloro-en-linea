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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.ui.viewmodels.GranjasViewModel
import com.example.medicindecloroenlnea.ui.notifications.NotificacionesCloro
import com.example.medicindecloroenlnea.ui.viewmodels.ClimaViewModel
import com.example.medicindecloroenlnea.utils.obtenerWindowSizeClass
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.formatearNivel
import com.example.medicindecloroenlnea.domain.model.puedeRegistrarMediciones
import com.example.medicindecloroenlnea.domain.model.puedeAdministrarPuntos

@Composable
fun PuntosScreen(
    usuario: UsuarioUiState,
    onIrAlHistorial: (Int) -> Unit,
    onGestionarPuntos: () -> Unit = {},
    viewModel: GranjasViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val windowSizeClass = obtenerWindowSizeClass()
    val notificar = NotificacionesCloro.rememberNotificador()
    val climaViewModel: ClimaViewModel = viewModel()

    LaunchedEffect(usuario.id, usuario.granjasIds) {
        viewModel.configurarAcceso(usuario.granjasIds, usuario.id)
    }

    Column(Modifier.fillMaxSize()) {
        ClimaCard(climaViewModel)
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
        }
        if (usuario.rol.puedeAdministrarPuntos()) {
            Button(
                onClick = onGestionarPuntos,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text("Administrar puntos")
            }
        }
        Box(Modifier.weight(1f)) {
            val onMeasure: ((Int, Double) -> Unit)? =
                if (usuario.rol.puedeRegistrarMediciones()) {
                    { pointId, value ->
                        val point = state.puntos.firstOrNull { it.id == pointId }
                        val status = point?.rango?.estado(value)
                        viewModel.registrarMedicion(pointId, value) { saved ->
                            if (saved && status != null && status != EstadoCloro.NORMAL) {
                                val detail = "${point.codigo}: ${formatearNivel(value)} mg/L (${status.name.lowercase()})."
                                notificar(pointId, detail)
                            }
                        }
                    }
                } else null
            when (windowSizeClass.widthSizeClass) {
                WindowWidthSizeClass.Compact ->
                    PuntosScreenCompacta(
                        state,
                        viewModel::seleccionarGranja,
                        onIrAlHistorial,
                        onMeasure
                    )

                WindowWidthSizeClass.Medium ->
                    PuntosScreenMediana(
                        state,
                        viewModel::seleccionarGranja,
                        onIrAlHistorial,
                        onMeasure
                    )

                else ->
                    PuntosScreenExpandida(
                        state,
                        viewModel::seleccionarGranja,
                        onIrAlHistorial,
                        onMeasure
                    )
            }
        }
    }
}