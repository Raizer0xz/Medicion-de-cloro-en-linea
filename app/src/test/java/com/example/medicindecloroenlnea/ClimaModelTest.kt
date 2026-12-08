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
        assertNotNull(CoordenadasClima.parse("-90", "180"))
        assertNotNull(CoordenadasClima.parse("90", "-180"))
        assertNull(CoordenadasClima.parse("90.01", "0"))
        assertNull(CoordenadasClima.parse("0", "-180.01"))
        assertNull(CoordenadasClima.parse("NaN", "0"))
        assertNull(CoordenadasClima.parse("texto", "0"))
    }

    @Test
    fun traduceCodigosMeteorologicosConocidosYDesconocidos() {
        assertEquals("Despejado", descripcionCodigoClima(0))
        assertEquals("Lluvia", descripcionCodigoClima(63))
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
