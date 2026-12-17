package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.local.*
import com.example.medicindecloroenlnea.data.local.room.*
import com.example.medicindecloroenlnea.data.repository.GestionPuntosRepository
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository
import com.example.medicindecloroenlnea.domain.model.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.*

class PersistenciaRepositoriosTest {
    private val fecha = "2026-12-07T18:05:00"
    private val rango = RangoCloro()
    private val granjas = listOf(7)
    private val jefatura = RolUsuario.JEFATURA
    private val punto = PuntoRoomEntity(
        id = 9, granjaId = 7, nombre = "Estanque", codigo = "E01", galpon = "Área central",
        tipo = "Estanque", nivel = 4.0, actualizado = fecha
    )

    @Test fun consultasLocalesConservanIdentidadEstadoYDatosDeEvidencia() = runTest {
        val db = mock(CloroLocalDatabase::class.java)
        val repo = LocalCloroRepository(db)
        val almacenado = PuntoLocal(9, 7, "Estanque", "E01", "Área central", "Estanque", 1.5, fecha, rango)
        val medicion = MedicionLocal(20, 9, 1.5, fecha, EstadoCloro.CRITICO, DireccionDesviacion.INSUFICIENTE, false)
        val alerta = AlertaLocal(21, 9, 7, "Estanque", 1.5, fecha, EstadoCloro.CRITICO,
            DireccionDesviacion.INSUFICIENTE, false, null, true, false)
        val accion = AccionLocal(22, 21, 9, 20, "Revisar clorador", "Ada", fecha, "ABIERTA", "foto.jpg")
        `when`(db.cambios).thenReturn(MutableSharedFlow())
        `when`(db.obtenerGranjas(null)).thenReturn(listOf(7 to "El Roble", 8 to "Santa Rosa"))
        `when`(db.obtenerGranjas(granjas)).thenReturn(listOf(7 to "El Roble"))
        `when`(db.obtenerPuntos(7, null)).thenReturn(listOf(almacenado))
        `when`(db.obtenerPuntos(7, granjas)).thenReturn(listOf(almacenado))
        `when`(db.obtenerMediciones(9, null)).thenReturn(listOf(medicion))
        `when`(db.obtenerMediciones(9, granjas)).thenReturn(listOf(medicion))
        `when`(db.obtenerAlertas()).thenReturn(listOf(alerta))
        `when`(db.obtenerAcciones(21)).thenReturn(listOf(accion))
        `when`(db.contarPendientesSincronizacion(granjas)).thenReturn(2)

        assertEquals(2, repo.obtenerGranjas().first().size)
        assertEquals(Granja(7, "El Roble"), repo.obtenerGranjas(granjas).first().single())
        val vistaPunto = repo.obtenerPuntos(7).first().single()
        assertEquals(EstadoCloro.CRITICO, vistaPunto.estado)
        assertEquals("E01", vistaPunto.codigo)
        assertEquals(vistaPunto, repo.obtenerPuntos(7, granjas).first().single())
        val vistaMedicion = repo.obtenerMediciones(9).first().single()
        assertFalse(vistaMedicion.sincronizada)
        assertEquals(vistaMedicion, repo.obtenerMediciones(9, granjas).first().single())
        assertEquals(alerta.id.toInt(), repo.obtenerAlertas().first().single().id)
        assertEquals(alerta, repo.obtenerAlertasLocales().first().single())
        assertEquals("foto.jpg", repo.obtenerAcciones(21).first().single().fotoUri)
        assertEquals(2, repo.obtenerPendientesSincronizacion(granjas).first())
    }

    @Test fun operacionesLocalesDeleganLaIdentidadYBloqueanMedicionesSinAsignacion() {
        val db = mock(CloroLocalDatabase::class.java)
        val repo = LocalCloroRepository(db)
        val usuario = UsuarioAutenticado(4, "Ada", "ada@example.com", "Calle 1", jefatura, granjas)
        `when`(db.obtenerGranjasUsuario(4)).thenReturn(granjas)
        `when`(db.obtenerGranjasUsuario(5)).thenReturn(listOf(8))
        `when`(db.registrarMedicion(9, 4.0, 4)).thenReturn(true)
        `when`(db.estadoMedicion(9, 4.0, granjas)).thenReturn(EstadoCloro.NORMAL)
        `when`(db.registrarUsuario("Ada", usuario.correo, "Calle 1", "clave", jefatura, granjas)).thenReturn(usuario)
        `when`(db.autenticar(usuario.correo, "clave")).thenReturn(usuario)
        `when`(db.registrarAccion(21, "Revisar", "foto.jpg", "Ada", 4, granjas)).thenReturn(true)
        `when`(db.cerrarAlerta(21, 4)).thenReturn(true)

        assertFalse(repo.registrarMedicion(9, 4.0, 5, granjas))
        verify(db, never()).registrarMedicion(9, 4.0, 5)
        assertTrue(repo.registrarMedicion(9, 4.0, 4, granjas))
        assertEquals(EstadoCloro.NORMAL, repo.estadoMedicion(9, 4.0, granjas))
        assertEquals(usuario, repo.registrarUsuario("Ada", usuario.correo, "Calle 1", "clave", jefatura, granjas))
        assertEquals(usuario, repo.autenticar(usuario.correo, "clave"))
        assertTrue(repo.registrarAccion(21, "Revisar", "foto.jpg", "Ada", 4, granjas))
        assertTrue(repo.cerrarAlerta(21, 4))
        repo.simularMediciones()
        verify(db).simularMediciones()
    }

