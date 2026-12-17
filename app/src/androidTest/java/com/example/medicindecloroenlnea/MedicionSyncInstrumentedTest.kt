package com.example.medicindecloroenlnea

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.data.remote.ApiSyncStore
import com.example.medicindecloroenlnea.data.remote.CloroApiClient
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicionSyncInstrumentedTest {
    private lateinit var context: Context
    private lateinit var database: CloroLocalDatabase
    private lateinit var syncStore: ApiSyncStore
    private lateinit var server: MockWebServer

    @Before
    fun prepararDependenciasAisladas() {
        context = TestPreferencesContext(InstrumentationRegistry.getInstrumentation().targetContext)
        database = CloroLocalDatabase.createForTesting(context, TEST_DATABASE_NAME)
        syncStore = ApiSyncStore(context)
        server = MockWebServer().apply { start() }
    }

    @After
    fun cerrarDependenciasAisladas() {
        server.shutdown()
        database.close()
        context.deleteDatabase(TEST_DATABASE_NAME)
        context.getSharedPreferences("cloro-api-auth", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("cloro-api-sync", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun responder(json: String, codigo: Int = 200) {
        server.enqueue(MockResponse().setResponseCode(codigo).setBody(json))
    }

    private val granja get() = """[{"id":51,"nombre":"${database.obtenerGranjas(listOf(1)).single().second}"}]"""

    @Test fun registroRemotoActualizaPerfilYRenuevaLaSesionLocal() {
        val cliente = CloroApiClient(context, server.url("/").toString())
        val repo = LocalCloroRepository(context, database, cliente, syncStore)
        fun registrar() = repo.registrarUsuario("Ana", "ana@example.com", "Avenida", "Prueba123", RolUsuario.AUDITOR, listOf(1))
        fun usuario(nombre: String, correo: String) =
            """{"id":25,"nombre":"$nombre","direccion":"Avenida","correo":"$correo","rol":"AUDITOR","granjasIds":[51],"telefono":"123"}"""
        responder(granja)
        responder("""{"token":"token1","usuario":${usuario("Ana", "ana@example.com")}}""", 201)
        responder(granja)
        val perfil = requireNotNull(registrar())
        assertEquals("token1", cliente.tokenStore.sesion?.token)
        responder(usuario("Ana Ruiz", "ana@example.com"))
        val actualizado = repo.actualizarPerfilRemoto(" Ana Ruiz ", "Avenida", "123")
        assertEquals(perfil.id, actualizado.id)
        assertEquals("Ana Ruiz", actualizado.nombre)
        assertEquals("123", actualizado.telefono)
        responder("""{"token":"token2","usuario":${usuario("Ana Ruiz", "otra@example.com")}}""")
        val renovado = repo.actualizarCredencialesRemoto("Prueba123", "otra@example.com", "Nueva1234")
        assertEquals("token2", cliente.tokenStore.sesion?.token)
        assertEquals(renovado, database.autenticar("otra@example.com", "Nueva1234"))
        assertNull(database.autenticar("ana@example.com", "Prueba123"))
        responder("", 403)
        assertThrows(java.io.IOException::class.java) { repo.actualizarPerfilRemoto("Otra", "Avenida", null) }
        responder("", 409)
        assertThrows(java.io.IOException::class.java) { repo.actualizarCredencialesRemoto("Nueva1234", "otra@example.com", null) }
        assertEquals("token2", cliente.tokenStore.sesion?.token)
    }

    @Test fun registroRechazadoNoCreaUsuarioNiGuardaSesion() {
        val cliente = CloroApiClient(context, server.url("/").toString())
        val repo = LocalCloroRepository(context, database, cliente, syncStore)
        fun alta() = repo.registrarUsuario("Ana", "ana@example.com", "Patio", "Clave1234", RolUsuario.OPERARIO, listOf(1))
        responder("[]")
        assertThrows(IllegalStateException::class.java) { alta() }
        responder("", 503)
        assertThrows(java.io.IOException::class.java) { alta() }
        responder(granja)
        responder("", 409)
        assertNull(alta())
        for (status in listOf(401, 403, 422)) {
            responder(granja)
            responder("", status)
            assertThrows(IllegalStateException::class.java) { alta() }
        }
        assertNull(cliente.tokenStore.sesion)
        assertNull(database.autenticar("ana@example.com", "Clave1234"))
    }

    @Test fun reintentaAccionYConciliaCierreEnConflictoSinDuplicarEnvios() {
        val cliente = CloroApiClient(context, server.url("/").toString())
        val repo = LocalCloroRepository(context, database, cliente, syncStore)
        val ids = listOf(1)
        val op = database.registrarUsuario("Operario", "op@example.com", "A", "Clave1234", RolUsuario.OPERARIO, ids)!!
        val sup = database.registrarUsuario("Supervisor", "sup@example.com", "A", "Clave1234", RolUsuario.SUPERVISOR, ids)!!
        assertTrue(database.registrarMedicion(1, 1.0, op.id))
        val medicion = database.obtenerMediciones(1, ids, soloPendientes = true).single()
        assertTrue(database.vincularMedicionRemota(medicion.id, 700))
        val alerta = database.obtenerAlertasParaSincronizar(ids).single { it.medicionId == medicion.id }
        assertTrue(database.registrarAccion(alerta.id, "Ajuste de dosis", "content://prueba", sup.nombre, sup.id, ids))
        val accion = database.obtenerAccionesParaSincronizar(ids, sup.id).single()
        cliente.tokenStore.guardar("token", sup.id)
        fun enviar() = repo.sincronizarPendientesRemotos(ids, sup.id)
        val abierta = """{"id":81,"puntoId":20,"medicionId":700,"atendida":false,"tieneAccion":false}"""
        responder("", 503)
        assertEquals(false, enviar())
        responder(granja)
        responder("[$abierta]")
        responder("", 500)
        assertEquals(false, enviar())
        assertEquals(false, syncStore.isActionSynced(accion.id))
        val solicitud = syncStore.actionRequestId(accion.id)
        responder(granja)
        responder("[$abierta]")
        responder("""{"id":87}""", 201)
        assertTrue(enviar())
        assertTrue(syncStore.isActionSynced(accion.id))
        assertTrue(database.registrarMedicion(1, 4.0, op.id))
        assertTrue(database.cerrarAlerta(alerta.id, sup.id))
        responder(granja)
        responder("[$abierta]")
        responder("", 409)
        responder(abierta.replace("false", "true"))
        assertTrue(enviar())
        assertTrue(syncStore.isAlertClosedRemotely(alerta.id))
        val total = server.requestCount
        assertTrue(enviar())
        assertEquals(total, server.requestCount)
        val envios = List(total) { server.takeRequest() }.filter { it.method == "POST" && it.path.orEmpty().endsWith("/acciones") }
        assertEquals(2, envios.size)
        envios.forEach { assertTrue(it.body.readUtf8().contains(requireNotNull(solicitud))) }
    }

    @Test
    fun actualizaEnBackendUnaMedicionSincronizadaYPublicaUnaNueva() {
        val operator = database.registrarUsuario(
            "Operario test",
            "operario@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.OPERARIO,
            listOf(1)
        )!!
        assertTrue(database.registrarMedicion(1, 4.7, operator.id))
        val existing = database.obtenerMediciones(1, listOf(1), soloPendientes = true).single()
        database.marcarMedicionSincronizada(existing.id, existing.revision)
        assertTrue(database.actualizarMedicion(existing.id, 4.8, operator.id, listOf(1)))
        assertTrue(syncStore.markMeasurementSynced(existing.id, REMOTE_MEASUREMENT_ID))
        assertTrue(database.registrarMedicion(1, 4.9, operator.id))
        val otroOperario = database.registrarUsuario(
            "Otro operario", "otro@test.local", "Granja", "clave-segura", RolUsuario.OPERARIO, listOf(1)
        )!!
        assertTrue(database.registrarMedicion(1, 4.6, otroOperario.id))
        val newMeasurement = database.obtenerMediciones(1, listOf(1), soloPendientes = true, usuarioSyncId = operator.id)
            .first { it.id != existing.id }

        server.enqueue(MockResponse().setResponseCode(200).setBody("""[{"id":1,"nombre":"Granja de demostraci\u00f3n 1"}]"""))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":101,"granjaId":1,"nombre":"Punto 1","codigo":"P-01","nivelActual":4.12,
                    "criticoBajo":2,"normalBajo":3,"normalAlto":5,"criticoAlto":6}]"""
            )
        )
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":$REMOTE_MEASUREMENT_ID}"""))
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"id":$CREATED_REMOTE_ID}"""))

        val repository = LocalCloroRepository(
            context,
            database,
            CloroApiClient(context, server.url("/").toString()),
            syncStore
        )
        CloroApiClient(context, server.url("/").toString()).tokenStore.guardar("test-token", operator.id)

        assertTrue(repository.sincronizarPendientesRemotos(listOf(1), operator.id))

        assertEquals("GET", requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)).method)
        assertEquals("GET", requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)).method)
        val updateRequest = requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS))
        assertEquals("PUT", updateRequest.method)
        assertEquals("/api/v1/mediciones/$REMOTE_MEASUREMENT_ID", updateRequest.path)
        assertTrue(updateRequest.body.readUtf8().contains("\"nivelCloroMgL\":4.8"))
        val createRequest = requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS))
        assertEquals("POST", createRequest.method)
        assertEquals("/api/v1/mediciones", createRequest.path)
        assertEquals(CREATED_REMOTE_ID, database.idMedicionRemota(newMeasurement.id))
        assertEquals(0, database.contarPendientesSincronizacion(listOf(1), operator.id))
        assertEquals(1, database.contarPendientesSincronizacion(listOf(1), otroOperario.id))
    }

    @Test
    fun iniciaSesionConUnSupervisorQueSoloExisteEnElServidor() {
        server.enqueue(MockResponse().setBody(
            """{"token":"test-token","tipo":"Bearer","usuario":{"id":101,"nombre":"Supervisora",
                "correo":"supervisora@test.local","direccion":"Granja","rol":"SUPERVISOR","granjasIds":[2]}}"""
        ))
        server.enqueue(MockResponse().setBody("""[{"id":2,"nombre":"Granja El Roble"}]"""))
        val cliente = CloroApiClient(context, server.url("/").toString())
        val repository = LocalCloroRepository(context, database, cliente, syncStore)

        val perfil = requireNotNull(repository.autenticar("supervisora@test.local", "clave-segura"))

        assertEquals(RolUsuario.SUPERVISOR, perfil.rol)
        assertEquals(1, perfil.granjasIds.size)
        assertEquals(listOf("Granja El Roble"), database.obtenerGranjas(perfil.granjasIds).map { it.second })
        assertEquals(perfil.granjasIds, database.obtenerGranjasUsuario(perfil.id))
        assertTrue(perfil.granjasIds.none { it in listOf(1, 2, 3) })
        assertEquals(perfil, database.autenticar(perfil.correo, "clave-segura"))
        assertEquals(perfil.id, cliente.tokenStore.sesion?.usuarioId)
        assertEquals("/api/v1/auth/login", requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)).path)
        assertEquals("Bearer test-token", requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)).getHeader("Authorization"))
    }

    @Test
    fun iniciaSesionConAdministradorYConservaSusGranjasAutorizadas() {
        server.enqueue(MockResponse().setBody(
            """{"token":"admin-token","tipo":"Bearer","usuario":{"id":102,"nombre":"Admin QA",
                "correo":"admin@test.local","direccion":"QA","rol":"ADMINISTRADOR","granjasIds":[1,2]}}"""
        ))
        server.enqueue(MockResponse().setBody(
            """[{"id":1,"nombre":"Granja Los Aromos"},{"id":2,"nombre":"Granja El Roble"}]"""
        ))
        val cliente = CloroApiClient(context, server.url("/").toString())
        val repository = LocalCloroRepository(context, database, cliente, syncStore)

        val perfil = requireNotNull(repository.autenticar("admin@test.local", "clave-segura"))

        assertEquals(RolUsuario.ADMINISTRADOR, perfil.rol)
        assertEquals(2, perfil.granjasIds.size)
        assertEquals(setOf("Granja Los Aromos", "Granja El Roble"), database.obtenerGranjas(perfil.granjasIds).map { it.second }.toSet())
        assertEquals(perfil.granjasIds, database.obtenerGranjasUsuario(perfil.id))
        assertTrue(perfil.granjasIds.none { it in listOf(1, 2, 3) })
        assertEquals(perfil.id, cliente.tokenStore.sesion?.usuarioId)
    }

    @Test
    fun credencialesRechazadasNoIntentanRegistrarLaCuentaLocal() {
        val perfil = requireNotNull(database.registrarUsuario(
            "Operario", "pendiente@test.local", "Granja", "clave-segura", RolUsuario.OPERARIO, listOf(1)
        ))
        server.enqueue(MockResponse().setResponseCode(401))
        val cliente = CloroApiClient(context, server.url("/").toString())
        val repository = LocalCloroRepository(context, database, cliente, syncStore)

        assertNull(repository.autenticar(perfil.correo, "clave-segura"))
        assertNull(cliente.tokenStore.sesion)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun modoRemotoNoAceptaUnaCuentaLocalCuandoFallaElServidor() {
        val cliente = CloroApiClient(context, server.url("/").toString())
        val repository = LocalCloroRepository(context, database, cliente, syncStore)
        val perfil = requireNotNull(repository.registrarUsuario(
            "Operario", "local@test.local", "Granja", "clave-segura", RolUsuario.OPERARIO,
            listOf(1), modoDemostracion = true
        ))
        server.enqueue(MockResponse().setResponseCode(404))

        assertThrows(IllegalStateException::class.java) {
            repository.autenticar(perfil.correo, "clave-segura")
        }
        assertEquals(perfil, database.autenticar(perfil.correo, "clave-segura"))
        assertNull(cliente.tokenStore.sesion)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun descargaHistorialDelPuntoSinDuplicarloNiPisarUnaEdicionPendiente() {
        val operario = requireNotNull(database.registrarUsuario(
            "Operario", "historial@test.local", "Granja", "clave-segura", RolUsuario.OPERARIO, listOf(1)
        ))
        val cliente = CloroApiClient(context, server.url("/").toString())
        cliente.tokenStore.guardar("test-token", operario.id)
        val repository = LocalCloroRepository(context, database, cliente, syncStore)
        val cantidadInicial = database.obtenerMediciones(1).size

        fun responderHistorial(nivel: Double) {
            server.enqueue(MockResponse().setBody("""[{"id":1,"nombre":"Granja de demostraci\u00f3n 1"}]"""))
            server.enqueue(MockResponse().setBody(
                """[{"id":101,"granjaId":1,"nombre":"Punto 1","codigo":"P-01","nivelActual":4.12,
                    "criticoBajo":2,"normalBajo":3,"normalAlto":5,"criticoAlto":6}]"""
            ))
            server.enqueue(MockResponse().setBody(
                """[{"id":9001,"puntoId":101,"nivelCloroMgL":$nivel,"fechaHora":"2026-01-05T12:00:00"},
                    {"id":9002,"puntoId":102,"nivelCloroMgL":4.3,"fechaHora":"2026-01-05T12:00:00"}]"""
            ))
        }

        responderHistorial(4.2)
        repository.refrescarHistorialRemoto(1, operario.id)
        val guardada = database.obtenerMediciones(1).single { database.idMedicionRemota(it.id) == 9001L }
        assertTrue(guardada.sincronizada)
        assertEquals(cantidadInicial + 1, database.obtenerMediciones(1).size)
        assertEquals("Bearer test-token", requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)).getHeader("Authorization"))
        assertEquals("/api/v1/puntos", requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)).path)
        assertEquals("/api/v1/mediciones?puntoId=101", requireNotNull(server.takeRequest(5, java.util.concurrent.TimeUnit.SECONDS)).path)

        assertTrue(database.actualizarMedicion(guardada.id, 4.7, operario.id, listOf(1)))
        responderHistorial(4.3)
        repository.refrescarHistorialRemoto(1, operario.id)
        assertEquals(cantidadInicial + 1, database.obtenerMediciones(1).size)
        val pendiente = database.obtenerMediciones(1, soloPendientes = true).single()
        assertEquals(guardada.id, pendiente.id)
        assertEquals(4.7, pendiente.valor, 0.0)
    }

    private class TestPreferencesContext(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getSharedPreferences(name: String, mode: Int) =
            super.getSharedPreferences("test-$name", mode)
    }

    private companion object {
        const val TEST_DATABASE_NAME = "medicion-sync-instrumented-test.db"
        const val REMOTE_MEASUREMENT_ID = 7001L
        const val CREATED_REMOTE_ID = 7002L
    }
}
