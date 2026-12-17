package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.remote.ApiLoginRequest
import com.example.medicindecloroenlnea.data.remote.ApiMedicionRequest
import com.example.medicindecloroenlnea.data.remote.ApiPerfilRequest
import com.example.medicindecloroenlnea.data.remote.CloroApi
import com.google.gson.JsonParser
import okhttp3.Request
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Recupera los casos de contrato HTTP de feat/cobertura-eft para la interfaz
 * actual CloroApi. request() construye la petición; no contacta ningún servidor.
 */
class CloroApiContratoTest {
    private val api = Retrofit.Builder()
        .baseUrl("https://example.invalid/")
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(CloroApi::class.java)

    private fun json(request: Request) = Buffer().let { buffer ->
        requireNotNull(request.body).writeTo(buffer)
        JsonParser.parseString(buffer.readUtf8()).asJsonObject
    }

    @Test
    fun loginUsaElContratoActual() {
        val request = api.iniciarSesion(ApiLoginRequest("qa@example.invalid", "clave-ficticia")).request()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/login", request.url.encodedPath)
        assertEquals("qa@example.invalid", json(request)["correo"].asString)
        assertNull(request.header("Authorization"))
    }

    @Test
    fun registroMedicionConservaClaveFechaYPunto() {
        val medicion = ApiMedicionRequest(8L, 1.251, "2026-12-16T12:35:00")
        val request = api.registrarMedicion("id-qa", medicion).request()
        val retry = api.registrarMedicion("id-qa", medicion).request()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/mediciones", request.url.encodedPath)
        assertEquals("id-qa", request.header("Idempotency-Key"))
        assertEquals(request.header("Idempotency-Key"), retry.header("Idempotency-Key"))
        assertEquals(json(request), json(retry))
        assertEquals(8L, json(request)["puntoId"].asLong)
        assertEquals(1.251, json(request)["nivelCloroMgL"].asDouble, 0.000001)
        assertEquals("2026-12-16T12:35:00", json(request)["fechaHora"].asString)
    }

    @Test
    fun historialYGranjasSeparanConsultaYAutorizacion() {
        val historial = api.historial(8L).request()
        val granjas = api.misGranjas("Bearer token-qa").request()
        assertEquals("GET", historial.method)
        assertEquals("/api/v1/mediciones", historial.url.encodedPath)
        assertEquals("8", historial.url.queryParameter("puntoId"))
        assertEquals("/api/v1/granjas", granjas.url.encodedPath)
        assertEquals("Bearer token-qa", granjas.header("Authorization"))
    }

    @Test
    fun editarPerfilPreservaElContratoDeBastIanYOmar() {
        val request = api.actualizarPerfil(ApiPerfilRequest("Ada", "Calle 2", null)).request()
        assertEquals("PUT", request.method)
        assertEquals("/api/v1/usuarios/perfil", request.url.encodedPath)
        assertEquals("Ada", json(request)["nombre"].asString)
        assertEquals("Calle 2", json(request)["direccion"].asString)
    }
}
