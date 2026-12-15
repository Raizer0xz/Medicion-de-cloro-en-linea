package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.remote.*
import com.example.medicindecloroenlnea.data.remote.OperacionCuenta.*
import org.junit.Assert.*
import org.junit.Test

class CuentaRemotaTest {
    private fun error(accion: OperacionCuenta, correo: String = "demo@example.com",
                      clave: String = "Clave123", codigo: String = "a_B-".repeat(8),
                      nombre: String = "Ana", direccion: String = "Sur") =
        validarCuenta(accion, correo, clave, codigo, nombre, direccion)

    @Test fun aceptaDatosValidos() {
        OperacionCuenta.values().forEach { assertNull(error(it)) }
    }

    @Test fun exigeCorreoYClaveEnTodaOperacion() {
        OperacionCuenta.values().forEach {
            assertNotNull(error(it, correo = "demo"))
            assertNotNull(error(it, clave = "  "))
            assertNotNull(error(it, clave = "á".repeat(37)))
        }
    }

    @Test fun validaCodigoSoloAlRecuperar() {
        for (valor in listOf("", "a".repeat(31), "a".repeat(33), "*".repeat(32))) {
            assertNotNull(error(RECUPERAR, codigo = valor))
            assertNull(error(GENERAR, codigo = valor))
        }
        assertNotNull(error(RECUPERAR, clave = "1234567"))
    }

    @Test fun verificaLimitesDePerfil() {
        assertNotNull(error(REGISTRAR, nombre = " "))
        assertNotNull(error(REGISTRAR, direccion = " "))
        assertNotNull(error(REGISTRAR, nombre = "a".repeat(121)))
        assertNotNull(error(REGISTRAR, direccion = "b".repeat(181)))
        assertNull(error(REGISTRAR, nombre = "a".repeat(120), direccion = "b".repeat(180)))
    }
}
