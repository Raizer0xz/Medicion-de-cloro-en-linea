package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.domain.model.UsuarioUiState
import com.example.medicindecloroenlnea.domain.model.ValidacionUsuario
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class ValidacionUsuarioTest {
    @Test
    fun aceptaCuentaConDatosValidos() {
        assertFalse(ValidacionUsuario.validar(usuarioValido()).tieneErrores())
    }

    @Test
    fun identificaCamposObligatoriosYFaltaDeAsignacion() {
        val errors = ValidacionUsuario.validar(UsuarioUiState(granjasIds = emptyList()))

        assertNotNull(errors.nombre)
        assertNotNull(errors.correo)
        assertNotNull(errors.clave)
        assertNotNull(errors.direccion)
        assertNotNull(errors.granjas)
        assertNotNull(errors.aceptaTerminos)
    }

    @Test
    fun corregirLosCamposEliminaLosErrores() {
        val errors = ValidacionUsuario.validar(usuarioValido())

        assertNull(errors.nombre)
        assertNull(errors.correo)
        assertNull(errors.clave)
        assertNull(errors.direccion)
        assertNull(errors.granjas)
        assertNull(errors.aceptaTerminos)
    }

    @Test
    fun aceptaLosLimitesDeLaApiTrasRecortarDatosDeContacto() {
        val usuario = usuarioValido().copy(
            nombre = " " + "a".repeat(120) + " ",
            correo = " " + correoDeLongitud(180) + " ",
            direccion = " " + "b".repeat(180) + " ",
            clave = "c".repeat(71) + "9"
        )
        assertFalse(ValidacionUsuario.validar(usuario).tieneErrores())
    }

    @Test
    fun rechazaDatosQueSuperanLosLimitesDeRegistroAntesDeConectar() {
        val usuario = usuarioValido().copy(
            nombre = "a".repeat(121),
            correo = correoDeLongitud(181),
            direccion = "b".repeat(181),
            clave = "c".repeat(71) + "9 "
        )
        val errores = ValidacionUsuario.validar(usuario)
        assertNotNull(errores.nombre)
        assertNotNull(errores.correo)
        assertNotNull(errores.direccion)
        assertNotNull(errores.clave)
    }

    @Test
    fun mideElLimiteDeLaClaveEnBytesUtf8() {
        val usuario = usuarioValido().copy(clave = "ñ".repeat(35) + "ab")
        val limite = usuario.copy(clave = "ñ".repeat(35) + "a1")
        assertNull(ValidacionUsuario.validar(limite).clave)
        assertNotNull(ValidacionUsuario.validar(usuario.copy(clave = usuario.clave + "1")).clave)
    }

    @Test
    fun requiereNombreCompletoYClaveConNumero() {
        val usuario = usuarioValido().copy(nombre = " Li ", clave = "abcdefgh")
        val errores = ValidacionUsuario.validar(usuario)
        assertNotNull(errores.nombre)
        assertNotNull(errores.clave)
        val corregido = usuario.copy(nombre = "Lía", clave = "abcdefg9")
        assertFalse(ValidacionUsuario.validar(corregido).tieneErrores())
    }

    private fun correoDeLongitud(longitud: Int): String {
        val prefijo = "a".repeat(60) + "@" + "b".repeat(60) + "."
        return prefijo + "c".repeat(longitud - prefijo.length - 4) + ".org"
    }

    private fun usuarioValido() = UsuarioUiState(
        nombre = "Usuario de prueba",
        correo = "usuario@example.com",
        clave = "claveficticia1",
        direccion = "Dirección de prueba",
        aceptaTerminos = true
    )
}
