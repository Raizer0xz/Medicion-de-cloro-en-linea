package com.example.medicindecloroenlnea

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.data.remote.ApiSyncStore
import java.util.UUID
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ApiSyncStoreInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val preferences = context.getSharedPreferences("cloro-api-sync", Context.MODE_PRIVATE)
    private val local = -918273645L

    @After
    fun limpiarDatosDePrueba() {
        preferences.edit()
            .remove("measurement:$local")
            .remove("measurement:-918273646")
            .remove("measurement:qa-invalid")
            .remove("action:$local")
            .remove("closed-alert:$local")
            .commit()
    }

    @Test
    fun conservaLasAsociacionesDeSincronizacionAlRecrearElAlmacen() {
        val store = ApiSyncStore(context)
        assertNull(store.remoteMeasurementId(local))
        assertFalse(store.isActionSynced(local))
        assertFalse(store.isAlertClosedRemotely(local))
        assertTrue(store.markMeasurementSynced(local, 93001))
        assertTrue(store.markActionSynced(local, 93002))
        assertTrue(store.markAlertClosedRemotely(local, 93003))
        val restored = ApiSyncStore(context)
        assertEquals(93001L, restored.remoteMeasurementId(local))
        assertTrue(restored.isActionSynced(local))
        assertTrue(restored.isAlertClosedRemotely(local))
        assertEquals(local, restored.localIdsMedicionesRemotas()[93001L])
    }

    @Test
    fun ignoraEntradasInvalidasAlReconstruirElIndice() {
        preferences.edit()
            .putString("measurement:qa-invalid", "no es un id")
            .putString("measurement:-918273646", "no es un id remoto")
            .commit()
        val store = ApiSyncStore(context)
        store.markMeasurementSynced(local, 93011)
        val index = store.localIdsMedicionesRemotas()
        assertEquals(local, index[93011L])
        assertFalse(index.values.contains(-918273646L))
    }

    @Test
    fun generaClavesEstablesPorDispositivoYRegistro() {
        val store = ApiSyncStore(context)
        val action = requireNotNull(store.actionRequestId(local))
        val measurement = requireNotNull(store.measurementRequestId(local))
        UUID.fromString(action.substringBefore(":"))
        UUID.fromString(measurement)
        assertEquals(action, ApiSyncStore(context).actionRequestId(local))
        assertEquals(measurement, ApiSyncStore(context).measurementRequestId(local))
        assertNotEquals(measurement, store.measurementRequestId(local - 1))
    }
}
