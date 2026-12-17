package com.example.medicindecloroenlnea.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.medicindecloroenlnea.data.repository.ClimaRepository
import com.example.medicindecloroenlnea.domain.model.ClimaActual
import com.example.medicindecloroenlnea.domain.model.CoordenadasClima
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException

data class ClimaUiState(
    val ubicacion: CoordenadasClima? = null,
    val clima: ClimaActual? = null,
    val cargando: Boolean = false,
    val error: String? = null,
    val errorUbicacion: String? = null
)

class ClimaViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ClimaRepository(application)
    private val _uiState = MutableStateFlow(
        ClimaUiState(ubicacion = repository.obtenerUbicacion())
    )
    val uiState: StateFlow<ClimaUiState> = _uiState.asStateFlow()

    init {
        if (_uiState.value.ubicacion != null) actualizarClima()
    }

    fun configurarUbicacion(latitud: String, longitud: String): Boolean {
        val ubicacion = CoordenadasClima.parse(latitud, longitud)
        if (ubicacion == null) {
            _uiState.update {
                it.copy(errorUbicacion = "Ingresa una latitud entre -90 y 90 y una longitud entre -180 y 180.")
            }
            return false
        }
        repository.guardarUbicacion(ubicacion)
        _uiState.update {
            it.copy(ubicacion = ubicacion, errorUbicacion = null, error = null)
        }
        actualizarClima()
        return true
    }

    fun actualizarClima() {
        val ubicacion = _uiState.value.ubicacion ?: run {
            _uiState.update { it.copy(error = "Configura la ubicación fija de la granja.") }
            return
        }
        _uiState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val clima = withContext(Dispatchers.IO) { repository.consultar(ubicacion) }
                _uiState.update { it.copy(clima = clima, cargando = false, error = null) }
            } catch (error: IOException) {
                _uiState.update {
                    it.copy(
                        cargando = false,
                        error = "No se pudo consultar Open-Meteo. Revisa la conexión e inténtalo nuevamente."
                    )
                }
            } catch (error: HttpException) {
                _uiState.update {
                    it.copy(cargando = false, error = "Open-Meteo respondió con HTTP ${error.code()}.")
                }
            } catch (error: JsonParseException) {
                _uiState.update {
                    it.copy(cargando = false, error = "Open-Meteo devolvió una respuesta de clima incompleta.")
                }
            }
        }
    }
}
