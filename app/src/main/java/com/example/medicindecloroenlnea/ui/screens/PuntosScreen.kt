package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.medicindecloroenlnea.domain.model.puedeRegistrarMediciones
import com.example.medicindecloroenlnea.domain.model.puedeAdministrarPuntos
import com.example.medicindecloroenlnea.domain.model.formatearNivel
import com.example.medicindecloroenlnea.ui.theme.EstadoAdvertencia
import com.example.medicindecloroenlnea.ui.theme.EstadoCritico
import com.example.medicindecloroenlnea.ui.theme.EstadoNormal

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
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(usuario.id, usuario.granjasIds) {
        viewModel.configurarAcceso(usuario.granjasIds, usuario.id)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            "Panel de control",
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            "Estado actual de tus puntos de medición",
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val puntosActuales = state.puntos
        val normales = puntosActuales.count { it.estado == EstadoCloro.NORMAL }
        val fueraRango = puntosActuales.size - normales
        val promedio = puntosActuales.takeIf { it.isNotEmpty() }
            ?.map { it.nivelActual }
            ?.average()
            ?.let(::formatearNivel) ?: "—"
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)
        ) {
            items(listOf(
                DashboardDato("Puntos", puntosActuales.size.toString(), "Monitoreados", colors.primary),
                DashboardDato("En rango", normales.toString(), "Nivel normal", EstadoNormal),
                DashboardDato("Revisar", fueraRango.toString(), "Fuera de rango", if (puntosActuales.any { it.estado == EstadoCloro.CRITICO }) EstadoCritico else EstadoAdvertencia),
                DashboardDato("Promedio actual", promedio, "mg/L · última lectura", colors.tertiary)
            )) { dato ->
                Card(
                    modifier = Modifier.width(154.dp).height(104.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(dato.titulo, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(dato.valor, style = MaterialTheme.typography.titleLarge, color = dato.color)
                        Text(dato.detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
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
        // La lista interna necesita una altura acotada aunque el panel se desplace.
        Box(Modifier.fillMaxWidth().heightIn(min = 400.dp, max = 640.dp)) {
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

private data class DashboardDato(
    val titulo: String,
    val valor: String,
    val detalle: String,
    val color: androidx.compose.ui.graphics.Color
)
