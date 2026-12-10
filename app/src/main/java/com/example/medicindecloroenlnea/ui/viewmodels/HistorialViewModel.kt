package com.example.medicindecloroenlnea.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medicindecloroenlnea.data.local.SolicitudesMedicion
import com.example.medicindecloroenlnea.data.repository.CloroRemotoRepository
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.data.repository.normalizarNivelCloro
import com.example.medicindecloroenlnea.domain.model.Medicion
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistorialUiState(
    val mediciones: List<Medicion> = emptyList(),
    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val errorCarga: String? = null,
    val errorGuardado: String? = null,
    val medicionConfirmada: Medicion? = null
)

class HistorialViewModel(application: Application) : AndroidViewModel(application) {
    private val repository by lazy { LocalCloroRepository(application) }
    private val remoto = CloroRemotoRepository()
    private val solicitudes by lazy { SolicitudesMedicion(application) }
    private val _uiState = MutableStateFlow(HistorialUiState())
    val uiState: StateFlow<HistorialUiState> = _uiState.asStateFlow()
    private var jobMediciones: Job? = null
    private var puntoActual: Int? = null
    private var granjasPermitidas: List<Int> = emptyList()
    private var usuarioId: Long? = null
    private var token: String? = null
    private var jobGuardado: Job? = null

    fun configurar(puntoId: Int, idUsuario: Long?, granjas: List<Int>, tokenApi: String? = null) {
        if (tokenApi != null) {
            if (token != tokenApi || puntoActual != puntoId) {
                jobGuardado?.cancel()
                _uiState.value = HistorialUiState()
            }
            token = tokenApi
            usuarioId = idUsuario
            puntoActual = puntoId
            recargar()
            return
        }
        if (jobMediciones != null && puntoActual == puntoId &&
            usuarioId == idUsuario && granjasPermitidas == granjas
        ) return
        jobMediciones?.cancel()
        puntoActual = puntoId
        usuarioId = idUsuario
        granjasPermitidas = granjas
        _uiState.value = HistorialUiState()
        jobMediciones = viewModelScope.launch {
            repository.obtenerMediciones(puntoId, granjas).collect { measurements ->
                _uiState.update { it.copy(mediciones = measurements, cargando = false) }
            }
        }
    }

    fun registrarMedicion(
        puntoId: Int,
        nivel: Double,
        onCompleted: (Boolean, EstadoCloro?) -> Unit
    ) {
        val autorizacion = token
        if (autorizacion != null) {
            registrarRemota(autorizacion, puntoId, nivel, onCompleted)
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val saved = repository.registrarMedicion(
                    puntoId,
                    nivel,
                    usuarioId,
                    granjasPermitidas
                )
                saved to if (saved) {
                    repository.estadoMedicion(puntoId, nivel, granjasPermitidas)
                } else {
                    null
                }
            }
            onCompleted(result.first, result.second)
        }
    }

    fun recargar() {
        val autorizacion = token ?: return
        val id = puntoActual ?: return
        jobMediciones?.cancel()
        _uiState.update { it.copy(cargando = true, errorCarga = null) }
        jobMediciones = viewModelScope.launch {
            when (val resultado = remoto.historial(autorizacion, id)) {
                is ResultadoApi.Exito ->
                    _uiState.update { it.copy(mediciones = resultado.valor, cargando = false) }
                is ResultadoApi.Error ->
                    _uiState.update { it.copy(errorCarga = resultado.mensaje, cargando = false) }
            }
        }
    }

    fun reconocerMedicionConfirmada() {
        _uiState.update { it.copy(medicionConfirmada = null) }
    }

    private fun registrarRemota(
        autorizacion: String,
        puntoId: Int,
        nivel: Double,
        onCompleted: (Boolean, EstadoCloro?) -> Unit
    ) {
        if (jobGuardado?.isActive == true || puntoActual != puntoId) return
        val idUsuario = usuarioId ?: return
        val valor = normalizarNivelCloro(nivel)
        if (valor == null) {
            _uiState.update { it.copy(errorGuardado = "Ingresa un valor entre 0 y 20 mg/L.") }
            onCompleted(false, null)
            return
        }
        _uiState.update { it.copy(guardando = true, errorGuardado = null) }
        jobGuardado = viewModelScope.launch {
            val solicitud = solicitudes.abrir(idUsuario, puntoId, valor)
            if (solicitud == null) {
                _uiState.update {
                    it.copy(guardando = false, errorGuardado = "No se pudo preparar el guardado de forma segura.")
                }
                onCompleted(false, null)
                return@launch
            }
            when (val resultado = remoto.guardarMedicion(autorizacion, puntoId, valor, solicitud.id)) {
                is ResultadoApi.Exito -> {
                    solicitudes.cerrar(solicitud)
                    jobMediciones?.cancel()
                    _uiState.update {
                        val mediciones = listOf(resultado.valor) + it.mediciones.filter { item ->
                            item.id != resultado.valor.id
                        }
                        it.copy(guardando = false, cargando = false, mediciones = mediciones,
                            medicionConfirmada = resultado.valor)
                    }
                    recargar()
                    onCompleted(true, resultado.valor.estado)
                }
                is ResultadoApi.Error -> {
                    if (!resultado.reintentar) solicitudes.cerrar(solicitud)
                    _uiState.update { it.copy(guardando = false, errorGuardado = resultado.mensaje) }
                    onCompleted(false, null)
                }
            }
        }
    }
}
