package com.example.medicindecloroenlnea

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.data.repository.GestionPuntosRepository
import com.example.medicindecloroenlnea.domain.model.*
import com.example.medicindecloroenlnea.ui.screens.GestionPuntosScreen
import com.example.medicindecloroenlnea.ui.viewmodels.GestionPuntosViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class GestionIntegralTest {
    @get:Rule val ui = createComposeRule()
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val db get() = CloroLocalDatabase.getInstance(app)
    private val jefe = RolUsuario.JEFATURA

    @Test fun permisosYLimitesImpidenEscriturasInvalidas() = runBlocking {
        val repo = GestionPuntosRepository(app)
        val granjas = listOf(1)
        val punto = db.obtenerPuntos(1, granjas).first().id
        assertTrue(repo.observarGranjas(emptyList()).first().isEmpty())
        assertTrue(repo.observarPuntos(emptyList()).first().isEmpty())
        suspend fun crear(rol: RolUsuario, granja: Int, nivel: Double) =
            repo.crearPunto(1L, rol, granjas, granja, "Test", "T", "G", "Bebedero", nivel)
        assertFalse(crear(RolUsuario.AUDITOR, 1, 3.0).exitoso)
        assertFalse(crear(jefe, 2, 3.0).exitoso)
        for (nivel in listOf(-0.1, 20.01, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertFalse(crear(jefe, 1, nivel).exitoso)
        }
        for (id in listOf(punto, -1)) {
            assertFalse(repo.actualizarPunto(1L, jefe, listOf(2), id, "A", "B", "C", "D").exitoso)
            assertFalse(repo.cambiarArchivo(1L, jefe, listOf(2), id, true).exitoso)
        }
        assertFalse(repo.actualizarPunto(1L, jefe, granjas, punto, " ", "B", "C", "D").exitoso)
        assertTrue(db.obtenerPuntos(1, granjas).any { it.id == punto })
    }

    @Test fun jefaturaRegistraEditaArchivaYReactivaSinPerderElHistorial() {
        val codigo = "QA${System.nanoTime()}"
        val cuenta = requireNotNull(db.registrarUsuario("Jefa QA", "$codigo@example.com", "Test", "SoloTest123", jefe, listOf(1)))
        val usuario = UsuarioUiState(id = cuenta.id, rol = jefe)
        val vm = GestionPuntosViewModel(app)
        ui.setContent { GestionPuntosScreen(usuario, {}, vm) }
        ui.waitUntil(15000) { vm.uiState.value.granjas.isNotEmpty() }
        ui.onNodeWithText("Registrar punto").performClick()
        ui.onNodeWithText("Guardar").performClick()
        ui.onNode(hasText("Ingresa un nivel inicial", substring = true) and hasAnyAncestor(isDialog())).assertExists()
        fun ingresar(etiqueta: String, valor: String) {
            ui.onNodeWithText(etiqueta).performScrollTo().performTextReplacement(valor)
        }
        ingresar("Nombre", "000 Alta")
        ingresar("Código", codigo)
        ingresar("Galpón o área", "Patio")
        ingresar("Tipo de punto", "Bebedero")
        ingresar("Medición inicial (mg/L)", "0,1")
        ui.onNodeWithText("Guardar").performClick()
        fun esperar(nombre: String, archivado: Boolean) {
            ui.waitUntil(10000) {
                vm.uiState.value.puntos.any { it.codigo == codigo && it.nombre == nombre && it.archivado == archivado }
            }
        }
        esperar("000 Alta", false)
        val id = vm.uiState.value.puntos.single { it.codigo == codigo }.id
        assertTrue(db.obtenerAlertas().any { it.puntoId == id })
        val original = db.obtenerMediciones(id).single()
        assertEquals(0.1, original.valor, 0.001)
        fun seleccionar(nombre: String) {
            val tarjeta = hasText(codigo, substring = true)
            ui.onNode(hasScrollToIndexAction()).performScrollToNode(tarjeta)
            ui.onNode(hasText(nombre) and hasAnyAncestor(hasAnyDescendant(tarjeta) and
                !hasAnyDescendant(hasScrollToIndexAction()) and !hasScrollToIndexAction())).performClick()
        }
        seleccionar("Editar")
        ingresar("Nombre", "000 Editado")
        ui.onNodeWithText("Guardar").performClick()
        esperar("000 Editado", false)
        for (accion in listOf("Archivar", "Reactivar")) {
            seleccionar(accion)
            ui.onNode(hasText(accion) and hasAnyAncestor(isDialog())).performClick()
            esperar("000 Editado", accion == "Archivar")
            assertEquals(original, db.obtenerMediciones(id).single())
        }
        ui.runOnIdle { vm.configurar(UsuarioUiState(rol = RolUsuario.AUDITOR)) }
        assertTrue(vm.uiState.value.sinPermiso)
    }
}
