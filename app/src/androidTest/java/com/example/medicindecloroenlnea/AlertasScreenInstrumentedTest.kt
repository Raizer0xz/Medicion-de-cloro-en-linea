package com.example.medicindecloroenlnea

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.data.remote.ApiSyncStore
import com.example.medicindecloroenlnea.data.remote.CloroApiClient
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.domain.model.ValidacionFormulario
import com.example.medicindecloroenlnea.ui.screens.AlertasScreen
import com.example.medicindecloroenlnea.ui.viewmodels.AlertasViewModel
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AlertasScreenInstrumentedTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: CloroLocalDatabase
    private lateinit var viewModel: AlertasViewModel
    private lateinit var supervisor: UsuarioUiState
    private var operatorId = 0L
    private var alertaId = 0L

    @Before
    fun prepararDatosAislados() {
        context = TestPreferencesContext(InstrumentationRegistry.getInstrumentation().targetContext)
        context.deleteDatabase(TEST_DATABASE_NAME)
        database = CloroLocalDatabase.createForTesting(context, TEST_DATABASE_NAME)
        val operator = database.registrarUsuario(
            "Operario test",
            "alertas-screen@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.OPERARIO,
            listOf(1)
        )!!
        operatorId = operator.id
        val supervisorRecord = database.registrarUsuario(
            "Supervisor test",
            "alertas-supervisor@test.local",
            "Granja",
            "clave-segura",
            RolUsuario.SUPERVISOR,
            listOf(1)
        )!!
        supervisor = UsuarioUiState(
            id = supervisorRecord.id,
            nombre = supervisorRecord.nombre,
            rol = RolUsuario.SUPERVISOR,
            granjasIds = listOf(1)
        )
        assertTrue(database.registrarMedicion(1, 1.0, operatorId))
        alertaId = database.obtenerAlertas()
            .filter { it.puntoId == 1 && !it.atendida }
            .maxBy { it.id }
            .id
        val repository = LocalCloroRepository(
            context,
            database,
            CloroApiClient(context),
            ApiSyncStore(context)
        )
        viewModel = AlertasViewModel(application(), repository)
    }

    @After
    fun borrarDatosAislados() {
        database.close()
        context.deleteDatabase(TEST_DATABASE_NAME)
        context.getSharedPreferences("cloro-api-auth", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("cloro-api-sync", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun supervisorVeLaAlertaYElFormularioValidaLaAccionCorrectiva() {
        composeRule.setContent {
            AlertasScreen(usuario = supervisor, alertasViewModel = viewModel)
        }

        composeRule.waitUntilAtLeastOneExists(hasText("ALERTA CRÍTICA"), 10_000)
        composeRule.onAllNodesWithText("Registrar acción correctiva")[0].performClick()
        composeRule.onNodeWithText("Acción correctiva").assertExists()
        composeRule.onNodeWithText("Guardar").performClick()
        composeRule.onNodeWithText(ValidacionFormulario.MENSAJE_ACCION_VACIA).assertExists()
    }

    @Test
    fun supervisorPuedeRegistrarAccionCorrectiva() {
        composeRule.setContent {
            AlertasScreen(usuario = supervisor, alertasViewModel = viewModel)
        }

        composeRule.waitUntilAtLeastOneExists(hasText("ALERTA CRÍTICA"), 10_000)
        composeRule.onAllNodesWithText("Registrar acción correctiva")[0].performClick()
        composeRule.onNodeWithText("Descripción").performTextInput("Ajuste de dosificación")
        composeRule.onNodeWithText("Guardar").performClick()

        composeRule.waitUntilAtLeastOneExists(hasText("Acción registrada."), 10_000)
        composeRule.onNodeWithText("Ajuste de dosificación").assertExists()
    }

    @Test
    fun supervisorCierraAlertaTrasAccionYMedicionNormal() {
        assertTrue(
            database.registrarAccion(
                alertaId,
                "Ajuste de dosificación",
                null,
                supervisor.nombre,
                requireNotNull(supervisor.id),
                listOf(1)
            )
        )
        assertTrue(database.registrarMedicion(1, 4.0, operatorId))

        composeRule.setContent {
            AlertasScreen(usuario = supervisor, alertasViewModel = viewModel)
        }

        composeRule.waitUntilAtLeastOneExists(hasText("Cerrar alerta"), 10_000)
        composeRule.onAllNodesWithText("Cerrar alerta")[0].performClick()
        composeRule.waitUntilAtLeastOneExists(hasText("Alerta cerrada."), 10_000)
    }

    private fun application() =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application

    private class TestPreferencesContext(base: Context) : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this

        override fun getSharedPreferences(name: String, mode: Int) =
            super.getSharedPreferences("test-$name", mode)
    }

    private companion object {
        const val TEST_DATABASE_NAME = "alertas-screen-instrumented-test.db"
    }
}
