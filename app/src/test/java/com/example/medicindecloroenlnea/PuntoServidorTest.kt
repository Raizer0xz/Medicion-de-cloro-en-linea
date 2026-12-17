package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.remote.PuntoServidor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PuntoServidorTest {
    private val punto = PuntoServidor(
        granjaId = 1, nombre = "N".repeat(100), codigo = "C".repeat(30),
        galpon = "G".repeat(100), tipo = "T".repeat(50), densidad = "D".repeat(50)
    )

    @Test fun aceptaLosLimitesExactosAlCrearYEditar() {
        assertTrue(punto.valido())
        assertTrue(punto.copy(id = 9, nombre = "Patio", codigo = "A").valido())
    }

    @Test fun rechazaCamposVaciosYGranjasSinIdentificador() {
        listOf(punto.copy(granjaId = 0), punto.copy(nombre = "  "), punto.copy(codigo = ""),
            punto.copy(galpon = "\t"), punto.copy(tipo = " "), punto.copy(densidad = ""))
            .forEach { assertFalse(it.valido()) }
    }

    @Test fun rechazaCadaCampoQueExcedeElLimiteDelServidor() {
        listOf(punto.copy(nombre = punto.nombre + "x"), punto.copy(codigo = punto.codigo + "x"),
            punto.copy(galpon = punto.galpon + "x"), punto.copy(tipo = punto.tipo + "x"),
            punto.copy(densidad = punto.densidad + "x")).forEach { assertFalse(it.valido()) }
    }
}
