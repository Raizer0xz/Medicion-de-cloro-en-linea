package com.example.medicindecloroenlnea

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.PuntoMedicion
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.domain.model.ValidacionFormulario
import com.example.medicindecloroenlnea.ui.screens.PuntosScreenCompacta
import com.example.medicindecloroenlnea.ui.screens.PuntosScreenMediana
import com.example.medicindecloroenlnea.ui.components.CampoValidado
import com.example.medicindecloroenlnea.ui.screens.GestionPuntosScreen
import com.example.medicindecloroenlnea.ui.screens.HistorialScreen
import com.example.medicindecloroenlnea.ui.screens.InicioSesionScreen
import com.example.medicindecloroenlnea.ui.screens.PuntoItem
import com.example.medicindecloroenlnea.ui.screens.RegistroScreen
import com.example.medicindecloroenlnea.ui.viewmodels.GestionPuntosViewModel
import com.example.medicindecloroenlnea.ui.viewmodels.GranjasUiState
import com.example.medicindecloroenlnea.ui.viewmodels.HistorialViewModel
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalTestApi::class)
class MedicionUiInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun puntoItemMuestraErrorYGuardaUnNivelValido() {
        var savedLevel: Double? = null
        val point = PuntoMedicion(
            id = 1,
            granjaId = 1,
            nombre = "Galpón de prueba",
            nivelActual = 4.0,
            estado = EstadoCloro.NORMAL,
            ultimaActualizacion = "2026-12-08"
        )
        composeRule.setContent {
            PuntoItem(point, onRegistrarMedicion = { savedLevel = it })
        }

        composeRule.onNodeWithText("Nueva medición").performClick()
        composeRule.onNodeWithText("Guardar").performClick()
        composeRule.onNodeWithText(ValidacionFormulario.MENSAJE_MEDICION_INVALIDA).assertExists()
        composeRule.onNode(hasSetTextAction()).performTextInput("4,25")
        composeRule.onNodeWithText("Guardar").performClick()

