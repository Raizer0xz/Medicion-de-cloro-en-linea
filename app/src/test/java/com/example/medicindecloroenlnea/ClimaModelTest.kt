package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.remote.OpenMeteoResponse
import com.example.medicindecloroenlnea.domain.model.CoordenadasClima
import com.example.medicindecloroenlnea.domain.model.descripcionCodigoClima
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ClimaModelTest {
    @Test
    fun validaCoordenadasIncluyendoSusLimites() {
        val coordenadas = requireNotNull(CoordenadasClima.parse("-90", "180"))
        assertEquals(-90.0, coordenadas.latitud, 0.0)
        assertEquals(180.0, coordenadas.longitud, 0.0)
        val copia = coordenadas.copy(longitud = 0.0)
        assertEquals(-90.0, copia.component1(), 0.0)
        assertEquals(0.0, copia.component2(), 0.0)
        assertEquals(coordenadas, CoordenadasClima(-90.0, 180.0))
        assertEquals(coordenadas.hashCode(), CoordenadasClima(-90.0, 180.0).hashCode())
        assertNotNull(coordenadas.toString())
        assertNotNull(CoordenadasClima.parse("90", "-180"))
        assertNull(CoordenadasClima.parse("90.01", "0"))
        assertNull(CoordenadasClima.parse("0", "-180.01"))
        assertNull(CoordenadasClima.parse("NaN", "0"))
        assertNull(CoordenadasClima.parse("texto", "0"))
    }

    @Test
    fun traduceCodigosMeteorologicosConocidosYDesconocidos() {
        assertEquals("Despejado", descripcionCodigoClima(0))
        listOf(1, 2, 3).forEach { assertEquals("Parcialmente nublado", descripcionCodigoClima(it)) }
        listOf(45, 48).forEach { assertEquals("Neblina", descripcionCodigoClima(it)) }
        listOf(51, 57).forEach { assertEquals("Llovizna", descripcionCodigoClima(it)) }
        assertEquals("Lluvia", descripcionCodigoClima(63))
        listOf(71, 77).forEach { assertEquals("Nieve", descripcionCodigoClima(it)) }
        listOf(80, 82).forEach { assertEquals("Chubascos", descripcionCodigoClima(it)) }
        listOf(85, 86).forEach { assertEquals("Chubascos de nieve", descripcionCodigoClima(it)) }
        assertEquals("Tormenta", descripcionCodigoClima(95))
        assertEquals("Condición no disponible", descripcionCodigoClima(100))
    }

    @Test
    fun interpretaLaRespuestaActualDeOpenMeteo() {
        val response = Gson().fromJson(
            """
                {"current":{"temperature_2m":18.5,"relative_humidity_2m":62,
                "precipitation":0.0,"weather_code":2}}
            """.trimIndent(),
            OpenMeteoResponse::class.java
        )

        val current = requireNotNull(response.current)
        assertEquals(18.5, requireNotNull(current.temperaturaCelsius), 0.0)
        assertEquals(62, requireNotNull(current.humedadRelativa))
        assertEquals(0.0, requireNotNull(current.precipitation), 0.0)
        assertEquals(2, requireNotNull(current.codigo))
    }
}
