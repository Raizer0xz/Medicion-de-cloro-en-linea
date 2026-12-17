package com.example.medicindecloroenlnea.domain.model

object ValidacionUsuario {
    private const val LONGITUD_MINIMA_CLAVE = 8
    // Límites del DTO RegistroRequest. El repositorio recorta los datos salvo la clave.
    private const val MAX_NOMBRE = 120
    private const val MAX_CORREO = 180
    private const val MAX_DIRECCION = 180
    private const val MAX_BYTES_CLAVE = 72

    fun validar(usuario: UsuarioUiState): UsuarioErrores = UsuarioErrores(
        nombre = when {
            usuario.nombre.isBlank() -> "Ingresa tu nombre."
            usuario.nombre.trim().length < 3 -> "El nombre debe tener al menos 3 caracteres."
            usuario.nombre.trim().length > MAX_NOMBRE -> "Usa hasta $MAX_NOMBRE caracteres en el nombre."
            else -> null
        },
        correo = when {
            usuario.correo.trim().length > MAX_CORREO -> "Usa hasta $MAX_CORREO caracteres en el correo."
            !ValidacionFormulario.validarCorreo(usuario.correo) -> ValidacionFormulario.MENSAJE_CORREO_INVALIDO
            else -> null
        },
        clave = when {
            usuario.clave.length < LONGITUD_MINIMA_CLAVE ->
                "La contraseña debe tener al menos $LONGITUD_MINIMA_CLAVE caracteres."
            usuario.clave.toByteArray(Charsets.UTF_8).size > MAX_BYTES_CLAVE ->
                "La contraseña supera los $MAX_BYTES_CLAVE bytes. Prueba una más corta."
            usuario.clave.none { it.isDigit() } -> "La contraseña debe incluir al menos un número."
            else -> null
        },
        direccion = when {
            usuario.direccion.isBlank() -> "Ingresa tu dirección."
            usuario.direccion.trim().length > MAX_DIRECCION -> "Usa hasta $MAX_DIRECCION caracteres en la dirección."
            else -> null
        },
        granjas = if (usuario.granjasIds.isEmpty()) "Selecciona al menos una granja." else null,
        aceptaTerminos = if (!usuario.aceptaTerminos) {
            "Confirma que aceptas los términos."
        } else {
            null
        }
    )
}
