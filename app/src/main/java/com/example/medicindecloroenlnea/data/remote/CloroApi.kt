package com.example.medicindecloroenlnea.data.remote

import com.example.medicindecloroenlnea.BuildConfig
import android.content.Context
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Multipart
import retrofit2.http.Part
import okhttp3.MultipartBody
import okhttp3.ResponseBody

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
    val granjasIds: List<Long>,
    val telefono: String? = null,
    val fotoPerfilDisponible: Boolean = false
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
data class ApiPerfilRequest(val nombre: String, val direccion: String, val telefono: String?)
data class ApiCredencialesRequest(val claveActual: String, val correoNuevo: String?, val claveNueva: String?)

data class ApiMedicionRequest(val puntoId: Long, val nivelCloroMgL: Double, val fechaHora: String? = null)

data class ApiMedicionResponse(val id: Long)

data class ApiMedicionHistorial(
    val id: Long,
    val puntoId: Long,
    val nivelCloroMgL: Double?,
    val fechaHora: String?
)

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

    @PUT("api/v1/usuarios/perfil")
    fun actualizarPerfil(@Body request: ApiPerfilRequest): retrofit2.Call<ApiUsuario>

    @PUT("api/v1/usuarios/perfil/credenciales")
    fun actualizarCredenciales(@Body request: ApiCredencialesRequest): retrofit2.Call<ApiAuthResponse>

    @Multipart
    @PUT("api/v1/usuarios/perfil/foto")
    fun actualizarFotoPerfil(@Part archivo: MultipartBody.Part): retrofit2.Call<Void>

    @retrofit2.http.GET("api/v1/usuarios/perfil/foto")
    fun fotoPerfil(): retrofit2.Call<ResponseBody>

    @retrofit2.http.DELETE("api/v1/usuarios/perfil/foto")
    fun eliminarFotoPerfil(): retrofit2.Call<Void>

    @GET("api/v1/granjas")
    fun misGranjas(@Header("Authorization") authorization: String): retrofit2.Call<List<ApiGranja>>

    @GET("api/v1/puntos")
    fun puntos(): retrofit2.Call<List<ApiPunto>>

    @POST("api/v1/mediciones")
    fun registrarMedicion(
        @Header("Idempotency-Key") requestId: String,
        @Body request: ApiMedicionRequest
    ): retrofit2.Call<ApiMedicionResponse>

    @GET("api/v1/mediciones")
    fun historial(@Query("puntoId") puntoId: Long): retrofit2.Call<List<ApiMedicionHistorial>>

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

data class ApiSesion(val usuarioId: Long, val token: String)

class ApiTokenStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("cloro-api-auth", Context.MODE_PRIVATE)

    val sesion: ApiSesion?
        get() {
            val values = preferences.all
            val usuarioId = values["usuarioId"] as? Long ?: return null
            val token = values["jwt"] as? String ?: return null
            return ApiSesion(usuarioId, token)
        }

    fun guardar(token: String, usuarioId: Long) {
        preferences.edit().putString("jwt", token).putLong("usuarioId", usuarioId).apply()
    }

    fun cerrar() {
        preferences.edit().remove("jwt").remove("usuarioId").apply()
    }
}

class CloroApiClient(
    context: Context,
    private val baseUrl: String = BuildConfig.API_BASE_URL
) {
    val tokenStore = ApiTokenStore(context)
    val configurado = baseUrl.isNotBlank()

    private val client = OkHttpClient()
    private val retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val service: CloroApi by lazy { retrofit.create(CloroApi::class.java) }

    fun paraSesion(sesion: ApiSesion): CloroApi {
        val autenticado = client.newBuilder().addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Authorization", "Bearer ${sesion.token}")
                .build()
            chain.proceed(request)
        }.build()
        return retrofit.newBuilder().client(autenticado).build().create(CloroApi::class.java)
    }
}
