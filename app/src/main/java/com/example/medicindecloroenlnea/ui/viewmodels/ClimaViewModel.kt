package com.example.medicindecloroenlnea.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.medicindecloroenlnea.data.repository.ClimaActual
import com.example.medicindecloroenlnea.data.repository.ClimaRepository
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class ClimaViewModel(private val repository: ClimaRepository) : ViewModel() {
    constructor() : this(ClimaRepository())

    private val _estado = MutableStateFlow<ResultadoApi<ClimaActual>?>(null)
    val estado = _estado.asStateFlow()

    fun cargar() {
        if (_estado.value is ResultadoApi.Exito) return
        viewModelScope.launch {
            _estado.value = repository.actual()
        }
    }
}
