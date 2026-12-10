package com.example.medicindecloroenlnea

import android.app.Application
import com.example.medicindecloroenlnea.data.local.AlertaLocal
import com.example.medicindecloroenlnea.data.local.SolicitudMedicion
import com.example.medicindecloroenlnea.data.local.SolicitudesMedicion
import com.example.medicindecloroenlnea.data.repository.CloroRemotoRepository
import com.example.medicindecloroenlnea.data.repository.GestionPuntosRepository
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.data.repository.ResultadoApi
import com.example.medicindecloroenlnea.data.repository.ResultadoGestionPuntos
import com.example.medicindecloroenlnea.domain.model.*
import com.example.medicindecloroenlnea.ui.viewmodels.*
import java.math.BigDecimal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.eq
import org.mockito.ArgumentCaptor

@OptIn(ExperimentalCoroutinesApi::class)
class FlujosMedicionViewModelsTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val app = mock(Application::class.java)
    private val remoto = mock(CloroRemotoRepository::class.java)
    private val local = mock(LocalCloroRepository::class.java)
    private val pendientes = mock(SolicitudesMedicion::class.java)
    private val granjas = listOf(Granja(7, "El Roble"), Granja(8, "Santa Rosa"))
    private val ids = granjas.map(Granja::id)
    private val punto = PuntoMedicion(9, 7, "Estanque", 4.0, EstadoCloro.NORMAL, "2026-12-09")
    private val medicion = Medicion(20, 9, 4.0, "2026-12-09", EstadoCloro.NORMAL)

    @Before fun preparar() { Dispatchers.setMain(dispatcher) }
    @After fun limpiar() { Dispatchers.resetMain() }

    @Test fun granjasRemotasSeleccionanSoloGranjasAsignadasYPermitenRecargar() = runTest(dispatcher) {
        val vm = GranjasViewModel(app, remoto) { local }
        `when`(remoto.granjas("jwt")).thenReturn(ResultadoApi.Error("Red"), ResultadoApi.Exito(granjas))
        `when`(remoto.puntos("jwt")).thenReturn(ResultadoApi.Error("API"), ResultadoApi.Exito(listOf(punto)))
        vm.configurarAcceso(ids, 4, "jwt")
        assertEquals("Red", vm.uiState.value.error)
        vm.recargar()
        assertEquals("API", vm.uiState.value.error)
        vm.recargar()
        assertEquals(7, vm.uiState.value.granjaSeleccionada)
        assertEquals(listOf(punto), vm.uiState.value.puntos)
        vm.seleccionarGranja(99)
        assertEquals(7, vm.uiState.value.granjaSeleccionada)
        vm.seleccionarGranja(8)
        assertTrue(vm.uiState.value.puntos.isEmpty())
        vm.recargar()
        assertEquals(8, vm.uiState.value.granjaSeleccionada)
        verifyNoInteractions(local)
    }

    @Test fun granjasLocalesInformanPendientesYResultadoDelRegistro() = runTest(dispatcher) {
        val vm = GranjasViewModel(app, remoto) { local }
        `when`(local.obtenerGranjas(ids)).thenReturn(flowOf(granjas))
        `when`(local.obtenerPuntos(7, ids)).thenReturn(flowOf(listOf(punto)))
        `when`(local.obtenerPuntos(8, ids)).thenReturn(flowOf(emptyList()))
        `when`(local.obtenerPendientesSincronizacion(ids)).thenReturn(flowOf(3))
        vm.configurarAcceso(ids, 4)
        vm.configurarAcceso(ids, 4)
        verify(local).obtenerGranjas(ids)
        assertEquals(3, vm.uiState.value.pendientesSincronizacion)
        vm.seleccionarGranja(99)
        assertEquals(listOf(punto), vm.uiState.value.puntos)
        vm.seleccionarGranja(8)
        assertTrue(vm.uiState.value.puntos.isEmpty())
        `when`(local.registrarMedicion(9, 4.0, 4, ids)).thenReturn(false, true)
        val fallo = CompletableDeferred<Boolean>()
        vm.registrarMedicion(9, 4.0) { fallo.complete(it) }
        assertFalse(fallo.await())
        assertNotNull(vm.uiState.value.error)
        val guardada = CompletableDeferred<Boolean>()
        vm.registrarMedicion(9, 4.0) { guardada.complete(it) }
        assertTrue(guardada.await())
        assertNull(vm.uiState.value.error)
    }

    @Test fun historialRemotoReutilizaClaveYRefrescaAlConfirmar() = runTest(dispatcher) {
        val vm = HistorialViewModel(app, remoto, { local }, { pendientes })
        val clave = SolicitudMedicion("4:9:4.000", "id-solicitud")
        val valor = BigDecimal("4.000")
        `when`(remoto.historial("jwt", 9)).thenReturn(
            ResultadoApi.Error("Sin red"), ResultadoApi.Exito(emptyList()), ResultadoApi.Exito(listOf(medicion))
        )
        `when`(pendientes.abrir(4, 9, valor)).thenReturn(null, clave, clave, clave)
        `when`(remoto.guardarMedicion("jwt", 9, valor, clave.id)).thenReturn(
            ResultadoApi.Error("Reintenta", reintentar = true),
            ResultadoApi.Exito(medicion),
            ResultadoApi.Error("Inválida")
        )
        vm.configurar(9, 4, ids, "jwt")
        assertEquals("Sin red", vm.uiState.value.errorCarga)
        vm.recargar()
        assertFalse(vm.uiState.value.cargando)
        vm.registrarMedicion(9, 99.0) { ok, _ -> assertFalse(ok) }
        assertTrue(vm.uiState.value.errorGuardado.orEmpty().contains("20"))
        vm.registrarMedicion(9, 4.0) { ok, _ -> assertFalse(ok) }
        assertTrue(vm.uiState.value.errorGuardado.orEmpty().contains("forma segura"))
        vm.registrarMedicion(9, 4.0) { ok, _ -> assertFalse(ok) }
        verify(pendientes, never()).cerrar(clave)
        vm.registrarMedicion(9, 4.0) { ok, estado ->
            assertTrue(ok)
            assertEquals(EstadoCloro.NORMAL, estado)
        }
        verify(remoto, times(2)).guardarMedicion("jwt", 9, valor, clave.id)
        assertEquals(medicion, vm.uiState.value.medicionConfirmada)
        assertEquals(listOf(medicion), vm.uiState.value.mediciones)
        vm.reconocerMedicionConfirmada()
        assertNull(vm.uiState.value.medicionConfirmada)
        vm.registrarMedicion(9, 4.0) { ok, _ -> assertFalse(ok) }
        verify(pendientes, times(2)).cerrar(clave)
        assertEquals("Inválida", vm.uiState.value.errorGuardado)
    }

    @Test fun historialLocalUsaElEstadoPersistidoSoloAlGuardar() = runTest(dispatcher) {
        val vm = HistorialViewModel(app, remoto, { local }, { pendientes })
        `when`(local.obtenerMediciones(9, ids)).thenReturn(flowOf(listOf(medicion)))
        `when`(local.registrarMedicion(9, 4.0, 4, ids)).thenReturn(false, true)
        `when`(local.estadoMedicion(9, 4.0, ids)).thenReturn(EstadoCloro.NORMAL)
        vm.configurar(9, 4, ids)
        vm.configurar(9, 4, ids)
        verify(local).obtenerMediciones(9, ids)
        assertEquals(listOf(medicion), vm.uiState.value.mediciones)
        val fallo = CompletableDeferred<Pair<Boolean, EstadoCloro?>>()
        vm.registrarMedicion(9, 4.0) { guardada, estado -> fallo.complete(guardada to estado) }
        assertEquals(false to null, fallo.await())
        val exito = CompletableDeferred<Pair<Boolean, EstadoCloro?>>()
        vm.registrarMedicion(9, 4.0) { guardada, estado -> exito.complete(guardada to estado) }
        assertEquals(true to EstadoCloro.NORMAL, exito.await())
    }

    @Test fun historialEditaOEliminaYConservaElRegistroSiLaApiRechazaElCambio() = runTest(dispatcher) {
        val vm = HistorialViewModel(app, remoto, { local }, { pendientes })
        val actualizada = medicion.copy(nivelCloro = 4.5)
        `when`(remoto.historial("jwt", 9)).thenReturn(ResultadoApi.Exito(listOf(medicion)),
            ResultadoApi.Exito(listOf(actualizada)), ResultadoApi.Exito(emptyList()))
        `when`(remoto.editarMedicion("jwt", medicion, BigDecimal("4.500"))).thenReturn(ResultadoApi.Exito(actualizada))
        `when`(remoto.eliminarMedicion("jwt", actualizada.id)).thenReturn(
            ResultadoApi.Error("Medición asociada a una alerta"), ResultadoApi.Exito(Unit))
        vm.configurar(9, 4, ids, "jwt")
        vm.editarMedicion(medicion, Double.NaN)
        assertNotNull(vm.uiState.value.errorGuardado)
        vm.editarMedicion(medicion, 4.5)
        assertEquals(listOf(actualizada), vm.uiState.value.mediciones)
        assertEquals("Medición actualizada.", vm.uiState.value.mensajeCambio)
        vm.limpiarResultadoCambio()
        vm.eliminarMedicion(actualizada)
        assertNotNull(vm.uiState.value.errorGuardado)
        assertEquals(listOf(actualizada), vm.uiState.value.mediciones)
        vm.eliminarMedicion(actualizada)
        assertEquals("Medición eliminada.", vm.uiState.value.mensajeCambio)
        assertTrue(vm.uiState.value.mediciones.isEmpty())
    }

    @Test fun gestionLocalTraduceFallosYNoCierraElFormularioAntesDeGuardar() = runTest(dispatcher) {
        val gestion = mock(GestionPuntosRepository::class.java)
        val vm = GestionPuntosViewModel(app, remoto) { gestion }
        val usuario = UsuarioUiState(id = 4, rol = RolUsuario.SUPERVISOR, granjasIds = ids)
        `when`(gestion.observarGranjas(ids)).thenReturn(flowOf(granjas))
        `when`(gestion.observarPuntos(ids)).thenReturn(flow { error("DB") })
        vm.configurar(usuario)
        assertTrue(vm.uiState.value.error.orEmpty().contains("DB"))
        vm.configurar(usuario.copy(id = 5))
        `when`(gestion.observarPuntos(ids)).thenReturn(flowOf(listOf(punto)))
        vm.configurar(usuario)
        assertEquals(listOf(punto), vm.uiState.value.puntos)
        vm.guardar(null, 7, "P", "E", "G", "T", "inválido") { ok -> assertFalse(ok) }
        assertTrue(vm.uiState.value.error.orEmpty().contains("nivel inicial"))
        `when`(gestion.crearPunto(4, usuario.rol, ids, 7, "P", "E", "G", "T", 4.0))
            .thenReturn(ResultadoGestionPuntos(true, "Creado"))
        vm.guardar(null, 7, "P", "E", "G", "T", "4,0") { ok -> assertTrue(ok) }
        assertEquals("Creado", vm.uiState.value.mensaje)
        `when`(gestion.actualizarPunto(4, usuario.rol, ids, 9, "P", "E", "G", "T"))
            .thenThrow(IllegalStateException("Edición fallida"))
        vm.guardar(9, 7, "P", "E", "G", "T", "") { ok -> assertFalse(ok) }
        assertEquals("Edición fallida", vm.uiState.value.error)
        `when`(gestion.eliminarPunto(4, usuario.rol, ids, 9))
            .thenReturn(ResultadoGestionPuntos(false, "Tiene historial"))
        vm.eliminar(9)
        assertEquals("Tiene historial", vm.uiState.value.error)
    }

    @Test fun alertasLocalesFiltranGranjasYRegistranLaIdentidadDelResponsable() = runTest(dispatcher) {
        val vm = AlertasViewModel(app, remoto) { local }
        val alerta = AlertaLocal(10, 9, 7, "Estanque", 1.0, "2026-12-09",
            EstadoCloro.CRITICO, DireccionDesviacion.INSUFICIENTE, false, null, false, false)
        `when`(local.obtenerAlertasLocales()).thenReturn(flowOf(listOf(alerta, alerta.copy(id = 11, granjaId = 90))))
        `when`(local.obtenerPendientesSincronizacion(ids)).thenReturn(flowOf(2))
        `when`(local.obtenerAcciones(10)).thenReturn(flowOf(emptyList()))
        vm.registrarAccion(10, "Revisar", null) { assertFalse(it) }
        vm.cerrarAlerta(10) { assertFalse(it) }
        vm.configurarUsuario(4, "Ada", RolUsuario.SUPERVISOR, ids)
        assertEquals(listOf(alerta), vm.uiState.value.alertas)
        assertEquals(2, vm.uiState.value.pendientesSincronizacion)
        assertNotNull(vm.obtenerAcciones(10))
        `when`(local.registrarAccion(10, "Revisar", null, "Ada", 4, ids)).thenReturn(true)
        `when`(local.cerrarAlerta(10, 4)).thenReturn(true)
        val accion = CompletableDeferred<Boolean>()
        val cierre = CompletableDeferred<Boolean>()
        val evidencia = CompletableDeferred<Pair<String?, String?>>()
        vm.registrarAccion(10, "Revisar", null) { accion.complete(it) }
        vm.cerrarAlerta(10) { cierre.complete(it) }
        vm.guardarEvidencia { ruta, error -> evidencia.complete(ruta to error) }
        assertTrue(accion.await())
        assertTrue(cierre.await())
        assertEquals(null to null, evidencia.await())
    }

    @Test fun alertasRemotasAplicanElRolYConservanLaClaveDeAccionAlReintentar() = runTest(dispatcher) {
        val vm = AlertasViewModel(app, remoto) { local }
        val alerta = AlertaLocal(10, 9, 7, "Estanque", 1.0, "2026-12-09",
            EstadoCloro.CRITICO, DireccionDesviacion.INSUFICIENTE, false, null, false, false)
        val accion = Accion(16, 9, "Revisar", "Ada", "2026-12-09", alertaId = 10)
        `when`(remoto.alertas("jwt")).thenReturn(ResultadoApi.Error("Sin conexión"),
            ResultadoApi.Exito(listOf(alerta)), ResultadoApi.Exito(listOf(alerta.copy(tieneAccion = true))),
            ResultadoApi.Exito(listOf(alerta.copy(atendida = true))))
        `when`(remoto.acciones("jwt", 10)).thenReturn(ResultadoApi.Exito(listOf(accion)))
        `when`(remoto.guardarAccion(eq("jwt") ?: "", eq(10L), eq("Revisar") ?: "", anyString()))
            .thenReturn(ResultadoApi.Error("No disponible", true), ResultadoApi.Exito(accion))
        `when`(remoto.cerrarAlerta("jwt", 10)).thenReturn(ResultadoApi.Exito(alerta.copy(atendida = true)))
        vm.configurarUsuario(4, "Ada", RolUsuario.AUDITOR, ids, "jwt")
        assertEquals("Sin conexión", vm.uiState.value.error)
        vm.registrarAccion(10, "Revisar", null) { assertFalse(it) }
        vm.configurarUsuario(4, "Ada", RolUsuario.SUPERVISOR, ids, "jwt")
        assertEquals(listOf(accion), vm.obtenerAcciones(10).first())
        vm.registrarAccion(10, " ", null) { assertFalse(it) }
        assertNotNull(vm.uiState.value.error)
        vm.registrarAccion(10, "Revisar", null) { assertFalse(it) }
        assertEquals("No disponible", vm.uiState.value.error)
        vm.registrarAccion(10, " Revisar ", null) { assertTrue(it) }
        val captor = ArgumentCaptor.forClass(String::class.java)
        verify(remoto, times(2)).guardarAccion(eq("jwt") ?: "", eq(10L), eq("Revisar") ?: "",
            captor.capture() ?: "")
        assertEquals(1, captor.allValues.distinct().size)
        assertTrue(vm.uiState.value.alertas.single().tieneAccion)
        vm.cerrarAlerta(10) { assertTrue(it) }
        assertTrue(vm.uiState.value.alertas.single().atendida)
        verifyNoInteractions(local)
    }
}
