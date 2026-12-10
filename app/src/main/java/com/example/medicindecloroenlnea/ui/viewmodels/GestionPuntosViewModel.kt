package com.example.medicindecloroenlnea.ui.viewmodels

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medicindecloroenlnea.data.remote.PuntoRequestApi
import com.example.medicindecloroenlnea.data.repository.CloroRemotoRepository
import com.example.medicindecloroenlnea.data.repository.GestionPuntosRepository
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.PuntoMedicion
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GestionPuntosUiState(
    val granjas: List<Granja> = emptyList(),
    val puntos: List<PuntoMedicion> = emptyList(),
    val cargando: Boolean = true,
    val sinPermiso: Boolean = false,
    val mensaje: String? = null,
    val guardando: Boolean = false,
    val error: String? = null
)

class GestionPuntosViewModel internal constructor(
    application: Application,
    private val remoto: CloroRemotoRepository,
    repositorioLocal: () -> GestionPuntosRepository = { GestionPuntosRepository(application) }
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, CloroRemotoRepository())

    private val repository by lazy(repositorioLocal)
    private val _uiState = MutableStateFlow(GestionPuntosUiState())
    val uiState: StateFlow<GestionPuntosUiState> = _uiState.asStateFlow()

    private var jobDatos: Job? = null
    private var usuario = UsuarioUiState()
    private var token: String? = null
    private var operacion: Job? = null

    fun configurar(usuarioActual: UsuarioUiState, tokenApi: String? = null) {
        if (usuario == usuarioActual && token == tokenApi && jobDatos != null) return
        usuario = usuarioActual
        token = tokenApi
        jobDatos?.cancel()
        operacion?.cancel()
        val puedeAdministrar =
            usuarioActual.id != null &&
                ((tokenApi == null && usuarioActual.rol == RolUsuario.SUPERVISOR) ||
                    usuarioActual.rol == RolUsuario.JEFATURA)
        if (!puedeAdministrar) {
            _uiState.value = GestionPuntosUiState(cargando = false, sinPermiso = true)
            return
        }
        if (tokenApi != null) {
            _uiState.value = GestionPuntosUiState()
            recargarRemoto()
            return
        }

        val granjasPermitidas = usuarioActual.granjasIds.distinct()
        _uiState.value = GestionPuntosUiState(cargando = true)
        jobDatos = viewModelScope.launch {
            combine(
                repository.observarGranjas(granjasPermitidas),
                repository.observarPuntos(granjasPermitidas)
            ) { farms, points ->
                _uiState.update {
                    it.copy(granjas = farms, puntos = points, cargando = false)
                }
            }.catch { error ->
                _uiState.update {
                    it.copy(
                        cargando = false,
                        error = "No se pudieron cargar los puntos: " +
                            (error.localizedMessage ?: "error de base de datos.")
                    )
                }
            }.collect {}
        }
    }

    fun guardar(
        puntoId: Int?,
        granjaId: Int,
        nombre: String,
        codigo: String,
        galpon: String,
        tipo: String,
        nivelInicialTexto: String,
        onCompleted: (Boolean) -> Unit
    ) {
        val autorizacion = token
        if (autorizacion != null) {
            guardarRemoto(autorizacion, puntoId, granjaId, nombre, codigo, galpon, tipo, onCompleted)
            return
        }
        val nivelInicial = if (puntoId == null) nivelInicialTexto.replace(',', '.').toDoubleOrNull() else 0.0
        if (puntoId == null && (nivelInicial == null || !nivelInicial.isFinite() || nivelInicial !in 0.0..20.0)) {
            _uiState.update {
                it.copy(error = "Ingresa un nivel inicial entre 0 y 20 mg/L.", mensaje = null)
            }
            onCompleted(false)
            return
        }

        viewModelScope.launch {
            val result = ejecutarOperacion {
                if (puntoId == null) {
                    repository.crearPunto(
                        usuario.id,
                        usuario.rol,
                        usuario.granjasIds,
                        granjaId,
                        nombre,
                        codigo,
                        galpon,
                        tipo,
                        requireNotNull(nivelInicial)
                    )
                } else {
                    repository.actualizarPunto(
                        usuario.id,
                        usuario.rol,
                        usuario.granjasIds,
                        puntoId,
                        nombre,
                        codigo,
                        galpon,
                        tipo
                    )
                }
            }
            _uiState.update {
                it.copy(
                    mensaje = result.mensaje.takeIf { result.exitoso },
                    error = result.mensaje.takeUnless { result.exitoso }
                )
            }
            onCompleted(result.exitoso)
        }
    }

    fun eliminar(puntoId: Int) {
        val autorizacion = token
        if (autorizacion != null) {
            ejecutarRemoto("Punto eliminado.", {}) { remoto.eliminarPunto(autorizacion, puntoId) }
            return
        }
        viewModelScope.launch {
            val result = ejecutarOperacion {
                repository.eliminarPunto(
                    usuario.id,
                    usuario.rol,
                    usuario.granjasIds,
                    puntoId
                )
            }
            _uiState.update {
                it.copy(
                    mensaje = result.mensaje.takeIf { result.exitoso },
                    error = result.mensaje.takeUnless { result.exitoso }
                )
            }
        }
    }

    fun recargarRemoto() {
        val autorizacion = token ?: return
        if (_uiState.value.sinPermiso) return
        jobDatos?.cancel()
        _uiState.update { it.copy(cargando = true, error = null) }
        jobDatos = viewModelScope.launch {
            val granjas = remoto.granjas(autorizacion)
            if (granjas is ResultadoApi.Error) {
                _uiState.update { it.copy(cargando = false, error = granjas.mensaje) }
                return@launch
            }
            val puntos = remoto.puntos(autorizacion)
            _uiState.update {
                when (puntos) {
                    is ResultadoApi.Error -> it.copy(cargando = false, error = puntos.mensaje)
                    is ResultadoApi.Exito -> it.copy(cargando = false,
                        granjas = (granjas as ResultadoApi.Exito).valor, puntos = puntos.valor)
                }
            }
        }
    }

    private fun guardarRemoto(
        autorizacion: String,
        puntoId: Int?,
        granjaId: Int,
        nombre: String,
        codigo: String,
        galpon: String,
        tipo: String,
        onCompleted: (Boolean) -> Unit
    ) {
        val anterior = _uiState.value.puntos.firstOrNull { it.id == puntoId }
        if (nombre.isBlank() || nombre.trim().length > 100 || codigo.trim().length > 30 ||
            galpon.trim().length > 100 || tipo.trim().length > 50 ||
            (puntoId != null && anterior == null)) {
            _uiState.update { it.copy(error = "Revisa el nombre, código, galpón y tipo del punto.", mensaje = null) }
            onCompleted(false)
            return
        }
        val rango = anterior?.rango
        val datos = PuntoRequestApi(
            granjaId, nombre.trim(), codigo.trim(), galpon.trim(), tipo.trim(),
            anterior?.ubicacion, anterior?.densidad ?: "Sin especificar",
            rango?.criticoBajo, rango?.normalBajo, rango?.normalAlto, rango?.criticoAlto
        )
        ejecutarRemoto("Punto guardado.", onCompleted) { remoto.guardarPunto(autorizacion, anterior, datos) }
    }

    private fun ejecutarRemoto(
        mensaje: String,
        onCompleted: (Boolean) -> Unit,
        solicitud: suspend () -> ResultadoApi<*>
    ) {
        if (operacion?.isActive == true || _uiState.value.sinPermiso) return
        _uiState.update { it.copy(guardando = true, error = null, mensaje = null) }
        operacion = viewModelScope.launch {
            when (val resultado = solicitud()) {
                is ResultadoApi.Error -> {
                    _uiState.update { it.copy(guardando = false, error = resultado.mensaje) }
                    onCompleted(false)
                }
                is ResultadoApi.Exito -> {
                    _uiState.update { it.copy(guardando = false, mensaje = mensaje) }
                    recargarRemoto()
                    onCompleted(true)
                }
            }
        }
    }

    private suspend fun ejecutarOperacion(
        operation: suspend () -> com.example.medicindecloroenlnea.data.repository.ResultadoGestionPuntos
    ) = try {
        operation()
    } catch (error: SQLiteException) {
        com.example.medicindecloroenlnea.data.repository.ResultadoGestionPuntos(
            exitoso = false,
            mensaje = "Error de base de datos: ${error.localizedMessage ?: "operación no completada."}"
        )
    } catch (error: IllegalStateException) {
        com.example.medicindecloroenlnea.data.repository.ResultadoGestionPuntos(
            exitoso = false,
            mensaje = error.localizedMessage ?: "No se pudo completar la operación."
        )
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensaje = null, error = null) }
    }
}
