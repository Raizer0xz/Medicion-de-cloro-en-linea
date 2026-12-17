package com.example.medicindecloroenlnea

import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class NavegacionLocalTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun esperar(texto: String) {
        try {
            ui.waitUntilAtLeastOneExists(hasText(texto), 15000)
        } catch (error: ComposeTimeoutException) {
            val textos = ui.onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull {
                it.config.getOrElse(SemanticsProperties.Text) { emptyList() }
            }
            throw AssertionError("Falta $texto. Acciones disponibles: $textos", error)
        }
        ui.waitForIdle()
    }

    private fun SemanticsNodeInteraction.activar() {
        assertIsDisplayed().assertIsEnabled().performSemanticsAction(SemanticsActions.OnClick)
        ui.waitForIdle()
    }

    private fun campo(nombre: String, valor: String) {
        ui.onNode(hasText(nombre) and hasSetTextAction()).performScrollTo().performTextReplacement(valor)
    }

    private fun seleccionarModo(texto: String) {
        ui.onNode(isToggleable() and hasText(texto)).performScrollTo().performClick()
    }

    @Test fun altaLocalLlevaAlResumenYSePuedeCerrarSesion() {
        val correo = "alta${System.nanoTime()}@example.com"
        ui.onNodeWithText("Crear cuenta").performScrollTo().performClick()
        esperar("Continuar")
        campo("Nombre", "Carolina Ruiz")
        campo("Correo electrónico", correo)
        campo("Contraseña", "Prueba123")
        campo("Dirección", "Camino de prueba")
        seleccionarModo("Crear cuenta de demostración solo en este dispositivo")
        ui.onNodeWithText("Acepto los términos de esta demostración.").performScrollTo().performClick()
        ui.onNodeWithText("Continuar").performScrollTo().performClick()
        esperar("Resumen del registro")
        ui.onNodeWithText(correo).assertExists()
        ui.onNodeWithText("Ir al menú de mediciones").performScrollTo().performClick()
        esperar("Panel de control")
        ui.onNodeWithText("Cerrar sesión").activar()
        esperar("Iniciar sesión")
        ui.onNodeWithText("Panel de control").assertDoesNotExist()
    }

    @Test fun jefaturaNavegaEntrePanelAdministracionAlertasYPerfil() {
        val db = CloroLocalDatabase.getInstance(ui.activity.application)
        val correo = "local${System.nanoTime()}@example.com"
        requireNotNull(db.registrarUsuario("Jefa Local", correo, "Casa", "Prueba123", RolUsuario.JEFATURA, listOf(1)))
        campo("Correo electrónico", correo)
        campo("Contraseña", "Prueba123")
        seleccionarModo("Usar modo de demostración local (sin servidor)")
        ui.onNodeWithText("Iniciar sesión").performScrollTo().performClick()
        esperar("Administrar puntos")
        ui.onNodeWithText("Administrar puntos").performScrollTo().activar()
        esperar("Registrar punto")
        ui.onNodeWithText("Volver").activar()
        esperar("Panel de control")
        ui.onAllNodes(hasText("Alertas") and hasClickAction()).onLast().activar()
        ui.waitUntilAtLeastOneExists(hasText("Punto:", substring = true), 15000)
        ui.onNodeWithContentDescription("Abrir menú de navegación").activar()
        ui.waitForIdle()
        ui.onAllNodes(hasText("Perfil") and hasClickAction()).onFirst().activar()
        esperar("Mi perfil")
        ui.onNodeWithText("Ir a Puntos").activar()
        esperar("Panel de control")
        ui.onNodeWithText("Cerrar sesión").activar()
        esperar("Iniciar sesión")
    }
}
