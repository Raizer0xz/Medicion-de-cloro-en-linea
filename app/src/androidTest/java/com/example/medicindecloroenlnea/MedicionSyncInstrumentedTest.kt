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
        val seededMeasurement = database.obtenerMediciones(1, listOf(1)).first()
        assertTrue(database.actualizarMedicion(seededMeasurement.id, 4.8, operator.id, listOf(1)))
        assertTrue(syncStore.markMeasurementSynced(seededMeasurement.id, REMOTE_MEASUREMENT_ID))
        assertTrue(database.registrarMedicion(1, 4.9, operator.id))
        val newMeasurement = database.obtenerMediciones(1, listOf(1), soloPendientes = true)
            .first { it.id != seededMeasurement.id }

        server.enqueue(MockResponse().setResponseCode(200).setBody("""[{"id":1,"nombre":"Granja Los Aromos"}]"""))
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
        CloroApiClient(context, server.url("/").toString()).tokenStore.token = "test-token"

        assertTrue(repository.sincronizarPendientesRemotos(listOf(1)))

        assertEquals("GET", server.takeRequest().method)
        assertEquals("GET", server.takeRequest().method)
        val updateRequest = server.takeRequest()
        assertEquals("PUT", updateRequest.method)
        assertEquals("/api/v1/mediciones/$REMOTE_MEASUREMENT_ID", updateRequest.path)
        assertTrue(updateRequest.body.readUtf8().contains("\"nivelCloroMgL\":4.8"))
        val createRequest = server.takeRequest()
        assertEquals("POST", createRequest.method)
        assertEquals("/api/v1/mediciones", createRequest.path)
        assertEquals(CREATED_REMOTE_ID, syncStore.remoteMeasurementId(newMeasurement.id))
        assertEquals(0, database.contarPendientesSincronizacion(listOf(1)))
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