    @Test fun altaDePuntosRespetaPermisoRangoYAlertaInicial() = runTest {
        val dao = mock(PuntoRoomDao::class.java)
        var cambios = 0
        val repo = GestionPuntosRepository(dao) { cambios++ }
        assertFalse(repo.crearPunto(null, jefatura, granjas, 7, "A", "E", "G", "T", 4.0).exitoso)
        assertFalse(repo.crearPunto(4, jefatura, granjas, 8, "A", "E", "G", "T", 4.0).exitoso)
        assertFalse(repo.crearPunto(4, jefatura, granjas, 7, "A", "E", "G", "T", Double.NaN).exitoso)
        verifyNoInteractions(dao)
        assertTrue(repo.crearPunto(4, jefatura, granjas, 7, " A ", "E", "G", "T", 1.0).exitoso)
        assertTrue(repo.crearPunto(4, jefatura, granjas, 7, " B ", "F", "G", "T", 4.0).exitoso)
        assertEquals(2, cambios)
        val puntos = ArgumentCaptor.forClass(PuntoRoomEntity::class.java)
        val mediciones = ArgumentCaptor.forClass(MedicionRoomEntity::class.java)
        val alertas = ArgumentCaptor.forClass(AlertaRoomEntity::class.java)
        val medicionTemporal = MedicionRoomEntity(puntoId = 0, nivel = 4.0, fechaHora = fecha,
            estado = "NORMAL", direccion = null, usuarioId = 4)
        verify(dao, times(2)).crearPuntoConMedicionInicial(
            puntos.capture() ?: punto, mediciones.capture() ?: medicionTemporal, alertas.capture()
        )
        assertEquals(listOf("A", "B"), puntos.allValues.map { it.nombre })
        assertEquals(listOf("CRITICO", "NORMAL"), mediciones.allValues.map { it.estado })
        assertEquals("INSUFICIENTE", alertas.allValues.first().direccion)
        assertNull(alertas.allValues.last())
    }

    @Test fun editarYEliminarPuntosProtegeLosDatosAnteFallosDelDao() = runTest {
        val dao = mock(PuntoRoomDao::class.java)
        var cambios = 0
        val repo = GestionPuntosRepository(dao) { cambios++ }
        `when`(dao.obtenerPunto(9)).thenReturn(punto)
        `when`(dao.observarGranjas(granjas)).thenReturn(flowOf(listOf(GranjaRoomEntity(7, "El Roble"))))
        `when`(dao.observarPuntos(granjas)).thenReturn(flowOf(listOf(punto)))
        assertTrue(repo.observarGranjas(emptyList()).first().isEmpty())
        assertTrue(repo.observarPuntos(emptyList()).first().isEmpty())
        assertEquals(7, repo.observarGranjas(granjas).first().single().id)
        assertEquals(rango, repo.observarPuntos(granjas).first().single().rango)
        assertFalse(repo.actualizarPunto(4, jefatura, granjas, 8, "A", "E", "G", "T").exitoso)
        assertFalse(repo.actualizarPunto(4, jefatura, emptyList(), 9, "A", "E", "G", "T").exitoso)
        assertFalse(repo.actualizarPunto(4, jefatura, granjas, 9, " ", "E", "G", "T").exitoso)
        val actualizado = punto.copy(nombre = "A", codigo = "E", galpon = "G", tipo = "T")
        `when`(dao.actualizarPunto(actualizado)).thenReturn(0, 1)
        assertFalse(repo.actualizarPunto(4, jefatura, granjas, 9, "A", "E", "G", "T").exitoso)
        assertTrue(repo.actualizarPunto(4, jefatura, granjas, 9, " A ", "E", "G", "T").exitoso)
        assertFalse(repo.eliminarPunto(4, jefatura, granjas, 8).exitoso)
        assertFalse(repo.eliminarPunto(4, RolUsuario.OPERARIO, granjas, 9).exitoso)
        `when`(dao.eliminarSiNoTieneHistorial(punto)).thenReturn(false, true)
        assertFalse(repo.eliminarPunto(4, jefatura, granjas, 9).exitoso)
        assertTrue(repo.eliminarPunto(4, jefatura, granjas, 9).exitoso)
        assertEquals(2, cambios)
    }
}
