package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.remote.ApiLoginRequest
import com.example.medicindecloroenlnea.data.remote.ApiAccionRequest
import com.example.medicindecloroenlnea.data.remote.ApiCredencialesRequest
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

    @Test
    fun editarMedicionUsaElIdOriginalYConservaElPunto() {
        val request = api.actualizarMedicion(19L, ApiMedicionRequest(8L, 3.25, "2026-12-16T12:35:00")).request()
        assertEquals("PUT", request.method)
        assertEquals("/api/v1/mediciones/19", request.url.encodedPath)
        assertEquals(8L, json(request)["puntoId"].asLong)
        assertEquals(3.25, json(request)["nivelCloroMgL"].asDouble, 0.000001)
    }

    @Test
    fun accionCorrectivaConservaLaClaveEnElReintento() {
        val body = ApiAccionRequest("Revisar dosificación", "accion-qa")
        val request = api.registrarAccion(12L, body).request()
        val retry = api.registrarAccion(12L, body).request()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/alertas/12/acciones", request.url.encodedPath)
        assertEquals("accion-qa", json(request)["clientRequestId"].asString)
        assertEquals(json(request), json(retry))
    }

    @Test
    fun cierreYConsultaDeAlertasUsanRutasSeparadas() {
        val listado = api.alertas().request()
        val detalle = api.alerta(12L).request()
        val cierre = api.cerrarAlerta(12L).request()
        assertEquals("GET", listado.method)
        assertEquals("/api/v1/alertas", listado.url.encodedPath)
        assertEquals("/api/v1/alertas/12", detalle.url.encodedPath)
        assertEquals("PUT", cierre.method)
        assertEquals("/api/v1/alertas/12/cerrar", cierre.url.encodedPath)
    }

    @Test
    fun credencialesNoSeEnvíanComoDatosDelPerfil() {
        val request = api.actualizarCredenciales(ApiCredencialesRequest("Actual123", null, "Nueva1234")).request()
        assertEquals("PUT", request.method)
        assertEquals("/api/v1/usuarios/perfil/credenciales", request.url.encodedPath)
        assertEquals("Actual123", json(request)["claveActual"].asString)
        assertEquals("Nueva1234", json(request)["claveNueva"].asString)
    }

    @Test
    fun listadoDePuntosUsaLaRutaDeLaApi() {
        val request = api.puntos().request()
        assertEquals("GET", request.method)
        assertEquals("/api/v1/puntos", request.url.encodedPath)
    }
}
