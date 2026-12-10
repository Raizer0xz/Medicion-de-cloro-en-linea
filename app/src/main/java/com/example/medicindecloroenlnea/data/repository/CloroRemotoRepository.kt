package com.example.medicindecloroenlnea.data.repository

import com.example.medicindecloroenlnea.data.remote.CloroApi
import com.example.medicindecloroenlnea.data.remote.LoginApi
import com.example.medicindecloroenlnea.data.remote.NuevaMedicionApi
import com.example.medicindecloroenlnea.data.remote.RegistroApi
import com.example.medicindecloroenlnea.data.remote.SesionApi
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.Medicion
import com.example.medicindecloroenlnea.domain.model.PuntoMedicion
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import retrofit2.HttpException
import com.google.gson.JsonParseException
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.CancellationException

internal class CloroRemotoRepository(private val api: () -> CloroApi = { CloroApi.instancia }) {
    suspend fun iniciarSesion(correo: String, clave: String) = consultar(credenciales = true) {
        api().login(LoginApi(correo.trim(), clave))
    }

    suspend fun registrar(usuario: UsuarioUiState): ResultadoApi<SesionApi> = consultar {
        api().registrar(RegistroApi(usuario.nombre.trim(), usuario.correo.trim(), usuario.direccion.trim(),
            usuario.clave, usuario.rol, usuario.granjasIds))
    }

    suspend fun granjasRegistro(): ResultadoApi<List<Granja>> = consultar { api().granjasRegistro() }

    suspend fun granjas(token: String): ResultadoApi<List<Granja>> = consultar {
        api().granjas("Bearer $token")
    }

    suspend fun puntos(token: String): ResultadoApi<List<PuntoMedicion>> = consultar {
        api().puntos("Bearer $token").map { it.punto() }
    }

    suspend fun historial(token: String, puntoId: Int): ResultadoApi<List<Medicion>> = consultar {
        api().historial("Bearer $token", puntoId).map { it.medicion() }
    }

    suspend fun guardarMedicion(
        token: String,
        puntoId: Int,
        nivel: BigDecimal,
        solicitudId: String
    ): ResultadoApi<Medicion> {
        if (nivel.signum() < 0 || nivel > BigDecimal.valueOf(20) || nivel.scale() > 3) {
            return ResultadoApi.Error("Ingresa un valor entre 0 y 20 mg/L.")
        }
        return consultar {
            api().guardarMedicion("Bearer $token", solicitudId, NuevaMedicionApi(puntoId, nivel)).medicion()
        }
    }

    private suspend fun <T> consultar(
        credenciales: Boolean = false,
        solicitud: suspend () -> T
    ): ResultadoApi<T> = try {
        ResultadoApi.Exito(solicitud())
    } catch (error: HttpException) {
        ResultadoApi.Error(
            when (error.code()) {
                400 -> "El servidor rechazó los datos enviados. Revisa el formulario."
                401 -> if (credenciales) "Correo o contraseña incorrectos." else "La sesión venció. Vuelve a iniciar sesión."
                403 -> "Tu cuenta no tiene permiso para esta operación."
                404 -> "El registro solicitado ya no está disponible."
                409 -> "La solicitud entra en conflicto con un registro existente."
                else -> "El servidor no pudo responder. Intenta de nuevo."
            },
            reintentar = error.code() >= 500 || error.code() in setOf(401, 403, 408, 429)
        )
    } catch (_: IOException) {
        ResultadoApi.Error("No se pudo conectar con el servidor. Revisa tu conexión e intenta de nuevo.", reintentar = true)
    } catch (error: CancellationException) {
        throw error
    } catch (_: JsonParseException) {
        ResultadoApi.Error("La respuesta del servidor tiene un formato inválido.", reintentar = true)
    } catch (_: IllegalArgumentException) {
        ResultadoApi.Error("El servidor devolvió datos inválidos.", reintentar = true)
    } catch (error: IllegalStateException) {
        ResultadoApi.Error(error.message ?: "No se pudo leer la respuesta del servidor.", reintentar = true)
    }
}

internal fun normalizarNivelCloro(nivel: Double): BigDecimal? =
    nivel.takeIf { it.isFinite() && it in 0.0..20.0 }
        ?.let { BigDecimal.valueOf(it).setScale(3, RoundingMode.HALF_UP) }

internal sealed interface ResultadoApi<out T> {
    data class Exito<T>(val valor: T) : ResultadoApi<T>
    data class Error(val mensaje: String, val reintentar: Boolean = false) : ResultadoApi<Nothing>
}
