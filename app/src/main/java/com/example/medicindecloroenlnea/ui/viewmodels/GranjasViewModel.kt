package com.example.medicindecloroenlnea.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medicindecloroenlnea.data.repository.CloroRemotoRepository
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.PuntoMedicion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class GranjasUiState(
    val granjas: List<Granja> = emptyList(),
    val puntos: List<PuntoMedicion> = emptyList(),
    val granjaSeleccionada: Int? = null,
    val pendientesSincronizacion: Int = 0,
    val cargando: Boolean = true,
    val error: String? = null
)

class GranjasViewModel internal constructor(
    application: Application,
    private val remoto: CloroRemotoRepository,
    repositorioLocal: () -> LocalCloroRepository
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, CloroRemotoRepository(), { LocalCloroRepository(application) })

    private val repository by lazy(repositorioLocal)
    private val _uiState = MutableStateFlow(GranjasUiState())
    val uiState: StateFlow<GranjasUiState> = _uiState.asStateFlow()

    private var jobGranjas: Job? = null
    private var jobPuntos: Job? = null
    private var jobPendientes: Job? = null
    private var usuarioId: Long? = null
    private var granjasPermitidas: List<Int> = emptyList()
    private var token: String? = null
    private var puntosRemotos: List<PuntoMedicion> = emptyList()

    fun configurarAcceso(granjaIds: List<Int>, idUsuario: Long?, tokenApi: String? = null) {
        if (tokenApi != null) {
            if (token != tokenApi) {
                _uiState.value = GranjasUiState()
                puntosRemotos = emptyList()
            }
            token = tokenApi
            recargar()
            return
        }
        if (granjaIds == granjasPermitidas && idUsuario == usuarioId && jobGranjas != null) return
        granjasPermitidas = granjaIds
        usuarioId = idUsuario
        jobGranjas?.cancel()
        jobPuntos?.cancel()
        jobPendientes?.cancel()
        _uiState.value = GranjasUiState()
        jobGranjas = viewModelScope.launch {
            repository.obtenerGranjas(granjaIds).collect { farms ->
                _uiState.update { it.copy(granjas = farms, cargando = false) }
                if (_uiState.value.granjaSeleccionada !in farms.map(Granja::id)) {
                    farms.firstOrNull()?.let { seleccionarGranja(it.id) }
                }
            }
        }
        jobPendientes = viewModelScope.launch {
            repository.obtenerPendientesSincronizacion(granjasPermitidas).collect { count ->
                _uiState.update { it.copy(pendientesSincronizacion = count) }
            }
        }
    }

    fun seleccionarGranja(granjaId: Int) {
        if (token != null) {
            if (_uiState.value.granjas.any { it.id == granjaId }) {
                mostrarGranjaRemota(granjaId)
            }
            return
        }
        if (granjaId !in granjasPermitidas) return
        _uiState.update { it.copy(granjaSeleccionada = granjaId, cargando = true) }
        jobPuntos?.cancel()
        jobPuntos = viewModelScope.launch {
            repository.obtenerPuntos(granjaId, granjasPermitidas).collect { points ->
                _uiState.update { it.copy(puntos = points, cargando = false) }
            }
        }
    }

    fun recargar() {
        val autorizacion = token ?: return
        jobGranjas?.cancel()
        _uiState.update { it.copy(cargando = true, error = null) }
        jobGranjas = viewModelScope.launch {
            when (val granjas = remoto.granjas(autorizacion)) {
                is ResultadoApi.Error -> mostrarError(granjas.mensaje)
                is ResultadoApi.Exito -> when (val puntos = remoto.puntos(autorizacion)) {
                    is ResultadoApi.Error -> mostrarError(puntos.mensaje)
                    is ResultadoApi.Exito -> {
                        puntosRemotos = puntos.valor
                        val seleccion = _uiState.value.granjaSeleccionada
                            ?.takeIf { id -> granjas.valor.any { it.id == id } }
                            ?: granjas.valor.firstOrNull()?.id
                        _uiState.update { it.copy(granjas = granjas.valor) }
                        mostrarGranjaRemota(seleccion)
                    }
                }
            }
        }
    }

    private fun mostrarGranjaRemota(granjaId: Int?) {
        _uiState.update {
            it.copy(granjaSeleccionada = granjaId,
                puntos = puntosRemotos.filter { punto -> punto.granjaId == granjaId },
                cargando = false)
        }
    }

    private fun mostrarError(mensaje: String) {
        _uiState.update { it.copy(cargando = false, error = mensaje) }
    }

    fun registrarMedicion(puntoId: Int, valor: Double, onCompleted: (Boolean) -> Unit) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                repository.registrarMedicion(puntoId, valor, usuarioId, granjasPermitidas)
            }
            _uiState.update {
                it.copy(
                    error = if (saved) null else "No se pudo guardar la medición. Verifica tu acceso al punto y el valor ingresado."
                )
            }
            onCompleted(saved)
        }
    }
}
