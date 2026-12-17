package com.example.medicindecloroenlnea

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.domain.model.DireccionDesviacion
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloroLocalDatabaseInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var database: CloroLocalDatabase? = null

    @Before
    fun crearBaseDePrueba() {
        database?.close()
        context.deleteDatabase(TEST_DATABASE_NAME)
        database = CloroLocalDatabase.createForTesting(context, TEST_DATABASE_NAME)
    }

    @After
    fun borrarBaseDePrueba() {
        database?.close()
        context.deleteDatabase(TEST_DATABASE_NAME)
    }

    @Test
    fun consultaGranjasPuntosYMedicionesSembradas() {
        val db = requireNotNull(database)

        assertEquals(3, db.obtenerGranjas(null).size)
        assertTrue(db.obtenerGranjas(emptyList()).isEmpty())
        assertEquals("Granja de demostración 1", db.obtenerGranjas(listOf(1)).single().second)
        assertEquals(4, db.obtenerPuntos(1, listOf(1)).size)
        assertTrue(db.obtenerPuntos(1, listOf(2)).isEmpty())
        assertEquals(5, db.obtenerMediciones(1, listOf(1)).size)
        assertEquals(EstadoCloro.NORMAL, db.estadoMedicion(1, 4.0, listOf(1)))
        assertNull(db.estadoMedicion(1, 4.0, listOf(2)))
        assertEquals(0, db.contarPendientesSincronizacion(emptyList()))
    }

    @Test
    fun editaMedicionLocalYRechazaRolRangoOPuntoSinPermiso() {
        val db = requireNotNull(database)
        val operator = db.registrarUsuario(
            "Operario test",
            "operario@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.OPERARIO,
            listOf(1)
        )!!
        val auditor = db.registrarUsuario(
            "Auditor test",
            "auditor@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.AUDITOR,
            listOf(1)
        )!!
        assertTrue(db.registrarMedicion(1, 4.1, operator.id))
        val original = db.obtenerMediciones(1, listOf(1), soloPendientes = true).single()

        assertFalse(db.actualizarMedicion(original.id, 6.5, auditor.id, listOf(1)))
        assertFalse(db.actualizarMedicion(original.id, 21.0, operator.id, listOf(1)))
        assertFalse(db.actualizarMedicion(original.id, 3.5, operator.id, listOf(2)))
        assertFalse(db.actualizarMedicion(999999, 3.5, operator.id, listOf(1)))
        assertTrue(db.actualizarMedicion(original.id, 6.5, operator.id, listOf(1)))

        val updated = db.obtenerMediciones(1, listOf(1)).first()
        assertEquals(original.id, updated.id)
        assertEquals(6.5, updated.valor, 0.0)
        assertEquals(EstadoCloro.CRITICO, updated.estado)
        assertEquals(DireccionDesviacion.EXCESIVO, updated.direccion)
        assertFalse(updated.sincronizada)
        assertEquals(1, db.contarPendientesSincronizacion(listOf(1)))
        assertTrue(db.obtenerAlertas().any { it.puntoId == 1 && it.valor == 6.5 })
        db.marcarMedicionSincronizada(original.id, original.revision)
        assertEquals(1, db.contarPendientesSincronizacion(listOf(1)))
        db.marcarMedicionSincronizada(original.id, updated.revision)
        assertEquals(0, db.contarPendientesSincronizacion(listOf(1)))
        assertTrue(db.actualizarMedicion(original.id, 4.0, operator.id, listOf(1)))
        assertFalse(db.obtenerAlertas().any { it.puntoId == 1 && !it.atendida })
    }

    @Test
    fun registraAccionesYCierraAlertasSoloConPermisoYMedicionNormal() {
        val db = requireNotNull(database)
        val operator = db.registrarUsuario(
            "Operario test",
            "operario@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.OPERARIO,
            listOf(1)
        )!!
        val supervisor = db.registrarUsuario(
            "Supervisor test",
            "supervisor@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.SUPERVISOR,
            listOf(1)
        )!!
        val auditor = db.registrarUsuario(
            "Auditor test",
            "auditor@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.AUDITOR,
            listOf(1)
        )!!

        assertTrue(db.registrarMedicion(1, 1.0, operator.id))
        val alert = db.obtenerAlertas().first { it.puntoId == 1 && !it.atendida }
        assertFalse(db.registrarAccion(alert.id, "Revisión", null, "Operario", operator.id, listOf(1)))
        assertFalse(db.registrarAccion(alert.id, "Revisión", null, "Auditor", auditor.id, listOf(1)))
        assertFalse(db.cerrarAlerta(alert.id, auditor.id))
        assertTrue(db.registrarAccion(alert.id, "Ajuste de dosificación", null, "Supervisor", supervisor.id, listOf(1)))
        assertFalse(db.cerrarAlerta(alert.id, supervisor.id))

        assertTrue(db.registrarMedicion(1, 4.0, operator.id))
        assertTrue(db.cerrarAlerta(alert.id, supervisor.id))
        assertTrue(db.obtenerAlertas().single { it.id == alert.id }.atendida)
        assertEquals(1, db.obtenerAcciones(alert.id).size)
        assertEquals(1, db.obtenerAccionesParaSincronizar(listOf(1)).size)
        assertTrue(db.obtenerAlertasParaSincronizar(listOf(1)).any { it.id == alert.id && it.atendida })
    }

    private companion object {
        const val TEST_DATABASE_NAME = "medicion-cloro-instrumented-test.db"
    }
}
