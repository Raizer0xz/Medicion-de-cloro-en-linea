package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.data.remote.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CuentaRemotaFlujoTest {
    private class CuentaApiFalsa : CuentaApi {
        val llamadas = mutableListOf<String>()
        var login: ApiLoginRequest? = null
        var autorizacion: String? = null
        var clave: ClaveActual? = null
        var recuperacion: Recuperacion? = null
        var rechazarLogin = false

        override suspend fun identificar(datos: ApiLoginRequest): ApiAuthResponse {
            llamadas += "login"
            login = datos
            if (rechazarLogin) throw IllegalStateException("Credenciales inválidas")
            return ApiAuthResponse("token-reconfirmado", "Bearer",
                ApiUsuario(7, "Ana", "ana@example.invalid", "Sur", "OPERARIO", listOf(1)))
        }

        override suspend fun generar(token: String, clave: ClaveActual): CodigoCuenta {
            llamadas += "generar"
            autorizacion = token
            this.clave = clave
            return CodigoCuenta("a".repeat(32))
        }

        override suspend fun recuperar(solicitud: Recuperacion) {
            llamadas += "recuperar"
            recuperacion = solicitud
        }
    }

    @Test fun reconfirmaIdentidadAntesDeGenerarCodigo() = runBlocking {
        val api = CuentaApiFalsa()
        val codigo = CuentaRemota(api).generar(" ana@example.invalid ", "Clave123")
        assertEquals(listOf("login", "generar"), api.llamadas)
        assertEquals(ApiLoginRequest("ana@example.invalid", "Clave123"), api.login)
        assertEquals("Bearer token-reconfirmado", api.autorizacion)
        assertEquals(ClaveActual("Clave123"), api.clave)
        assertEquals("a".repeat(32), codigo)
    }

    @Test fun noGeneraCodigoSiLaIdentidadEsRechazada() = runBlocking {
        val api = CuentaApiFalsa().apply { rechazarLogin = true }
        val fallo = runCatching { CuentaRemota(api).generar("ana@example.invalid", "Incorrecta") }.exceptionOrNull()
        assertTrue(fallo is IllegalStateException)
        assertEquals(listOf("login"), api.llamadas)
        assertNull(api.autorizacion)
    }

    @Test fun recuperacionEnviaElCodigoSinSolicitarUnaSesion() = runBlocking {
        val api = CuentaApiFalsa()
        val solicitud = Recuperacion("ana@example.invalid", "a".repeat(32), "NuevaClave123")
        CuentaRemota(api).recuperar(solicitud)
        assertEquals(listOf("recuperar"), api.llamadas)
        assertEquals(solicitud, api.recuperacion)
    }
}
