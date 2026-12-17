package com.example.medicindecloroenlnea.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.GET
import retrofit2.http.Query

data class OpenMeteoResponse(
    val current: OpenMeteoCurrent?
)

data class OpenMeteoCurrent(
    @SerializedName("temperature_2m") val temperaturaCelsius: Double?,
    @SerializedName("relative_humidity_2m") val humedadRelativa: Int?,
    val precipitation: Double?,
    @SerializedName("weather_code") val codigo: Int?
)

interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun consultarClimaActual(
        @Query("latitude") latitud: Double,
        @Query("longitude") longitud: Double,
        @Query("current") variables: String =
            "temperature_2m,relative_humidity_2m,precipitation,weather_code",
        @Query("timezone") zonaHoraria: String = "auto"
    ): OpenMeteoResponse
}
