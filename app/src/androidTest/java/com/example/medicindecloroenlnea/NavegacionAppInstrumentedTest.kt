package com.example.medicindecloroenlnea

import android.app.Application
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.navigation.AppNavigation
import com.example.medicindecloroenlnea.ui.viewmodels.MainViewModel
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel
import java.util.UUID
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NavegacionAppInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val application get() = InstrumentationRegistry.getInstrumentation()
        .targetContext.applicationContext as Application
    private var usuarioPruebaId: Long? = null
    private var viewModel: UsuarioViewModel? = null

    @After
    fun limpiarCuentaDePrueba() {
        viewModel?.takeIf { it.uiState.value.id != null }?.cerrarSesion()
        usuarioPruebaId?.let { id ->
            val db = CloroLocalDatabase.getInstance(application).writableDatabase
            db.delete("usuario_granjas", "usuario_id = ?", arrayOf(id.toString()))
            db.delete("usuarios", "id = ?", arrayOf(id.toString()))
        }
    }

    @Test
    fun navegaRegistroSesionPuntosHistorialAlertasPerfilYCierre() {
        val correo = "navegacion-${UUID.randomUUID()}@test.local"
        val clave = "ClavePrueba123"
        val db = CloroLocalDatabase.getInstance(application)
        usuarioPruebaId = requireNotNull(
            db.registrarUsuario("Usuario de navegación", correo, "Dirección de prueba",
                clave, RolUsuario.OPERARIO, listOf(1))
        ).id
        val usuario = UsuarioViewModel(application)
        viewModel = usuario
        val navegacion = MainViewModel()
        composeRule.setContent { AppNavigation(usuario, navegacion) }

        composeRule.onNodeWithText("Crear cuenta").performScrollTo().performClick()
        composeRule.onNodeWithText("¿Ya tienes cuenta? Iniciar sesión").performScrollTo().performClick()
        usuario.iniciarSesion(correo, clave, modoDemostracion = true) { _, _ -> }
        composeRule.waitUntilAtLeastOneExists(hasText("Panel de control"), 20_000)
        composeRule.waitUntilAtLeastOneExists(hasText("Historial"), 20_000)
        composeRule.onAllNodesWithText("Historial")[0].performScrollTo().performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Historial · Punto 1"), 20_000)
        composeRule.onNodeWithText("Volver").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Panel de control"), 20_000)
        composeRule.onNodeWithText("Alertas").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Alertas"), 20_000)
        composeRule.onNodeWithText("Perfil").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Mi perfil"), 20_000)
        composeRule.onNodeWithText("Puntos").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Panel de control"), 20_000)
        composeRule.onNodeWithText("Cerrar sesión").performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Crear cuenta"), 20_000)
    }
}
