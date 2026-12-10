package com.example.medicindecloroenlnea.data.repository

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CancellationException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

internal interface ClimaApi {
    @GET("v1/forecast")
    suspend fun actual(
        @Query("latitude") latitud: Double,
        @Query("longitude") longitud: Double,
        @Query("current") variables: String = "temperature_2m,precipitation"
    ): PronosticoApi
}

internal class PronosticoApi(val current: ClimaActual?)
internal data class ClimaActual(
    @SerializedName("temperature_2m") val temperatura: Double?,
    val precipitation: Double?
)

internal class ClimaRepository(private val api: ClimaApi = crearApi()) {
    suspend fun actual(): ResultadoApi<ClimaActual> = try {
        val clima = api.actual(-33.45, -70.67).current
        if (clima?.temperatura?.isFinite() == true && clima.precipitation?.isFinite() == true) {
            ResultadoApi.Exito(clima)
        } else {
            noDisponible()
        }
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        noDisponible()
    }

    private fun noDisponible() = ResultadoApi.Error("Clima temporalmente no disponible.", reintentar = true)

    companion object {
        fun crearApi(url: String = "https://api.open-meteo.com/"): ClimaApi = Retrofit.Builder()
            .baseUrl(url)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ClimaApi::class.java)
    }
}
