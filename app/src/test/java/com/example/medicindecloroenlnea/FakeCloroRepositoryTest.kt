package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.repository.FakeCloroRepository
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeCloroRepositoryTest {
    private val repository = FakeCloroRepository()

    @Test fun puntosSeSeparanPorGranja() = runBlocking {
        val farms = repository.obtenerGranjas().first()
        val points = farms.flatMap { farm ->
            repository.obtenerPuntos(farm.id).first().also { list ->
                assertTrue(list.all { it.granjaId == farm.id })
            }
        }
        assertTrue(farms.isNotEmpty())
        assertEquals(points.size, points.map { it.id }.distinct().size)
        assertTrue(repository.obtenerPuntos(-1).first().isEmpty())
    }

    @Test fun historialSoloIncluyeElPuntoSolicitado() = runBlocking {
        val points = repository.obtenerGranjas().first().flatMap {
            repository.obtenerPuntos(it.id).first()
        }
        for (point in points) {
            val history = repository.obtenerMediciones(point.id).first()
            assertFalse(history.isEmpty())
            assertTrue(history.all { it.puntoId == point.id })
            assertEquals(history.size, history.map { it.id }.distinct().size)
        }
        assertTrue(repository.obtenerMediciones(-1).first().isEmpty())
    }

    @Test fun alertasCorrespondenAPuntosFueraDelRangoNormal() = runBlocking {
        val points = repository.obtenerGranjas().first().flatMap {
            repository.obtenerPuntos(it.id).first()
        }.associateBy { it.id }
        val alerts = repository.obtenerAlertas().first()
        assertTrue(alerts.isNotEmpty())
        alerts.forEach { alert ->
            val point = requireNotNull(points[alert.puntoId])
            assertTrue(point.estado != EstadoCloro.NORMAL)
            assertEquals(point.estado, alert.estado)
            assertEquals(point.nivelActual, alert.nivelCloro, 0.0)
        }
    }
}
