package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.medicindecloroenlnea.BuildConfig
import com.example.medicindecloroenlnea.data.remote.*
import com.example.medicindecloroenlnea.data.remote.OperacionCuenta.*
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

@Composable
fun CuentaServidor(correo: String, generarCodigo: Boolean = false) {
    if (BuildConfig.API_BASE_URL.isBlank()) return
    var modo by remember(correo) { mutableStateOf<OperacionCuenta?>(null) }
    if (!generarCodigo) {
        TextButton(onClick = { modo = RECUPERAR }) { Text("Recuperar contraseña del servidor") }
    } else {
        TextButton(onClick = { modo = GENERAR }) { Text("Generar código de recuperación") }
    }
    val accion = modo ?: return
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf(correo) }
    var clave by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var resultado by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!ocupado) modo = null },
        title = { Text(if (generarCodigo) "Código de un solo uso" else "Restablecer contraseña") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (resultado != null) {
                    SelectionContainer { Text(resultado.orEmpty()) }
                } else {
                    if (accion == RECUPERAR) {
                        OutlinedTextField(email, { email = it }, label = { Text("Correo") }, singleLine = true)
                        OutlinedTextField(codigo, { codigo = it }, label = { Text("Código generado en Perfil") }, singleLine = true)
                    } else Text(correo)
                    if (accion == GENERAR) Text("El código nuevo reemplazará al anterior. Guárdalo en privado.")
                    OutlinedTextField(clave, { clave = it }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text(if (accion == RECUPERAR) "Nueva contraseña" else "Contraseña actual") })
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (ocupado) LinearProgressIndicator()
                }
            }
        },
        dismissButton = { TextButton(enabled = !ocupado, onClick = { modo = null }) { Text("Cerrar") } },
        confirmButton = {
            if (resultado == null) Button(enabled = !ocupado, onClick = {
                error = validarCuenta(accion, email, clave, codigo, "", "")
                if (error == null) {
                    ocupado = true
                    scope.launch {
                        try {
                            val cuenta = CuentaRemota.instancia
                            resultado = if (generarCodigo) cuenta.generar(email, clave) else {
                                    cuenta.recuperar(Recuperacion(email.trim(), codigo.trim(), clave))
                                    "Contraseña actualizada. Inicia sesión con la nueva contraseña."
                            }
                        } catch (e: HttpException) {
                            error = when (e.code()) {
                                400, 401, 403, 404 -> "Revisa tus datos, la contraseña o el código de recuperación."
                                else -> "El servidor respondió con HTTP ${e.code()}."
                            }
                        } catch (e: IOException) {
                            error = "Sin conexión con el servidor. Vuelve a intentarlo."
                        } finally {
                            clave = ""
                            ocupado = false
                        }
                    }
                }
            }) { Text("Confirmar") }
        }
    )
}
