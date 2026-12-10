package com.example.medicindecloroenlnea.ui.viewmodels

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medicindecloroenlnea.data.local.AlertaLocal
import com.example.medicindecloroenlnea.data.local.EvidenciaAccionLocal
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.data.repository.CloroRemotoRepository
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.domain.model.Accion
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

data class AlertasUiState(
    val alertas: List<AlertaLocal> = emptyList(),
    val rol: RolUsuario = RolUsuario.OPERARIO,
    val pendientesSincronizacion: Int = 0,
    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val error: String? = null
)

class AlertasViewModel internal constructor(
    application: Application,
    private val remoto: CloroRemotoRepository,
    repositorioLocal: () -> LocalCloroRepository
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, CloroRemotoRepository(), { LocalCloroRepository(application) })

    private val repository by lazy(repositorioLocal)
    private val _uiState = MutableStateFlow(AlertasUiState())
    val uiState: StateFlow<AlertasUiState> = _uiState.asStateFlow()

    private var usuarioId: Long? = null
    private var nombreUsuario: String = ""
    private var granjasPermitidas: List<Int> = emptyList()
    private var jobAlertas: Job? = null
    private var jobPendientes: Job? = null
    private var token: String? = null
    private var jobOperacion: Job? = null
    private val actualizarAcciones = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    private val solicitudes = mutableMapOf<Pair<Long, String>, String>()

    fun configurarUsuario(
        id: Long?,
        nombre: String,
        rol: RolUsuario,
        granjas: List<Int>,
        tokenApi: String? = null
    ) {
        usuarioId = id
        nombreUsuario = nombre
        granjasPermitidas = granjas
        jobAlertas?.cancel()
        jobPendientes?.cancel()
        if (token != tokenApi) {
            jobOperacion?.cancel()
            solicitudes.clear()
            _uiState.value = AlertasUiState()
        }
        token = tokenApi
        _uiState.update { it.copy(rol = rol, cargando = true) }
        if (tokenApi != null) {
            recargar()
            return
        }
        jobAlertas = viewModelScope.launch {
            repository.obtenerAlertasLocales().collect { alerts ->
                _uiState.update {
                    it.copy(
                        alertas = alerts.filter { alert -> alert.granjaId in granjas },
                        cargando = false
                    )
                }
            }
        }
        jobPendientes = viewModelScope.launch {
            repository.obtenerPendientesSincronizacion(granjas).collect { count ->
                _uiState.update { it.copy(pendientesSincronizacion = count) }
            }
        }
    }

    fun obtenerAcciones(alertaId: Long): Flow<List<Accion>> {
        val autorizacion = token ?: return repository.obtenerAcciones(alertaId)
        return flow {
            suspend fun cargar() {
                val resultado = remoto.acciones(autorizacion, alertaId)
                if (resultado is ResultadoApi.Exito) emit(resultado.valor)
            }
            cargar()
            actualizarAcciones.collect { if (it == alertaId) cargar() }
        }
    }

    fun recargar() {
        val autorizacion = token ?: return
        jobAlertas?.cancel()
        _uiState.update { it.copy(cargando = it.alertas.isEmpty(), error = null) }
        jobAlertas = viewModelScope.launch {
            when (val resultado = remoto.alertas(autorizacion)) {
                is ResultadoApi.Exito -> _uiState.update { it.copy(alertas = resultado.valor, cargando = false) }
                is ResultadoApi.Error -> _uiState.update { it.copy(error = resultado.mensaje, cargando = false) }
            }
        }
    }

    fun guardarEvidencia(
        uri: Uri? = null,
        bitmap: Bitmap? = null,
        onCompleted: (String?, String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val path = withContext(Dispatchers.IO) {
                    when {
                        uri != null -> EvidenciaAccionLocal.guardar(getApplication(), uri)
                        bitmap != null -> EvidenciaAccionLocal.guardar(getApplication(), bitmap)
                        else -> null
                    }
                }
                onCompleted(path, null)
            } catch (error: IOException) {
                onCompleted(null, error.message ?: "No se pudo guardar la fotografía.")
            } catch (error: SecurityException) {
                onCompleted(null, "No hay permiso para leer la imagen seleccionada.")
            }
        }
    }

    fun registrarAccion(
        alertaId: Long,
        descripcion: String,
        fotoUri: String?,
        onCompleted: (Boolean) -> Unit
    ) {
        val autorizacion = token
        if (autorizacion != null) {
            val texto = descripcion.trim()
            if (texto.isEmpty() || texto.length > 1000) {
                _uiState.update { it.copy(error = "Describe la acción en hasta 1000 caracteres.") }
                onCompleted(false)
                return
            }
            val clave = alertaId to texto
            ejecutarRemoto(onCompleted) {
                val solicitud = solicitudes.getOrPut(clave) { UUID.randomUUID().toString() }
                remoto.guardarAccion(autorizacion, alertaId, texto, solicitud).also { resultado ->
                    if (resultado is ResultadoApi.Exito) {
                        solicitudes.remove(clave)
                        actualizarAcciones.emit(alertaId)
                    }
                }
            }
            return
        }
        val id = usuarioId ?: return onCompleted(false)
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                repository.registrarAccion(
                    alertaId,
                    descripcion,
                    fotoUri,
                    nombreUsuario,
                    id,
                    granjasPermitidas
                )
            }
            onCompleted(saved)
        }
    }

    fun cerrarAlerta(alertaId: Long, onCompleted: (Boolean) -> Unit) {
        val autorizacion = token
        if (autorizacion != null) {
            ejecutarRemoto(onCompleted) { remoto.cerrarAlerta(autorizacion, alertaId) }
            return
        }
        val id = usuarioId ?: return onCompleted(false)
        viewModelScope.launch {
            val closed = withContext(Dispatchers.IO) { repository.cerrarAlerta(alertaId, id) }
            onCompleted(closed)
        }
    }

    private fun ejecutarRemoto(
        onCompleted: (Boolean) -> Unit,
        operacion: suspend () -> ResultadoApi<*>
    ) {
        if (jobOperacion?.isActive == true) return
        if (_uiState.value.rol !in setOf(RolUsuario.SUPERVISOR, RolUsuario.JEFATURA)) {
            onCompleted(false)
            return
        }
        _uiState.update { it.copy(guardando = true, error = null) }
        jobOperacion = viewModelScope.launch {
            when (val resultado = operacion()) {
                is ResultadoApi.Exito -> {
                    _uiState.update { it.copy(guardando = false) }
                    recargar()
                    onCompleted(true)
                }
                is ResultadoApi.Error -> {
                    _uiState.update { it.copy(guardando = false, error = resultado.mensaje) }
                    onCompleted(false)
                }
            }
        }
    }
}
