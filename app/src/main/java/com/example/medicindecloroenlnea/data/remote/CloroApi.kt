package com.example.medicindecloroenlnea.data.remote

import com.example.medicindecloroenlnea.BuildConfig
import com.example.medicindecloroenlnea.domain.model.DireccionDesviacion
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.Medicion
import com.example.medicindecloroenlnea.domain.model.PuntoMedicion
import com.example.medicindecloroenlnea.domain.model.RangoCloro
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.math.BigDecimal

internal interface CloroApi {
    @POST("api/v1/auth/login")
    suspend fun login(@Body request: LoginApi): SesionApi

    @POST("api/v1/auth/registro")
    suspend fun registrar(@Body request: RegistroApi): SesionApi

    @GET("api/v1/auth/granjas")
    suspend fun granjasRegistro(): List<Granja>

    @GET("api/v1/granjas")
    suspend fun granjas(@Header("Authorization") authorization: String): List<Granja>

    @GET("api/v1/puntos")
    suspend fun puntos(@Header("Authorization") authorization: String): List<PuntoApi>

    @GET("api/v1/mediciones")
    suspend fun historial(
        @Header("Authorization") authorization: String,
        @Query("puntoId") puntoId: Int
    ): List<MedicionApi>

    @POST("api/v1/mediciones")
    suspend fun guardarMedicion(
        @Header("Authorization") authorization: String,
        @Header("Idempotency-Key") solicitudId: String,
        @Body request: NuevaMedicionApi
    ): MedicionApi

    companion object {
        val instancia: CloroApi by lazy {
            check(BuildConfig.CLORO_API_URL.isNotBlank()) {
                "Configura la dirección HTTPS del servidor de cloro para esta compilación."
            }
            crear(BuildConfig.CLORO_API_URL)
        }

        fun crear(url: String): CloroApi = Retrofit.Builder()
            .baseUrl(url)
            .client(OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CloroApi::class.java)
    }
}

internal class LoginApi(val correo: String, val clave: String)
internal class RegistroApi(
    val nombre: String,
    val correo: String,
    val direccion: String,
    val clave: String,
    val rol: RolUsuario,
    val granjasIds: List<Int>
)

internal class SesionApi(val token: String, val usuario: UsuarioApi)

internal class UsuarioApi(
    val id: Long,
    val nombre: String,
    val correo: String,
    val direccion: String,
    val rol: RolUsuario,
    val granjasIds: List<Int>
) {
    fun perfil() = UsuarioUiState(
        id = id, nombre = nombre, correo = correo, direccion = direccion, rol = rol,
        granjasIds = granjasIds
    )
}

internal class PuntoApi(
    val id: Int,
    val granjaId: Int,
    val nombre: String,
    val codigo: String,
    val galpon: String,
    val tipo: String,
    val nivelActual: Double,
    val ultimaActualizacion: String,
    val criticoBajo: Double,
    val normalBajo: Double,
    val normalAlto: Double,
    val criticoAlto: Double
) {
    fun punto(): PuntoMedicion {
        val rango = RangoCloro(criticoBajo, normalBajo, normalAlto, criticoAlto)
        return PuntoMedicion(id, granjaId, nombre, nivelActual, rango.estado(nivelActual),
            ultimaActualizacion, codigo, galpon, tipo, rango)
    }
}

internal class NuevaMedicionApi(val puntoId: Int, val nivelCloroMgL: BigDecimal)

internal class MedicionApi(
    val id: Int,
    val puntoId: Int,
    val nivelCloroMgL: Double,
    val fechaHora: String,
    val estado: EstadoCloro,
    val direccion: DireccionDesviacion?,
    val registradaPor: String?
) {
    fun medicion() = Medicion(
        id, puntoId, nivelCloroMgL, fechaHora, estado, direccion, registradaPor = registradaPor
    )
}
