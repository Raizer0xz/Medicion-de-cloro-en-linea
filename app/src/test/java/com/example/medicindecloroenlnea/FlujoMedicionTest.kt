package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.repository.FakeCloroRepository
import com.example.medicindecloroenlnea.domain.model.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FlujoMedicionTest {
    @Test fun cadaGranjaMuestraSoloSusPuntos() = runBlocking {
        val repo = FakeCloroRepository()
        val granjas = repo.obtenerGranjas().first()
        assertTrue(granjas.size >= 2)
        for (granja in granjas) {
            val puntos = repo.obtenerPuntos(granja.id).first()
            assertTrue(granja.nombre.isNotBlank())
            assertTrue(puntos.isNotEmpty())
            assertTrue(puntos.all { it.granjaId == granja.id })
        }
        assertTrue(repo.obtenerPuntos(-1).first().isEmpty())
    }

    @Test fun ultimaMedicionCoincideConElPanelYElHistorialNoMezclaPuntos() = runBlocking {
        val repo = FakeCloroRepository()
        for (punto in repo.obtenerPuntos(1).first()) {
            val historial = repo.obtenerMediciones(punto.id).first()
            assertTrue(historial.all { it.puntoId == punto.id })
            val ultima = historial.maxBy { it.fechaHora }
            assertEquals(punto.nivelActual, ultima.nivelCloro, 0.00001)
            assertEquals(punto.estado, ultima.estado)
            assertEquals(punto.ultimaActualizacion, ultima.fechaHora)
            assertEquals(punto.rango.estado(ultima.nivelCloro), ultima.estado)
        }
    }

    @Test fun alertaSeVinculaConElPuntoFueraDeRango() = runBlocking {
        val repo = FakeCloroRepository()
        val puntos = repo.obtenerGranjas().first().flatMap { repo.obtenerPuntos(it.id).first() }
        val alertas = repo.obtenerAlertas().first()
        assertEquals(puntos.filter { it.estado != EstadoCloro.NORMAL }.map { it.id }.toSet(),
            alertas.map { it.puntoId }.toSet())
        for (alerta in alertas) {
            val punto = puntos.single { it.id == alerta.puntoId }
            assertEquals(punto.nivelActual, alerta.nivelCloro, 0.0)
            assertEquals(punto.estado, alerta.estado)
            assertFalse(alerta.atendida)
        }
    }

    @Test fun sincronizarConservaIdentidadAutorYValor() {
        val pendiente = Medicion(7, 4, 1.9, "08:30", EstadoCloro.CRITICO,
            DireccionDesviacion.INSUFICIENTE, false, "Operario")
        val enviada = pendiente.copy(sincronizada = true)
        assertFalse(pendiente.sincronizada)
        assertTrue(enviada.sincronizada)
        assertEquals(7, enviada.id)
        assertEquals(4, enviada.puntoId)
        assertEquals("Operario", enviada.registradaPor)
        assertEquals(1.9, enviada.nivelCloro, 0.0)
        assertEquals(DireccionDesviacion.INSUFICIENTE, enviada.direccion)
    }

    @Test fun accionNuevaQuedaAbiertaYVinculadaALaMedicion() {
        val alerta = Alerta(9, 4, 6.1, EstadoCloro.CRITICO, "08:30", false,
            medicionId = 8, direccion = DireccionDesviacion.EXCESIVO)
        val accion = Accion(3, alerta.puntoId, "Revisar equipo", "Supervisor", "08:35",
            alerta.id, medicionId = alerta.medicionId)
        assertEquals(9, accion.alertaId)
        assertEquals(4, accion.puntoId)
        assertEquals(8, accion.medicionId)
        assertEquals("ABIERTA", accion.estado)
        assertNull(accion.fotoUri)
        assertNull(alerta.cerradaPor)
        assertNull(alerta.medicionVerificadaId)
    }

    @Test fun limitesIgualesOInvertidosSonInvalidos() {
        for (valores in listOf(listOf(3,3,5,6), listOf(2,5,4,6), listOf(2,3,6,6))) {
            assertThrows(IllegalArgumentException::class.java) {
                RangoCloro(valores[0].toDouble(), valores[1].toDouble(),
                    valores[2].toDouble(), valores[3].toDouble())
            }
        }
    }

    @Test fun dentroDelRangoPersonalizadoNoHayDesviacion() {
        val rango = RangoCloro(1.0, 2.0, 4.0, 5.0)
        for (nivel in listOf(2.0,3.0,4.0)) {
            assertEquals(EstadoCloro.NORMAL, calcularEstado(nivel, rango))
            assertNull(calcularDireccion(nivel, rango))
        }
    }

    @Test fun cadaErrorPorSeparadoBloqueaElRegistro() {
        val errores = listOf(UsuarioErrores(nombre="nombre"), UsuarioErrores(correo="correo"),
            UsuarioErrores(clave="clave"), UsuarioErrores(direccion="direccion"),
            UsuarioErrores(granjas="granja"), UsuarioErrores(aceptaTerminos="terminos"))
        assertTrue(errores.all { it.tieneErrores() })
        assertFalse(UsuarioErrores().tieneErrores())
    }
}
