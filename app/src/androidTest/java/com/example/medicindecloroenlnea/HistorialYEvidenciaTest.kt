package com.example.medicindecloroenlnea

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.domain.model.*
import com.example.medicindecloroenlnea.ui.screens.HistorialScreen
import com.example.medicindecloroenlnea.ui.viewmodels.*
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class HistorialYEvidenciaTest {
    @get:Rule val ui = createComposeRule()
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application

    @Test fun operadorGuardaYCorrigeUnaMedicionSinDuplicarla() {
        val db = CloroLocalDatabase.getInstance(app)
        val op = requireNotNull(db.registrarUsuario("Operario", "test${System.nanoTime()}@example.com",
            "Pruebas", "Clave123", RolUsuario.OPERARIO, listOf(1)))
        val vm = HistorialViewModel(app)
        val usuario = UsuarioUiState(id = op.id, rol = op.rol)
        val total = db.obtenerMediciones(1).size
        ui.setContent { HistorialScreen(1, usuario, {}, vm) }
        ui.waitUntil(10000) { !vm.uiState.value.cargando }
        ui.onNodeWithText("Registrar medición").performClick()
        fun validar(boton: String, nivel: String) {
            ui.onNode(hasSetTextAction()).performTextReplacement("21")
            ui.onNodeWithText(boton).performClick()
            ui.onNodeWithText(ValidacionFormulario.MENSAJE_MEDICION_INVALIDA).assertExists()
            ui.onNode(hasSetTextAction()).performTextReplacement(nivel)
            ui.onNodeWithText(boton).performClick()
        }
        validar("Guardar", "4,1")
        ui.waitUntilAtLeastOneExists(hasText("Medición guardada localmente."), 10000)
        val nueva = db.obtenerMediciones(1).first()
        assertEquals(4.1, nueva.valor, 0.001)
        ui.waitUntil(10000) { vm.uiState.value.mediciones.size == total + 1 }
        // LazyColumn puede conservar la posición de la fila anterior tras la inserción.
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        ui.onNode(hasText("Editar medición") and hasAnySibling(hasText(nueva.fechaHora))).performClick()
        validar("Guardar cambios", "4,3")
        ui.waitUntilAtLeastOneExists(hasText("Medición actualizada localmente."), 10000)
        val historial = db.obtenerMediciones(1)
        assertEquals(total + 1, historial.size)
        val corregida = historial.single { it.id == nueva.id }
        assertEquals(4.3, corregida.valor, 0.001)
        assertEquals(nueva.revision + 1, corregida.revision)
        assertEquals(4.3, requireNotNull(db.obtenerPuntoPorId(1)).nivel, 0.001)
    }

    @Test fun guardaYRecuperaEvidenciaSinteticaSinAccederALaGaleria() {
        val vm = AlertasViewModel(app)
        fun guardar(uri: Uri? = null, bitmap: Bitmap? = null): Pair<String?, String?> {
            val respuesta = CompletableDeferred<Pair<String?, String?>>()
            vm.guardarEvidencia(uri, bitmap) { ruta, error -> respuesta.complete(ruta to error) }
            return runBlocking { withTimeout(10000) { respuesta.await() } }
        }
        val imagen = Bitmap.createBitmap(16, 12, Bitmap.Config.ARGB_8888)
        val original = File(requireNotNull(guardar(bitmap = imagen).first))
        val copia = File(requireNotNull(guardar(uri = Uri.fromFile(original)).first))
        assertNotEquals(original, copia)
        assertArrayEquals(original.readBytes(), copia.readBytes())
        assertEquals(16, BitmapFactory.decodeFile(copia.path).width)
        assertTrue(original.delete())
        assertTrue(copia.delete())
        assertNotNull(guardar(uri = Uri.fromFile(original)).second)
        assertNull(guardar().first)
    }

    @Test fun panelLimitaConsultasYEscriturasALaGranjaAutorizada() {
        val vm = GranjasViewModel(app)
        vm.configurarAcceso(listOf(1), null)
        ui.waitUntil(10000) { vm.uiState.value.puntos.isNotEmpty() }
        vm.seleccionarGranja(2)
        assertEquals(1, vm.uiState.value.granjaSeleccionada)
        val respuesta = CompletableDeferred<Boolean>()
        vm.registrarMedicion(1, 4.5) { respuesta.complete(it) }
        assertFalse(runBlocking { withTimeout(10000) { respuesta.await() } })
        assertNotNull(vm.uiState.value.error)
    }
}
