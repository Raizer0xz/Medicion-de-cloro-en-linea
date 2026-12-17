package com.example.medicindecloroenlnea.domain.model

data class CoordenadasClima(
    val latitud: Double,
    val longitud: Double
) {
    companion object {
        fun parse(latitud: String, longitud: String): CoordenadasClima? {
            val latitude = latitud.toDoubleOrNull() ?: return null
            val longitude = longitud.toDoubleOrNull() ?: return null
            if (!latitude.isFinite() || latitude !in -90.0..90.0) return null
            if (!longitude.isFinite() || longitude !in -180.0..180.0) return null
            return CoordenadasClima(latitude, longitude)
        }
    }
}

data class ClimaActual(
    val temperaturaCelsius: Double,
    val humedadRelativa: Int,
    val precipitacionMm: Double,
    val codigo: Int
)

fun descripcionCodigoClima(codigo: Int): String = when (codigo) {
    0 -> "Despejado"
    1, 2, 3 -> "Parcialmente nublado"
    45, 48 -> "Neblina"
    in 51..57 -> "Llovizna"
    in 61..67 -> "Lluvia"
    in 71..77 -> "Nieve"
    in 80..82 -> "Chubascos"
    85, 86 -> "Chubascos de nieve"
    in 95..99 -> "Tormenta"
    else -> "Condición no disponible"
}
