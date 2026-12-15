package com.example.medicindecloroenlnea.data.remote

import retrofit2.http.*

data class PuntoServidor(
    val id: Long? = null,
    val granjaId: Long,
    val nombre: String,
    val codigo: String,
    val galpon: String,
    val tipo: String,
    val densidad: String,
    val ubicacion: String? = null,
    val criticoBajo: Double? = null,
    val normalBajo: Double? = null,
    val normalAlto: Double? = null,
    val criticoAlto: Double? = null
) {
    fun valido() = granjaId > 0 && nombre.trim().length in 1..100 &&
        codigo.trim().length in 1..30 && galpon.trim().length in 1..100 &&
        tipo.trim().length in 1..50 && densidad.trim().length in 1..50
}

interface AdministracionApi {
    @GET("api/v1/granjas")
    suspend fun granjas(@Header("Authorization") token: String): List<ApiGranja>

    @GET("api/v1/puntos")
    suspend fun puntos(@Header("Authorization") token: String): List<PuntoServidor>

    @POST("api/v1/puntos")
    suspend fun crear(@Header("Authorization") token: String, @Body punto: PuntoServidor): PuntoServidor

    @PUT("api/v1/puntos/{id}")
    suspend fun editar(@Header("Authorization") token: String, @Path("id") id: Long,
                       @Body punto: PuntoServidor): PuntoServidor

    @DELETE("api/v1/puntos/{id}")
    suspend fun eliminar(@Header("Authorization") token: String, @Path("id") id: Long): Unit

    @POST("api/v1/auth/registro")
    suspend fun registrar(@Header("Authorization") token: String, @Body datos: ApiRegistroRequest): ApiAuthResponse
}
