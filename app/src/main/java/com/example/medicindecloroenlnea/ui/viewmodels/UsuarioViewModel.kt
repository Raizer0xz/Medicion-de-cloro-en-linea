package com.example.medicindecloroenlnea.ui.viewmodels

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.UsuarioErrores
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.domain.model.ValidacionUsuario
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.IOException

class UsuarioViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = LocalCloroRepository(application)
    val granjasDisponibles = repository.obtenerGranjas()
    private val _uiState = MutableStateFlow(UsuarioUiState())
    val uiState: StateFlow<UsuarioUiState> = _uiState.asStateFlow()

    private val _errores = MutableStateFlow(UsuarioErrores())
    val errores: StateFlow<UsuarioErrores> = _errores.asStateFlow()

    private var intentoDeEnvio = false
    private var operacionEnCurso = false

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

    fun registrarUsuario(modoDemostracion: Boolean = false, onCompleted: (Boolean, String?) -> Unit) {
        if (operacionEnCurso) return
        if (!validarFormulario()) {
            onCompleted(false, null)
            return
        }
        val user = _uiState.value
        operacionEnCurso = true
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    repository.registrarUsuario(
                        user.nombre,
                        user.correo,
                        user.direccion,
                        user.clave,
                        user.rol,
                        user.granjasIds,
                        modoDemostracion
                    )
                } to null
            } catch (error: SQLiteException) {
                null to "No se pudo guardar la cuenta por un error de base de datos."
            } catch (error: IOException) {
                null to (error.localizedMessage ?: "No se pudo conectar con el servidor de registro.")
            } catch (error: IllegalStateException) {
                null to (error.localizedMessage ?: "No se pudo guardar la cuenta.")
            } finally {
                operacionEnCurso = false
            }
            if (result.first != null) cargarPerfil(requireNotNull(result.first))
            onCompleted(result.first != null, result.second)
        }
    }

    fun iniciarSesion(
        correo: String,
        clave: String,
        modoDemostracion: Boolean = false,
        onCompleted: (Boolean, String?) -> Unit
    ) {
        if (operacionEnCurso) return
        operacionEnCurso = true
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { repository.autenticar(correo, clave, modoDemostracion) } to null
            } catch (error: SQLiteException) {
                null to "No se pudo consultar la cuenta por un error de base de datos."
            } catch (error: IOException) {
                null to (error.localizedMessage ?: "No se pudo conectar con el servidor de autenticación.")
            } catch (error: IllegalStateException) {
                null to (error.localizedMessage ?: "No se pudo consultar la cuenta.")
            } finally {
                operacionEnCurso = false
            }
            if (result.first != null) cargarPerfil(requireNotNull(result.first))
            onCompleted(result.first != null, result.second)
        }
    }

    fun cerrarSesion() {
        repository.cerrarSesion()
        _uiState.value = UsuarioUiState()
        _errores.value = UsuarioErrores()
        intentoDeEnvio = false
    }

    fun guardarPerfil(nombre: String, direccion: String, telefono: String, onCompleted: (Boolean, String?) -> Unit) {
        if (operacionEnCurso) return
        operacionEnCurso = true
        viewModelScope.launch {
            val result = try { withContext(Dispatchers.IO) { repository.actualizarPerfilRemoto(nombre, direccion, telefono) } to null }
            catch (error: IOException) { null to (error.localizedMessage ?: "No se pudo guardar el perfil en el servidor.") }
            catch (error: IllegalStateException) { null to (error.localizedMessage ?: "No se pudo guardar el perfil.") }
            finally { operacionEnCurso = false }
            result.first?.let(::cargarPerfil)
            onCompleted(result.first != null, result.second)
        }
    }

    fun cambiarCredenciales(claveActual: String, correoNuevo: String, claveNueva: String, onCompleted: (Boolean, String?) -> Unit) {
        if (operacionEnCurso) return
        if (claveActual.isBlank() || (correoNuevo.isBlank() && claveNueva.isBlank())) {
            onCompleted(false, "Ingresa la contraseña actual y un correo o contraseña nuevos.")
            return
        }
        if (claveNueva.isNotBlank() && claveNueva.toByteArray(Charsets.UTF_8).size > 72) {
            onCompleted(false, "La contraseña supera el límite seguro de 72 bytes.")
            return
        }
        operacionEnCurso = true
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { repository.actualizarCredencialesRemoto(claveActual, correoNuevo, claveNueva) } to null
            } catch (error: IOException) { null to (error.localizedMessage ?: "No se pudieron cambiar las credenciales.") }
            catch (error: IllegalStateException) { null to (error.localizedMessage ?: "No se pudieron cambiar las credenciales.") }
            finally { operacionEnCurso = false }
            result.first?.let(::cargarPerfil)
            onCompleted(result.first != null, result.second)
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
                telefono = user.telefono.orEmpty(),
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
