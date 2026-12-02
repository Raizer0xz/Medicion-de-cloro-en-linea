package com.example.medicindecloroenlnea.domain.model

object ValidacionUsuario {
    private const val LONGITUD_MINIMA_CLAVE = 8

    fun validar(usuario: UsuarioUiState): UsuarioErrores = UsuarioErrores(
        nombre = when {
            usuario.nombre.isBlank() ->"Ingresa tu nombre."
            usuario.nombre.trim().length < 3 -> "El nombre debe de tener al menos 3 letras"
            else -> null
        },
        correo = if (!ValidacionFormulario.validarCorreo(usuario.correo)) {
            ValidacionFormulario.MENSAJE_CORREO_INVALIDO
        } else {
            null
        },
        clave = when {
            usuario.clave.length < LONGITUD_MINIMA_CLAVE ->
                "La contraseña debe tener al menos $LONGITUD_MINIMA_CLAVE caracteres."
            usuario.clave.none{it.isDigit() } ->
                "La contraseña debe incluir al menos un numero"
            else -> null
        },
        direccion = if (usuario.direccion.isBlank()) "Ingresa tu dirección." else null,
        granjas = if (usuario.granjasIds.isEmpty()) "Selecciona al menos una granja." else null,
        aceptaTerminos = if (!usuario.aceptaTerminos) {
            "Confirma que aceptas los términos."
        } else {
            null
        }
    )
}
