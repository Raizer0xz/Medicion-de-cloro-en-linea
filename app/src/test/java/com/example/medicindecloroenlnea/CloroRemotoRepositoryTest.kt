package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.remote.CloroApi
import com.example.medicindecloroenlnea.data.repository.CloroRemotoRepository
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.data.repository.normalizarNivelCloro
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.google.gson.JsonParser
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue

class CloroRemotoRepositoryTest {
    private val servidor = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val llamadas = LinkedBlockingQueue<Llamada>()
    private val api = CloroApi.crear("http://127.0.0.1:${servidor.address.port}/")
    private val repository = CloroRemotoRepository { api }

    @After
    fun detenerServidor() {
        servidor.stop(0)
    }

    @Test
    fun loginPuntosRegistroDeMedicionEHistorialUsanElContratoDeLaApi() = runTest {
        responder("/api/v1/auth/login") { _ -> 200 to """
            {"token":"token-de-prueba","usuario":{"id":4,"nombre":"Operaria",
            "correo":"operaria@example.com","direccion":"Calle 1","rol":"OPERARIO","granjasIds":[7]}}
        """ }
        responder("/api/v1/granjas") { _ -> 200 to """[{"id":7,"nombre":"Los Aromos"}]""" }
        responder("/api/v1/puntos") { _ -> 200 to """
            [{"id":8,"granjaId":7,"nombre":"Estanque","codigo":"EST-1","galpon":"Central",
            "tipo":"Estanque","nivelActual":5.5,"ultimaActualizacion":"2026-12-09T12:30:00",
            "criticoBajo":2.0,"normalBajo":3.0,"normalAlto":5.0,"criticoAlto":6.0}]
        """ }
        val medicion = """
            {"id":14,"puntoId":8,"nivelCloroMgL":1.251,"fechaHora":"2026-12-09T12:35:00",
            "estado":"CRITICO","direccion":"INSUFICIENTE","registradaPor":"operaria@example.com"}
        """.trimIndent()
        responder("/api/v1/mediciones") { solicitud ->
            if (solicitud.metodo == "POST") 201 to medicion else 200 to "[$medicion]"
        }
        servidor.start()

        val sesion = (repository.iniciarSesion(" operaria@example.com ", "clave") as ResultadoApi.Exito).valor
        assertEquals(RolUsuario.OPERARIO, sesion.usuario.perfil().rol)
        assertEquals(listOf(7), sesion.usuario.perfil().granjasIds)
        val granjas = (repository.granjas(sesion.token) as ResultadoApi.Exito).valor
        assertEquals("Los Aromos", granjas.single().nombre)
        val puntos = (repository.puntos(sesion.token) as ResultadoApi.Exito).valor
        assertEquals(EstadoCloro.ADVERTENCIA, puntos.single().estado)

        val valor = requireNotNull(normalizarNivelCloro(1.2506))
        val guardada = (repository.guardarMedicion(sesion.token, 8, valor, "clave-solicitud") as ResultadoApi.Exito).valor
        val historial = (repository.historial(sesion.token, 8) as ResultadoApi.Exito).valor
        assertEquals(guardada, historial.single())
        assertEquals(EstadoCloro.CRITICO, guardada.estado)

        val login = llamadas.remove()
        assertEquals("POST", login.metodo)
        assertEquals("operaria@example.com", JsonParser.parseString(login.cuerpo).asJsonObject["correo"].asString)
        assertNull(login.autorizacion)
        val granjasConsultadas = llamadas.remove()
        val puntosConsultados = llamadas.remove()
        val post = llamadas.remove()
        val get = llamadas.remove()
        listOf(granjasConsultadas, puntosConsultados, post, get).forEach {
            assertEquals("Bearer token-de-prueba", it.autorizacion)
        }
        assertEquals("clave-solicitud", post.idempotencia)
        val cuerpo = JsonParser.parseString(post.cuerpo).asJsonObject
        assertEquals(8, cuerpo["puntoId"].asInt)
        assertEquals(valor, cuerpo["nivelCloroMgL"].asBigDecimal)
        assertEquals("puntoId=8", get.consulta)
    }

    @Test
    fun distingueCredencialesPermisosYFallosReintentables() = runTest {
        responder("/api/v1/auth/login") { _ -> 401 to "{}" }
        responder("/api/v1/granjas") { _ -> 403 to "{}" }
        responder("/api/v1/puntos") { _ -> 503 to "{}" }
        servidor.start()

        assertEquals(ResultadoApi.Error("Correo o contraseña incorrectos.", reintentar = true),
            repository.iniciarSesion("operaria@example.com", "incorrecta"))
        assertEquals(ResultadoApi.Error("Tu cuenta no tiene permiso para esta operación.", reintentar = true),
            repository.granjas("token"))
        assertTrue((repository.puntos("token") as ResultadoApi.Error).reintentar)
        servidor.stop(0)
        assertTrue((repository.historial("token", 8) as ResultadoApi.Error).reintentar)
    }

    @Test
    fun validaElRangoAntesDeEnviar() {
        assertNull(normalizarNivelCloro(Double.NaN))
        assertNull(normalizarNivelCloro(-0.1))
        assertNull(normalizarNivelCloro(20.01))
        assertEquals("0.000", normalizarNivelCloro(0.0)?.toPlainString())
        assertEquals("20.000", normalizarNivelCloro(20.0)?.toPlainString())
    }

    private fun responder(ruta: String, respuesta: (Llamada) -> Pair<Int, String>) {
        servidor.createContext(ruta) { exchange ->
            val llamada = Llamada(
                exchange.requestMethod,
                exchange.requestHeaders.getFirst("Authorization"),
                exchange.requestHeaders.getFirst("Idempotency-Key"),
                exchange.requestURI.rawQuery,
                exchange.requestBody.use { it.readBytes().decodeToString() }
            )
            llamadas.add(llamada)
            val (estado, contenido) = respuesta(llamada)
            val bytes = contenido.encodeToByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(estado, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
    }

    private data class Llamada(
        val metodo: String,
        val autorizacion: String?,
        val idempotencia: String?,
        val consulta: String?,
        val cuerpo: String
    )
}
