package com.example.medicindecloroenlnea.data.remote

import com.example.medicindecloroenlnea.BuildConfig
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT

data class PerfilEditado(val nombre: String, val direccion: String)
data class ClaveActual(val clave: String)
data class CodigoCuenta(val codigo: String)
data class Recuperacion(val correo: String, val codigo: String, val claveNueva: String)

interface CuentaApi {
    @POST("api/v1/auth/login")
    suspend fun identificar(@Body datos: ApiLoginRequest): ApiAuthResponse

    @PUT("api/v1/usuarios/perfil")
    suspend fun editar(@Header("Authorization") token: String, @Body perfil: PerfilEditado): ApiUsuario

    @POST("api/v1/usuarios/perfil/codigo-recuperacion")
    suspend fun generar(@Header("Authorization") token: String, @Body clave: ClaveActual): CodigoCuenta

    @POST("api/v1/auth/recuperar-clave")
    suspend fun recuperar(@Body solicitud: Recuperacion): Unit
}

enum class OperacionCuenta { EDITAR, GENERAR, RECUPERAR }

fun validarCuenta(operacion: OperacionCuenta, correo: String, clave: String,
                  codigo: String, nombre: String, direccion: String): String? = when {
    !Regex("""[^@\s]+@[^@\s]+\.[^@\s]+""").matches(correo.trim()) -> "Revisa el correo."
    clave.isBlank() || clave.toByteArray().size > 72 -> "Ingresa una contraseña de hasta 72 bytes."
    operacion == OperacionCuenta.RECUPERAR && clave.length < 8 -> "Usa al menos 8 caracteres."
    operacion == OperacionCuenta.RECUPERAR && !Regex("[A-Za-z0-9_-]{32}").matches(codigo.trim()) ->
        "Revisa el código de 32 caracteres."
    operacion == OperacionCuenta.EDITAR && nombre.trim().length !in 1..120 -> "Revisa el nombre (1 a 120 caracteres)."
    operacion == OperacionCuenta.EDITAR && direccion.trim().length !in 1..180 -> "Revisa la dirección (1 a 180 caracteres)."
    else -> null
}

class CuentaRemota(private val api: CuentaApi) {
    // Reconfirmar la identidad sin reemplazar el token de la sesión activa.
    suspend fun autorizar(correo: String, clave: String): String =
        "Bearer " + api.identificar(ApiLoginRequest(correo.trim(), clave)).token

    suspend fun editar(correo: String, clave: String, perfil: PerfilEditado): ApiUsuario =
        api.editar(autorizar(correo, clave), perfil)

    suspend fun generar(correo: String, clave: String): String =
        api.generar(autorizar(correo, clave), ClaveActual(clave)).codigo

    suspend fun recuperar(datos: Recuperacion) = api.recuperar(datos)

    companion object {
        private val retrofit by lazy {
            Retrofit.Builder().baseUrl(BuildConfig.API_BASE_URL)
                .addConverterFactory(GsonConverterFactory.create()).build()
        }
        val instancia by lazy { CuentaRemota(retrofit.create(CuentaApi::class.java)) }
        val administracion by lazy { retrofit.create(AdministracionApi::class.java) }
    }
}
