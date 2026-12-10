package com.example.medicindecloroenlnea

import android.app.Application
import com.example.medicindecloroenlnea.data.remote.SesionApi
import com.example.medicindecloroenlnea.data.remote.UsuarioApi
import com.example.medicindecloroenlnea.data.repository.ClimaActual
import com.example.medicindecloroenlnea.data.repository.ClimaApi
import com.example.medicindecloroenlnea.data.repository.ClimaRepository
import com.example.medicindecloroenlnea.data.repository.CloroRemotoRepository
import com.example.medicindecloroenlnea.data.repository.PronosticoApi
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.PuntoMedicion
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.ui.viewmodels.ClimaViewModel
import com.example.medicindecloroenlnea.ui.viewmodels.GestionPuntosViewModel
import com.example.medicindecloroenlnea.ui.viewmodels.UsuarioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class UsuarioGestionPuntosYClimaViewModelsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val app = Mockito.mock(Application::class.java)
    private val remoto = Mockito.mock(CloroRemotoRepository::class.java)
    private val perfil = UsuarioUiState(
        id = 1L, nombre = "Ada", correo = "ada@example.com", direccion = "Calle 1",
        rol = RolUsuario.JEFATURA, granjasIds = listOf(7)
    )
    private val granja = Granja(7, "El Roble")
    private val punto = PuntoMedicion(9, 7, "Estanque", 4.0, EstadoCloro.NORMAL, "2026-12-09")

    @Before fun preparar() { Dispatchers.setMain(dispatcher) }
    @After fun limpiar() { Dispatchers.resetMain() }

    @Test fun altaValidaCamposYUsaLasGranjasDevueltasPorElServidor() = runTest(dispatcher) {
        val vm = UsuarioViewModel(app, remoto)
        vm.registrarUsuario { ok, _ -> assertFalse(ok) }
        assertTrue(vm.errores.value.tieneErrores())
        Mockito.`when`(remoto.granjasRegistro()).thenReturn(
            ResultadoApi.Error("Sin conexión"),
            ResultadoApi.Exito(listOf(granja))
        )
        vm.cargarGranjasRegistro()
        assertEquals("Sin conexión", vm.granjasRegistro.value.error)
        vm.cargarGranjasRegistro()
        assertEquals(listOf(granja), vm.granjasRegistro.value.granjas)
        assertTrue(vm.uiState.value.granjasIds.isEmpty())
        vm.actualizarNombre("Ada")
        vm.actualizarCorreo("ada@example.com")
        vm.actualizarDireccion("Calle 1")
        vm.actualizarClave("clave-ficticia")
        vm.actualizarAceptaTerminos(true)
        vm.actualizarRol(RolUsuario.AUDITOR)
        vm.alternarGranja(7)
        vm.alternarGranja(7)
        assertNotNull(vm.errores.value.granjas)
        vm.alternarGranja(7)
        assertFalse(vm.errores.value.tieneErrores())
        Mockito.`when`(remoto.registrar(vm.uiState.value)).thenReturn(ResultadoApi.Exito(sesion()))
        vm.registrarUsuario { ok, _ -> assertTrue(ok) }
        assertEquals("jwt", vm.token.value)
        assertEquals("", vm.uiState.value.clave)
        vm.cerrarSesion()
        assertNull(vm.token.value)
        assertNull(vm.uiState.value.id)
    }

    @Test fun perfilValidaCamposYPreservaLaCuentaSiElServidorRechazaElCambio() = runTest(dispatcher) {
        val vm = UsuarioViewModel(app, remoto)
        Mockito.`when`(remoto.iniciarSesion(perfil.correo, "incorrecta"))
            .thenReturn(ResultadoApi.Error("Credenciales"))
        vm.iniciarSesion(perfil.correo, "incorrecta") { ok, error ->
            assertFalse(ok)
            assertEquals("Credenciales", error)
        }
        assertNull(vm.token.value)
        Mockito.`when`(remoto.iniciarSesion(perfil.correo, "correcta")).thenReturn(ResultadoApi.Exito(sesion()))
        vm.iniciarSesion(perfil.correo, "correcta") { ok, _ -> assertTrue(ok) }
        vm.guardarPerfil(" ", " ")
        assertNotNull(vm.perfil.value.errorNombre)
        assertNotNull(vm.perfil.value.errorDireccion)
        Mockito.`when`(remoto.actualizarPerfil("jwt", "Ada Dos", "Calle 2")).thenReturn(
            ResultadoApi.Error("No disponible"),
            ResultadoApi.Exito(perfil.copy(nombre = "Ada Dos", direccion = "Calle 2"))
        )
        vm.guardarPerfil("Ada Dos", "Calle 2")
        assertEquals("No disponible", vm.perfil.value.errorServidor)
        assertEquals("Ada", vm.uiState.value.nombre)
        vm.guardarPerfil("Ada Dos", "Calle 2")
        assertTrue(vm.perfil.value.guardado)
        assertEquals("Calle 2", vm.uiState.value.direccion)
        assertEquals(RolUsuario.JEFATURA, vm.uiState.value.rol)
        vm.limpiarEdicionPerfil()
        assertFalse(vm.perfil.value.guardado)
    }

    @Test fun gestionRemotaDistinguePermisosErroresRecargaYEliminacion() = runTest(dispatcher) {
        val vm = GestionPuntosViewModel(app, remoto)
        vm.configurar(perfil.copy(rol = RolUsuario.SUPERVISOR), "jwt")
        assertTrue(vm.uiState.value.sinPermiso)
        Mockito.`when`(remoto.granjas("jwt")).thenReturn(
            ResultadoApi.Error("Red"),
            ResultadoApi.Exito(listOf(granja))
        )
        Mockito.`when`(remoto.puntos("jwt")).thenReturn(
            ResultadoApi.Error("Servidor"),
            ResultadoApi.Exito(listOf(punto)),
            ResultadoApi.Exito(emptyList())
        )
        vm.configurar(perfil, "jwt")
        assertEquals("Red", vm.uiState.value.error)
        vm.recargarRemoto()
        assertEquals("Servidor", vm.uiState.value.error)
        vm.recargarRemoto()
        assertEquals(listOf(punto), vm.uiState.value.puntos)
        vm.guardar(9, 7, "", "", "", "", "") { ok -> assertFalse(ok) }
        assertNotNull(vm.uiState.value.error)
        vm.limpiarMensajes()
        assertNull(vm.uiState.value.error)
        Mockito.`when`(remoto.eliminarPunto("jwt", 9)).thenReturn(
            ResultadoApi.Error("Tiene mediciones"),
            ResultadoApi.Exito(Unit)
        )
        vm.eliminar(9)
        assertEquals("Tiene mediciones", vm.uiState.value.error)
        vm.eliminar(9)
        assertEquals("Punto eliminado.", vm.uiState.value.mensaje)
        assertTrue(vm.uiState.value.puntos.isEmpty())
    }

    @Test fun climaFallaPorSeparadoYPuedeRecuperarse() = runTest(dispatcher) {
        var intentos = 0
        val api = object : ClimaApi {
            override suspend fun actual(latitud: Double, longitud: Double, variables: String): PronosticoApi {
                assertEquals(-33.45, latitud, 0.0)
                assertEquals(-70.67, longitud, 0.0)
                assertEquals("temperature_2m,precipitation", variables)
                return when (++intentos) {
                    1 -> throw IOException()
                    2 -> PronosticoApi(ClimaActual(null, 1.0))
                    else -> PronosticoApi(ClimaActual(19.5, 0.0))
                }
            }
        }
        val vm = ClimaViewModel(ClimaRepository(api))
        vm.cargar()
        assertTrue(vm.estado.value is ResultadoApi.Error)
        vm.cargar()
        assertTrue(vm.estado.value is ResultadoApi.Error)
        vm.cargar()
        assertEquals(19.5, (vm.estado.value as ResultadoApi.Exito).valor.temperatura)
        vm.cargar()
        assertEquals(3, intentos)
    }

    @Test fun recuperacionValidaElCodigoYConfirmaElCambioSoloCuandoRespondeLaApi() = runTest(dispatcher) {
        val vm = UsuarioViewModel(app, remoto)
        val codigo = "a".repeat(32)
        vm.recuperarClave("mal-correo", codigo, "ClaveNueva123")
        assertNotNull(vm.recuperacion.value.error)
        vm.recuperarClave(perfil.correo, "incompleto", "ClaveNueva123")
        assertTrue(vm.recuperacion.value.error.orEmpty().contains("código"))
        vm.recuperarClave(perfil.correo, codigo, "123")
        assertTrue(vm.recuperacion.value.error.orEmpty().contains("8 caracteres"))
        Mockito.`when`(remoto.recuperarClave(perfil.correo, codigo, "ClaveNueva123")).thenReturn(
            ResultadoApi.Error("Código inválido"), ResultadoApi.Exito(Unit)
        )
        vm.recuperarClave(perfil.correo, codigo, "ClaveNueva123")
        assertFalse(vm.recuperacion.value.completada)
        vm.recuperarClave(perfil.correo, codigo, "ClaveNueva123")
        assertTrue(vm.recuperacion.value.completada)
        vm.limpiarRecuperacion()
        assertFalse(vm.recuperacion.value.completada)

        Mockito.`when`(remoto.iniciarSesion(perfil.correo, "actual")).thenReturn(ResultadoApi.Exito(sesion()))
        vm.iniciarSesion(perfil.correo, "actual") { ok, _ -> assertTrue(ok) }
        vm.crearCodigoRecuperacion(" ")
        assertNotNull(vm.recuperacion.value.error)
        Mockito.`when`(remoto.crearCodigo("jwt", "actual")).thenReturn(
            ResultadoApi.Error("Contraseña incorrecta"), ResultadoApi.Exito(codigo)
        )
        vm.crearCodigoRecuperacion("actual")
        assertNull(vm.recuperacion.value.codigo)
        vm.crearCodigoRecuperacion("actual")
        assertEquals(codigo, vm.recuperacion.value.codigo)
        vm.cerrarSesion()
        assertNull(vm.recuperacion.value.codigo)
    }

    private fun sesion() = SesionApi("jwt", UsuarioApi(
        1L, perfil.nombre, perfil.correo, perfil.direccion, perfil.rol, perfil.granjasIds
    ))
}