        composeRule.runOnIdle { assertEquals(4.25, savedLevel!!, 0.0) }
    }

    @Test
    fun pantallaDeRegistroOfreceSoloRolesPublicos() {
        val viewModel = usuarioViewModel()
        composeRule.setContent {
            RegistroScreen(viewModel, onRegistroExitoso = {}, onIniciarSesion = {})
        }

        composeRule.onNodeWithText("Operario").assertExists()
        composeRule.onNodeWithText("Auditor (solo lectura)").assertExists()
        composeRule.onNodeWithText("Supervisor").assertDoesNotExist()
        composeRule.onNodeWithText("Jefatura").assertDoesNotExist()
    }

    @Test
    fun registroInvalidoConservaLaPantallaYPermiteVolverAlLogin() {
        val viewModel = usuarioViewModel()
        var destino = "registro"
        composeRule.setContent {
            RegistroScreen(
                viewModel,
                onRegistroExitoso = { destino = "resumen" },
                onIniciarSesion = { destino = "login" }
            )
        }
        composeRule.onNodeWithText("Continuar").performScrollTo().performClick()
        composeRule.onNodeWithText(ValidacionFormulario.MENSAJE_CORREO_INVALIDO).assertExists()
        composeRule.onNodeWithText("Ingresa tu nombre.").assertExists()
        composeRule.runOnIdle { assertEquals("registro", destino) }
        composeRule.onNodeWithText("¿Ya tienes cuenta? Iniciar sesión").performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals("login", destino) }
    }

    @Test
    fun alternaLaVisibilidadDeLaClaveDelLogin() {
        val viewModel = usuarioViewModel()
        composeRule.setContent {
            InicioSesionScreen(viewModel, onInicioExitoso = {}, onCrearCuenta = {})
        }
        composeRule.onNodeWithText("Mostrar").performClick()
        composeRule.onNodeWithText("Ocultar").performClick()
        composeRule.onNodeWithText("Mostrar").assertExists()
    }

    @Test
    fun loginMarcaCorreoYClaveInvalidosSinIntentarAcceso() {
        val viewModel = usuarioViewModel()
        composeRule.setContent {
            InicioSesionScreen(viewModel, onInicioExitoso = {}, onCrearCuenta = {})
        }

        composeRule.onNodeWithText("Iniciar sesión").performClick()
        composeRule.onNodeWithText(ValidacionFormulario.MENSAJE_CORREO_INVALIDO).assertExists()
        composeRule.onNodeWithText(ValidacionFormulario.MENSAJE_CLAVE_VACIA).assertExists()
    }

    @Test
    fun auditorNoPuedeAdministrarPuntos() {
        val auditor = UsuarioUiState(id = 41, rol = RolUsuario.AUDITOR, granjasIds = listOf(1))
        val viewModel = GestionPuntosViewModel(application())
        composeRule.setContent {
            GestionPuntosScreen(
                usuario = auditor,
                onVolver = {},
                viewModel = viewModel
            )
        }
        composeRule.onNodeWithText("Solo jefatura puede administrar puntos.").assertExists()
    }

    @Test
    fun auditorNoPuedeRegistrarNiEditarMediciones() {
        val auditor = UsuarioUiState(id = 41, rol = RolUsuario.AUDITOR, granjasIds = listOf(1))
        val viewModel = HistorialViewModel(application())
        composeRule.setContent {
            HistorialScreen(
                puntoId = 1,
                usuario = auditor,
                onVolver = {},
                historialViewModel = viewModel
            )
        }
        composeRule.waitUntilDoesNotExist(hasText("Cargando historial..."), 10_000)
        composeRule.onNodeWithText("Registrar medición").assertDoesNotExist()
        composeRule.onNodeWithText("Editar medición").assertDoesNotExist()
    }

    @Test
    fun operarioPuedeAbrirElFormularioDeEdicionDesdeElHistorial() {
        val operario = UsuarioUiState(rol = RolUsuario.OPERARIO, granjasIds = listOf(1))
        val viewModel = HistorialViewModel(application())
        composeRule.setContent {
            HistorialScreen(
                puntoId = 1,
                usuario = operario,
                onVolver = {},
                historialViewModel = viewModel
            )
        }
        composeRule.waitUntilAtLeastOneExists(hasText("Editar medición"), 10_000)
        composeRule.onAllNodesWithText("Editar medición")[0].performClick()
        composeRule.onNodeWithText("Guardar cambios").assertExists()
        composeRule.onNodeWithText("Cancelar").performClick()
    }

    @Test
    fun campoValidadoRenderizaElMensajeDeError() {
        composeRule.setContent {
            CampoValidado(
                value = "",
                onValueChange = {},
                label = "Cloro libre",
                leadingIcon = Icons.Default.Edit,
                errorMessage = "Ingresa un nivel válido.",
                supportingMessage = "Rango 0 a 20 mg/L."
            )
        }

        composeRule.onNodeWithText("Ingresa un nivel válido.").assertExists()
        composeRule.onNodeWithText("Rango 0 a 20 mg/L.").assertDoesNotExist()
    }

    @Test
    fun pantallaCompactaMuestraPuntosYPropagaSeleccionDeGranjaYHistorial() {
        var granjaSeleccionada = 0
        var puntoSeleccionado = 0
        composeRule.setContent {
            PuntosScreenCompacta(
                state = estadoPuntos(),
                onGranjaClick = { granjaSeleccionada = it },
                onPuntoClick = { puntoSeleccionado = it }
            )
        }

        composeRule.onNodeWithText("Punto de prueba", substring = true).assertExists()
        composeRule.onNodeWithText("Granja secundaria").performClick()
        composeRule.onAllNodesWithText("Historial")[0].performClick()

        composeRule.runOnIdle {
            assertEquals(2, granjaSeleccionada)
            assertEquals(1, puntoSeleccionado)
        }
    }

    @Test
    fun pantallaMedianaMuestraPuntosYPropagaSeleccionDeGranjaYHistorial() {
        var granjaSeleccionada = 0
        var puntoSeleccionado = 0
        composeRule.setContent {
            PuntosScreenMediana(
                state = estadoPuntos(),
                onGranjaClick = { granjaSeleccionada = it },
                onPuntoClick = { puntoSeleccionado = it }
            )
        }

        composeRule.onNodeWithText("Punto de prueba", substring = true).assertExists()
        composeRule.onNodeWithText("Granja secundaria").performClick()
        composeRule.onAllNodesWithText("Historial")[0].performClick()

        composeRule.runOnIdle {
            assertEquals(2, granjaSeleccionada)
            assertEquals(1, puntoSeleccionado)
        }
    }

    private fun usuarioViewModel() = UsuarioViewModel(application())

    private fun estadoPuntos() = GranjasUiState(
        granjas = listOf(Granja(1, "Granja principal"), Granja(2, "Granja secundaria")),
        puntos = listOf(
            PuntoMedicion(
                id = 1,
                granjaId = 1,
                nombre = "Punto de prueba",
                nivelActual = 4.0,
                estado = EstadoCloro.NORMAL,
                ultimaActualizacion = "2026-12-08"
            )
        ),
        granjaSeleccionada = 1,
        cargando = false
    )

    private fun application() =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
}
