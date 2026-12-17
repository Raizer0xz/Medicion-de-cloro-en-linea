package com.example.medicindecloroenlnea

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.data.remote.ApiSyncStore
import com.example.medicindecloroenlnea.data.remote.CloroApiClient
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalCloroRepositoryInstrumentedTest {
    private lateinit var context: Context
    private lateinit var database: CloroLocalDatabase
    private lateinit var repository: LocalCloroRepository

    @Before
    fun prepararAlmacenamientoAislado() {
        context = TestPreferencesContext(InstrumentationRegistry.getInstrumentation().targetContext)
        context.deleteDatabase(TEST_DATABASE_NAME)
        database = CloroLocalDatabase.createForTesting(context, TEST_DATABASE_NAME)
        repository = LocalCloroRepository(
            context,
            database,
            CloroApiClient(context),
            ApiSyncStore(context)
        )
    }

    @After
    fun limpiarAlmacenamientoAislado() {
        database.close()
        context.deleteDatabase(TEST_DATABASE_NAME)
        context.getSharedPreferences("cloro-api-auth", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("cloro-api-sync", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun transformaDatosLocalesYPermiteElFlujoOfflineDeUnaAccion() = runBlocking {
        val operator = database.registrarUsuario(
            "Operario test",
            "operario@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.OPERARIO,
            listOf(1)
        )!!
        val supervisor = database.registrarUsuario(
            "Supervisor test",
            "supervisor@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.SUPERVISOR,
            listOf(1)
        )!!
        val auditor = database.registrarUsuario(
            "Auditor test",
            "auditor@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.AUDITOR,
            listOf(1)
        )!!

        assertEquals(1, repository.obtenerGranjas(listOf(1)).first().single().id)
        assertEquals(4, repository.obtenerPuntos(1, listOf(1)).first().size)
        assertEquals(5, repository.obtenerMediciones(1, listOf(1)).first().size)
        assertFalse(repository.registrarMedicion(1, 1.0, auditor.id, listOf(1)))
        assertTrue(repository.registrarMedicion(1, 1.0, operator.id, listOf(1)))
        assertEquals(EstadoCloro.CRITICO, repository.estadoMedicion(1, 1.0, listOf(1)))

        val alert = repository.obtenerAlertasLocales().first().first { it.puntoId == 1 && !it.atendida }
        assertFalse(repository.registrarAccion(alert.id, "Ajuste", null, "Operario", operator.id, listOf(1)))
        assertTrue(
            repository.registrarAccion(
                alert.id,
                "Ajuste de dosificación",
                "content://evidencia",
                supervisor.nombre,
                supervisor.id,
                listOf(1)
            )
        )
        assertEquals(1, repository.obtenerAcciones(alert.id).first().size)
        assertFalse(repository.cerrarAlerta(alert.id, operator.id))
        assertTrue(repository.registrarMedicion(1, 4.0, operator.id, listOf(1)))
        assertTrue(repository.cerrarAlerta(alert.id, supervisor.id))
        assertTrue(repository.obtenerAlertas().first().single { it.id.toLong() == alert.id }.atendida)
        assertEquals(2, repository.obtenerPendientesSincronizacion(listOf(1)).first())
        assertTrue(repository.sincronizarPendientesRemotos(listOf(1), operator.id))
        assertTrue(repository.sincronizarPendientesRemotos(emptyList(), operator.id))
        assertNotNull(repository.obtenerGranjas(listOf(1)).first())

        repository.simularMediciones()
    }

    private class TestPreferencesContext(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getSharedPreferences(name: String, mode: Int) =
            super.getSharedPreferences("test-$name", mode)
    }

    private companion object {
        const val TEST_DATABASE_NAME = "local-repository-instrumented-test.db"
    }
}
