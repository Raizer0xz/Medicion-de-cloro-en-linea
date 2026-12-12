package com.example.medicindecloroenlnea.data.remote

import com.example.medicindecloroenlnea.BuildConfig
import android.content.Context
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

data class ApiGranja(val id: Long, val nombre: String)

data class ApiPunto(
    val id: Long,
    val granjaId: Long,
    val nombre: String,
    val codigo: String,
    val nivelActual: Double,
    val criticoBajo: Double,
    val normalBajo: Double,
    val normalAlto: Double,
    val criticoAlto: Double
)

data class ApiUsuario(
    val id: Long,
    val nombre: String,
    val correo: String,
    val direccion: String,
    val rol: String,
    val granjasIds: List<Long>
)

data class ApiAuthResponse(val token: String, val tipo: String, val usuario: ApiUsuario)

data class ApiRegistroRequest(
    val nombre: String,
    val correo: String,
    val direccion: String,
    val clave: String,
    val rol: String,
    val granjasIds: List<Long>
)

data class ApiLoginRequest(val correo: String, val clave: String)

data class ApiMedicionRequest(val puntoId: Long, val nivelCloroMgL: Double, val fechaHora: String? = null)

data class ApiMedicionResponse(val id: Long)

data class ApiAccionRequest(
    val descripcion: String,
    val clientRequestId: String? = null
)

data class ApiAccionResponse(val id: Long)

data class ApiAlerta(
    val id: Long,
    val puntoId: Long,
    val medicionId: Long,
    val atendida: Boolean,
    val tieneAccion: Boolean
)

interface CloroApi {
    @GET("api/v1/auth/granjas")
    fun granjasDisponibles(): retrofit2.Call<List<ApiGranja>>

    @POST("api/v1/auth/registro")
    fun registrar(@Body request: ApiRegistroRequest): retrofit2.Call<ApiAuthResponse>

    @POST("api/v1/auth/login")
    fun iniciarSesion(@Body request: ApiLoginRequest): retrofit2.Call<ApiAuthResponse>

    @GET("api/v1/granjas")
    fun misGranjas(@Header("Authorization") authorization: String): retrofit2.Call<List<ApiGranja>>

    @GET("api/v1/puntos")
    fun puntos(): retrofit2.Call<List<ApiPunto>>

    @POST("api/v1/mediciones")
    fun registrarMedicion(@Body request: ApiMedicionRequest): retrofit2.Call<ApiMedicionResponse>

    @PUT("api/v1/mediciones/{id}")
    fun actualizarMedicion(
        @Path("id") id: Long,
        @Body request: ApiMedicionRequest
    ): retrofit2.Call<ApiMedicionResponse>

    @GET("api/v1/alertas")
    fun alertas(): retrofit2.Call<List<ApiAlerta>>

    @GET("api/v1/alertas/{alertaId}")
    fun alerta(@Path("alertaId") alertaId: Long): retrofit2.Call<ApiAlerta>

    @POST("api/v1/alertas/{alertaId}/acciones")
    fun registrarAccion(
        @Path("alertaId") alertaId: Long,
        @Body request: ApiAccionRequest
    ): retrofit2.Call<ApiAccionResponse>

    @PUT("api/v1/alertas/{alertaId}/cerrar")
    fun cerrarAlerta(@Path("alertaId") alertaId: Long): retrofit2.Call<ApiAlerta>
}

class ApiTokenStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("cloro-api-auth", Context.MODE_PRIVATE)

    var token: String?
        get() = preferences.getString("jwt", null)
        set(value) {
            preferences.edit().apply {
                if (value == null) remove("jwt") else putString("jwt", value)
            }.apply()
        }
}

class CloroApiClient(
    context: Context,
    private val baseUrl: String = BuildConfig.API_BASE_URL
) {
    val tokenStore = ApiTokenStore(context)
    val configurado = baseUrl.isNotBlank()

    val service: CloroApi by lazy {
        val authInterceptor = Interceptor { chain ->
            val request = chain.request().newBuilder().apply {
                tokenStore.token?.let { header("Authorization", "Bearer $it") }
            }.build()
            chain.proceed(request)
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .build()
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(CloroApi::class.java)
    }
}
