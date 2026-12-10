package com.example.medicindecloroenlnea.ui.viewmodels

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medicindecloroenlnea.BuildConfig
import com.example.medicindecloroenlnea.data.remote.SesionApi
import com.example.medicindecloroenlnea.data.repository.CloroRemotoRepository
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.UsuarioErrores
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.domain.model.ValidacionUsuario
import com.example.medicindecloroenlnea.domain.model.ValidacionFormulario
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class UsuarioViewModel internal constructor(
    application: Application,
    private val remoto: CloroRemotoRepository
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, CloroRemotoRepository())

    private val repository by lazy { LocalCloroRepository(application) }
    private val _token = MutableStateFlow<String?>(null)
    val token = _token.asStateFlow()

    private val _granjasRegistro = MutableStateFlow(GranjasRegistroUiState())
    val granjasRegistro = _granjasRegistro.asStateFlow()
    private var cargaGranjas: Job? = null
    private var operacionSesion: Job? = null
    private var operacionPerfil: Job? = null
    private val _perfil = MutableStateFlow(EdicionPerfilUiState())
    val perfil = _perfil.asStateFlow()
    private val _recuperacion = MutableStateFlow(RecuperacionUiState())
    val recuperacion = _recuperacion.asStateFlow()
    private var operacionRecuperacion: Job? = null
    private val _uiState = MutableStateFlow(UsuarioUiState())
    val uiState: StateFlow<UsuarioUiState> = _uiState.asStateFlow()

    private val _errores = MutableStateFlow(UsuarioErrores())
    val errores: StateFlow<UsuarioErrores> = _errores.asStateFlow()

    private var intentoDeEnvio = false

    fun cargarGranjasRegistro() {
        if (BuildConfig.CLORO_DEMO_LOCAL || cargaGranjas?.isActive == true) return
        _granjasRegistro.value = GranjasRegistroUiState(cargando = true)
        cargaGranjas = viewModelScope.launch {
            _granjasRegistro.value = when (val respuesta = remoto.granjasRegistro()) {
                is ResultadoApi.Exito -> {
                    actualizarEstado { usuario ->
                        val ids = respuesta.valor.map(Granja::id)
                        usuario.copy(granjasIds = usuario.granjasIds.filter { it in ids })
                    }
                    GranjasRegistroUiState(granjas = respuesta.valor)
                }
                is ResultadoApi.Error -> GranjasRegistroUiState(error = respuesta.mensaje)
            }
        }
    }

    fun actualizarNombre(nombre: String) = actualizarEstado { it.copy(nombre = nombre) }
    fun actualizarCorreo(correo: String) = actualizarEstado { it.copy(correo = correo) }
    fun actualizarClave(clave: String) = actualizarEstado { it.copy(clave = clave) }
    fun actualizarDireccion(direccion: String) = actualizarEstado { it.copy(direccion = direccion) }
    fun actualizarRol(rol: RolUsuario) = actualizarEstado { it.copy(rol = rol) }
    fun actualizarAceptaTerminos(acepta: Boolean) =
        actualizarEstado { it.copy(aceptaTerminos = acepta) }

    fun alternarGranja(granjaId: Int) = actualizarEstado { user ->
        val selected = if (granjaId in user.granjasIds) {
            user.granjasIds - granjaId
        } else {
            user.granjasIds + granjaId
        }
        user.copy(granjasIds = selected)
    }

    fun validarFormulario(): Boolean {
        intentoDeEnvio = true
        val errors = ValidacionUsuario.validar(_uiState.value)
        _errores.value = errors
        return !errors.tieneErrores()
    }

    fun registrarUsuario(onCompleted: (Boolean, String?) -> Unit) {
        if (!validarFormulario()) {
            onCompleted(false, null)
            return
        }
        val user = _uiState.value
        if (!BuildConfig.CLORO_DEMO_LOCAL) {
            autenticarRemoto({ remoto.registrar(user) }, onCompleted)
            return
        }
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    repository.registrarUsuario(
                        user.nombre,
                        user.correo,
                        user.direccion,
                        user.clave,
                        user.rol,
                        user.granjasIds
                    )
                } to null
            } catch (error: SQLiteException) {
                null to "No se pudo guardar la cuenta por un error de base de datos."
            } catch (error: IllegalStateException) {
                null to (error.localizedMessage ?: "No se pudo guardar la cuenta.")
            }
            if (result.first != null) cargarPerfil(requireNotNull(result.first))
            onCompleted(result.first != null, result.second)
        }
    }

    fun iniciarSesion(
        correo: String,
        clave: String,
        onCompleted: (Boolean, String?) -> Unit
    ) {
        if (!BuildConfig.CLORO_DEMO_LOCAL) {
            autenticarRemoto({ remoto.iniciarSesion(correo, clave) }, onCompleted)
            return
        }
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { repository.autenticar(correo, clave) } to null
            } catch (error: SQLiteException) {
                null to "No se pudo consultar la cuenta por un error de base de datos."
            } catch (error: IllegalStateException) {
                null to (error.localizedMessage ?: "No se pudo consultar la cuenta.")
            }
            if (result.first != null) cargarPerfil(requireNotNull(result.first))
            onCompleted(result.first != null, result.second)
        }
    }

    fun cerrarSesion() {
        operacionSesion?.cancel()
        operacionPerfil?.cancel()
        _perfil.value = EdicionPerfilUiState()
        operacionRecuperacion?.cancel()
        _recuperacion.value = RecuperacionUiState()
        _token.value = null
        _uiState.value = UsuarioUiState()
        _errores.value = UsuarioErrores()
        intentoDeEnvio = false
    }

    fun limpiarEdicionPerfil() {
        if (operacionPerfil?.isActive != true) _perfil.value = EdicionPerfilUiState()
    }

    fun limpiarRecuperacion() {
        if (operacionRecuperacion?.isActive != true) _recuperacion.value = RecuperacionUiState()
    }

    fun crearCodigoRecuperacion(clave: String) {
        val autorizacion = _token.value ?: return
        if (clave.isBlank() || clave.encodeToByteArray().size > 72) {
            _recuperacion.value = RecuperacionUiState(error = "Ingresa tu contraseña actual.")
            return
        }
        ejecutarRecuperacion {
            when (val resultado = remoto.crearCodigo(autorizacion, clave)) {
                is ResultadoApi.Exito -> RecuperacionUiState(codigo = resultado.valor)
                is ResultadoApi.Error -> RecuperacionUiState(error = resultado.mensaje)
            }
        }
    }

    fun recuperarClave(correo: String, codigo: String, clave: String) {
        val error = when {
            !ValidacionFormulario.validarCorreo(correo) -> ValidacionFormulario.MENSAJE_CORREO_INVALIDO
            !codigo.trim().matches(Regex("[A-Za-z0-9_-]{32}")) -> "Ingresa el código de recuperación completo."
            clave.isBlank() || clave.length < 8 || clave.encodeToByteArray().size > 72 ->
                "Ingresa una contraseña de al menos 8 caracteres y hasta 72 bytes."
            else -> null
        }
        if (error != null) {
            _recuperacion.value = RecuperacionUiState(error = error)
            return
        }
        ejecutarRecuperacion {
            when (val resultado = remoto.recuperarClave(correo, codigo, clave)) {
                is ResultadoApi.Exito -> RecuperacionUiState(completada = true)
                is ResultadoApi.Error -> RecuperacionUiState(error = resultado.mensaje)
            }
        }
    }

    private fun ejecutarRecuperacion(operacion: suspend () -> RecuperacionUiState) {
        if (operacionRecuperacion?.isActive == true) return
        _recuperacion.value = RecuperacionUiState(procesando = true)
        operacionRecuperacion = viewModelScope.launch { _recuperacion.value = operacion() }
    }

    fun guardarPerfil(nombre: String, direccion: String) {
        val autorizacion = _token.value ?: return
        if (operacionPerfil?.isActive == true) return
        val errores = EdicionPerfilUiState(
            errorNombre = "Ingresa un nombre de hasta 120 caracteres.".takeUnless { nombre.trim().length in 1..120 },
            errorDireccion = "Ingresa una dirección de hasta 180 caracteres.".takeUnless {
                direccion.trim().length in 1..180
            }
        )
        if (errores.errorNombre != null || errores.errorDireccion != null) {
            _perfil.value = errores
            return
        }
        _perfil.value = EdicionPerfilUiState(guardando = true)
        operacionPerfil = viewModelScope.launch {
            _perfil.value = when (val resultado = remoto.actualizarPerfil(autorizacion, nombre, direccion)) {
                is ResultadoApi.Exito -> {
                    _uiState.value = resultado.valor
                    EdicionPerfilUiState(guardado = true)
                }
                is ResultadoApi.Error -> EdicionPerfilUiState(errorServidor = resultado.mensaje)
            }
        }
    }

    private fun autenticarRemoto(
        solicitud: suspend () -> ResultadoApi<SesionApi>,
        onCompleted: (Boolean, String?) -> Unit
    ) {
        if (operacionSesion?.isActive == true) return
        operacionSesion = viewModelScope.launch {
            when (val resultado = solicitud()) {
                is ResultadoApi.Exito -> {
                    _uiState.value = resultado.valor.usuario.perfil()
                    _token.value = resultado.valor.token
                    onCompleted(true, null)
                }
                is ResultadoApi.Error -> onCompleted(false, resultado.mensaje)
            }
        }
    }

    private fun cargarPerfil(user: com.example.medicindecloroenlnea.data.local.UsuarioAutenticado) {
        _uiState.update {
            it.copy(
                id = user.id,
                nombre = user.nombre,
                correo = user.correo,
                clave = "",
                direccion = user.direccion,
                rol = user.rol,
                granjasIds = user.granjasIds
            )
        }
    }

    private fun actualizarEstado(transform: (UsuarioUiState) -> UsuarioUiState) {
        _uiState.update(transform)
        if (intentoDeEnvio) validarFormulario()
    }

}

data class GranjasRegistroUiState(
    val granjas: List<Granja> = emptyList(),
    val cargando: Boolean = false,
    val error: String? = null
)

data class EdicionPerfilUiState(
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val errorNombre: String? = null,
    val errorDireccion: String? = null,
    val errorServidor: String? = null
)

data class RecuperacionUiState(
    val procesando: Boolean = false,
    val codigo: String? = null,
    val completada: Boolean = false,
    val error: String? = null
)
