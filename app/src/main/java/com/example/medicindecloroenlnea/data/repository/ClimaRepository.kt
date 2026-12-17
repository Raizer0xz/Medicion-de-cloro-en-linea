package com.example.medicindecloroenlnea.data.repository

import android.content.Context
import com.example.medicindecloroenlnea.data.remote.OpenMeteoApi
import com.example.medicindecloroenlnea.domain.model.ClimaActual
import com.example.medicindecloroenlnea.domain.model.CoordenadasClima
import com.google.gson.JsonParseException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class ClimaRepository(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun obtenerUbicacion(): CoordenadasClima? = CoordenadasClima.parse(
        preferences.getString(KEY_LATITUDE, "").orEmpty(),
        preferences.getString(KEY_LONGITUDE, "").orEmpty()
    )

    fun guardarUbicacion(coordenadas: CoordenadasClima) {
        preferences.edit()
            .putString(KEY_LATITUDE, coordenadas.latitud.toString())
            .putString(KEY_LONGITUDE, coordenadas.longitud.toString())
            .apply()
    }

    suspend fun consultar(coordenadas: CoordenadasClima): ClimaActual {
        val current = api.consultarClimaActual(
            coordenadas.latitud,
            coordenadas.longitud
        ).current ?: throw JsonParseException("La respuesta de Open-Meteo no contiene datos actuales.")
        return ClimaActual(
            temperaturaCelsius = current.temperaturaCelsius
                ?: throw JsonParseException("Falta la temperatura en la respuesta de Open-Meteo."),
            humedadRelativa = current.humedadRelativa
                ?: throw JsonParseException("Falta la humedad en la respuesta de Open-Meteo."),
            precipitacionMm = current.precipitation
                ?: throw JsonParseException("Falta la precipitación en la respuesta de Open-Meteo."),
            codigo = current.codigo
                ?: throw JsonParseException("Falta el estado del tiempo en la respuesta de Open-Meteo.")
        )
    }

    private val api: OpenMeteoApi by lazy {
        Retrofit.Builder()
            .baseUrl(API_BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenMeteoApi::class.java)
    }

    private companion object {
        const val API_BASE_URL = "https://api.open-meteo.com/"
        const val PREFERENCES_NAME = "cloro-weather-location"
        const val KEY_LATITUDE = "latitude"
        const val KEY_LONGITUDE = "longitude"
    }
}
