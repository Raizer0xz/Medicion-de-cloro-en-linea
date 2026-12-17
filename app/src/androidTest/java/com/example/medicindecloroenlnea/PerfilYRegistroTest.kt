package com.example.medicindecloroenlnea

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.domain.model.*
import com.example.medicindecloroenlnea.ui.screens.*
import com.example.medicindecloroenlnea.ui.viewmodels.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PerfilYRegistroTest {
    @get:Rule val ui = createComposeRule()
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application

    private fun resultado(accion: ((Boolean, String?) -> Unit) -> Unit): Boolean {
        val respuesta = CompletableDeferred<Boolean>()
        ui.runOnIdle { accion { ok, _ -> respuesta.complete(ok) } }
        return runBlocking { withTimeout(10000) { respuesta.await() } }
    }

    @Test fun registroLocalValidaLosDatosYPermiteVolverAEntrar() {
        val vm = UsuarioViewModel(app)
        val correo = "prueba${System.nanoTime()}@example.com"
        val clave = "Ejemplo1234"
        assertFalse(resultado { vm.registrarUsuario(true, it) })
        assertTrue(vm.errores.value.tieneErrores())
        vm.actualizarNombre("Ana Prueba")
        vm.actualizarCorreo(correo)
        vm.actualizarDireccion("Camino 123")
        vm.actualizarRol(RolUsuario.AUDITOR)
        vm.actualizarClave(clave)
        vm.actualizarAceptaTerminos(true)
        vm.alternarGranja(2)
        vm.alternarGranja(2)
        assertEquals(listOf(1), vm.uiState.value.granjasIds)
        assertFalse(vm.errores.value.tieneErrores())
        assertTrue(resultado { vm.registrarUsuario(true, it) })
        val id = requireNotNull(vm.uiState.value.id)
        assertEquals("", vm.uiState.value.clave)
        vm.cerrarSesion()
        assertEquals(UsuarioUiState(), vm.uiState.value)
        assertFalse(resultado { vm.iniciarSesion(correo, "incorrecta", true, it) })
        assertTrue(resultado { vm.iniciarSesion(correo, clave, true, it) })
        assertEquals(id, vm.uiState.value.id)
        assertEquals(listOf(1), vm.uiState.value.granjasIds)
        assertEquals(RolUsuario.AUDITOR, vm.uiState.value.rol)
        var continuar = false
        ui.setContent { ResumenScreen(vm) { continuar = true } }
        ui.onNodeWithText(correo).assertExists()
        ui.onNodeWithText("Auditor (solo lectura)").assertExists()
        ui.onNodeWithText("********").assertExists()
        ui.onNodeWithText(clave).assertDoesNotExist()
        ui.onNodeWithText("Ir al menú de mediciones").performScrollTo().performClick()
        ui.runOnIdle { assertTrue(continuar) }
    }

    @Test fun perfilRechazaCambiosSinSesionYValidaLaClave() {
        val vm = UsuarioViewModel(app)
        vm.actualizarNombre("Ana")
        vm.actualizarCorreo("ana@example.com")
        vm.actualizarRol(RolUsuario.JEFATURA)
        var volver = false
        ui.setContent { PerfilScreen(vm) { volver = true } }
        ui.onNodeWithText("Actualizar correo o contraseña").performScrollTo().performClick()
        ui.onNodeWithText("Ingresa la contraseña actual", substring = true).assertExists()
        ui.onNodeWithText("Contraseña nueva (opcional)").performScrollTo().performTextReplacement("clave123")
        ui.onNodeWithText("Actualizar correo o contraseña").performScrollTo().performClick()
        ui.onNodeWithText("Las contraseñas nuevas no coinciden.").assertExists()
        assertFalse(resultado { vm.cambiarCredenciales("clave", "", "ñ".repeat(37), it) })
        assertFalse(resultado { vm.cambiarCredenciales("clave", "", "otraClave9", it) })
        assertFalse(resultado { vm.guardarPerfil("Ana", "Camino", "123", it) })
        ui.onNodeWithText("Generar código de recuperación").performScrollTo().performClick()
        ui.onNodeWithText("Confirmar").performClick()
        ui.onNodeWithText("Ingresa una contraseña", substring = true).assertExists()
        ui.onNodeWithText("Cerrar").performClick()
        ui.onNodeWithText("No hay ninguna imagen seleccionada.").assertExists()
        ui.onNodeWithText("Ir a Puntos").performScrollTo().performClick()
        ui.runOnIdle { assertTrue(volver) }
    }

    @Test fun recuperacionValidaCorreoYCodigoAntesDeEnviar() {
        ui.setContent { CuentaServidor("") }
        ui.onNodeWithText("Recuperar contraseña del servidor").performClick()
        ui.onNodeWithText("Confirmar").performClick()
        ui.onNodeWithText("Revisa el correo.").assertExists()
        ui.onNodeWithText("Correo").performTextReplacement("ana@example.com")
        ui.onNodeWithText("Nueva contraseña").performTextReplacement("Prueba123")
        ui.onNodeWithText("Confirmar").performClick()
        ui.onNodeWithText("Revisa el código de 32 caracteres.").assertExists()
        ui.onNodeWithText("Cerrar").performClick()
        ui.onNodeWithText("Restablecer contraseña").assertDoesNotExist()
    }

    @Test fun climaImpideGuardarCoordenadasFueraDeRango() {
        val vm = ClimaViewModel(app)
        vm.actualizarClima()
        assertNotNull(vm.uiState.value.error)
        ui.setContent { ClimaCard(vm) }
        ui.onNodeWithText("Configurar ubicación").performClick()
        ui.onNodeWithText("Latitud").performTextReplacement("91")
        ui.onNodeWithText("Longitud").performTextReplacement("0")
        ui.onNodeWithText("Guardar").performClick()
        ui.onNodeWithText("Ingresa una latitud", substring = true).assertExists()
        ui.onNodeWithText("Cancelar").performClick()
        assertNull(vm.uiState.value.ubicacion)
    }

    @Test fun pantallaExpandidaPermiteSeleccionarOtraGranja() {
        var elegida = 0
        val estado = GranjasUiState(granjas = listOf(Granja(1, "Norte"), Granja(2, "Sur")),
            granjaSeleccionada = 1, cargando = false)
        ui.setContent { PuntosScreenExpandida(estado, { elegida = it }) }
        ui.onNodeWithText("Sur").performClick()
        ui.runOnIdle { assertEquals(2, elegida) }
    }
}
