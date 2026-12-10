package com.example.medicindecloroenlnea.data.local

import android.content.Context
import java.math.BigDecimal
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class SolicitudesMedicion(context: Context) {
    private val preferencias = context.getSharedPreferences("solicitudes_medicion", Context.MODE_PRIVATE)

    suspend fun abrir(usuarioId: Long, puntoId: Int, valor: BigDecimal): SolicitudMedicion? =
        withContext(Dispatchers.IO) {
            val clave = "$usuarioId:$puntoId:$valor"
            val existente = preferencias.getString(clave, null)
            if (existente != null) return@withContext SolicitudMedicion(clave, existente)
            val id = UUID.randomUUID().toString()
            if (preferencias.edit().putString(clave, id).commit()) SolicitudMedicion(clave, id) else null
        }

    fun cerrar(solicitud: SolicitudMedicion) {
        if (preferencias.getString(solicitud.clave, null) == solicitud.id) {
            preferencias.edit().remove(solicitud.clave).apply()
        }
    }
}

internal class SolicitudMedicion(val clave: String, val id: String)
