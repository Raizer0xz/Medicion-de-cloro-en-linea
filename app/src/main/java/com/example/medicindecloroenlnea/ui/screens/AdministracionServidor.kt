package com.example.medicindecloroenlnea.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.medicindecloroenlnea.BuildConfig
import com.example.medicindecloroenlnea.data.remote.*
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

@Composable
fun AdministracionServidor(correo: String) {
    if (BuildConfig.API_BASE_URL.isBlank()) return
    var abierto by remember(correo) { mutableStateOf(false) }
    TextButton(onClick = { abierto = true }) { Text("Administrar puntos y cuentas del servidor") }
    if (abierto) PanelServidor(correo) { abierto = false }
}

@Composable
private fun PanelServidor(correo: String, cerrar: () -> Unit) {
    val scope = rememberCoroutineScope()
    val api = CuentaRemota.administracion
    var token by remember { mutableStateOf("") }
    var clave by remember { mutableStateOf("") }
    var granjas by remember { mutableStateOf(listOf<ApiGranja>()) }
    var granja by remember { mutableStateOf<ApiGranja?>(null) }
    var puntos by remember { mutableStateOf(listOf<PuntoServidor>()) }
    var edicion by remember { mutableStateOf<PuntoServidor?>(null) }
    var borrar by remember { mutableStateOf<PuntoServidor?>(null) }
    var alta by remember { mutableStateOf(false) }
    var ocupado by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf("") }
    fun ejecutar(tarea: suspend () -> Unit) {
        if (ocupado) return
        ocupado = true
        mensaje = ""
        scope.launch {
            try {
                tarea()
            } catch (e: IOException) {
                mensaje = "Sin conexión. Actualiza la lista antes de volver a guardar."
            } catch (e: HttpException) {
                mensaje = when (e.code()) {
                    401, 403 -> "Credenciales o permisos insuficientes. Revisa tu cuenta."
                    409 -> "Conflicto con registros existentes. Revisa el correo o las mediciones asociadas."
                    else -> "Revisa los datos. Respuesta HTTP ${e.code()}."
                }
            } finally {
                clave = ""
                ocupado = false
            }
        }
    }
    AlertDialog(onDismissRequest = { if (!ocupado) cerrar() },
        title = { Text("Administración remota") },
        confirmButton = { TextButton(enabled = !ocupado, onClick = cerrar) { Text("Cerrar") } },
        text = {
            Column {
                if (ocupado) LinearProgressIndicator()
                if (mensaje.isNotBlank()) Text(mensaje)
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val actual = granja
                    val p = edicion
                    val quitar = borrar
                    when {
                        token.isEmpty() -> {
                            Text(correo)
                            OutlinedTextField(clave, { clave = it }, label = { Text("Confirma tu contraseña") },
                                visualTransformation = PasswordVisualTransformation(), singleLine = true)
                            Button(enabled = !ocupado && clave.isNotBlank(), onClick = { ejecutar {
                                val credencial = CuentaRemota.instancia.autorizar(correo, clave)
                                granjas = api.granjas(credencial)
                                puntos = api.puntos(credencial)
                                token = credencial
                            } }) { Text("Consultar servidor") }
                        }
                        actual == null -> {
                            Text("Selecciona una granja (${granjas.size})")
                            granjas.forEach { g -> TextButton(onClick = { granja = g }) { Text(g.nombre) } }
                        }
                        quitar != null -> {
                            Text("¿Eliminar definitivamente ${quitar.nombre} de ${actual.nombre}?")
                            Button(enabled = !ocupado, onClick = { ejecutar {
                                api.eliminar(token, requireNotNull(quitar.id))
                                puntos = puntos.filterNot { it.id == quitar.id }
                                borrar = null
                                mensaje = "Punto eliminado."
                            } }) { Text("Confirmar eliminación") }
                            TextButton(enabled = !ocupado, onClick = { borrar = null }) { Text("Cancelar") }
                        }
                        alta -> {
                            var nombre by remember { mutableStateOf("") }
                            var email by remember { mutableStateOf("") }
                            var direccion by remember { mutableStateOf("") }
                            var nueva by remember { mutableStateOf("") }
                            var auditor by remember { mutableStateOf(false) }
                            Text("Nueva cuenta en ${actual.nombre}")
                            OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre") })
                            OutlinedTextField(email, { email = it }, label = { Text("Correo") }, singleLine = true)
                            OutlinedTextField(direccion, { direccion = it }, label = { Text("Dirección") })
                            OutlinedTextField(nueva, { nueva = it }, label = { Text("Contraseña (mínimo 8)") },
                                visualTransformation = PasswordVisualTransformation(), singleLine = true)
                            TextButton(onClick = { auditor = !auditor }) { Text(if (auditor) "Rol actual · Auditor" else "Rol actual · Operario") }
                            Button(enabled = !ocupado, onClick = {
                                val error = validarCuenta(OperacionCuenta.REGISTRAR, email, nueva, "", nombre, direccion)
                                if (error != null || nueva.length < 8) mensaje = error ?: "Usa al menos 8 caracteres."
                                else ejecutar {
                                    api.registrar(token, ApiRegistroRequest(nombre.trim(), email.trim(), direccion.trim(), nueva,
                                        if (auditor) "AUDITOR" else "OPERARIO", listOf(actual.id)))
                                    alta = false
                                    mensaje = "Cuenta creada."
                                }
                            }) { Text("Crear cuenta") }
                            TextButton(enabled = !ocupado, onClick = { alta = false }) { Text("Cancelar") }
                        }
                        p != null -> {
                            Text(actual.nombre)
                            OutlinedTextField(p.nombre, { edicion = p.copy(nombre = it) }, label = { Text("Nombre") })
                            OutlinedTextField(p.codigo, { edicion = p.copy(codigo = it) }, label = { Text("Código") })
                            OutlinedTextField(p.galpon, { edicion = p.copy(galpon = it) }, label = { Text("Galpón") })
                            OutlinedTextField(p.tipo, { edicion = p.copy(tipo = it) }, label = { Text("Tipo") })
                            OutlinedTextField(p.densidad, { edicion = p.copy(densidad = it) }, label = { Text("Densidad") })
                            Button(enabled = !ocupado, onClick = {
                                if (!p.valido()) mensaje = "Completa todos los campos. Código hasta 30, tipo y densidad hasta 50, resto hasta 100."
                                else ejecutar {
                                    val guardado = if (p.id == null) api.crear(token, p) else api.editar(token, p.id, p)
                                    puntos = puntos.filterNot { it.id == guardado.id } + guardado
                                    edicion = null
                                    mensaje = "Punto guardado."
                                }
                            }) { Text("Guardar") }
                            TextButton(enabled = !ocupado, onClick = { edicion = null }) { Text("Cancelar") }
                        }
                        else -> {
                            TextButton(onClick = { granja = null }) { Text("Cambiar granja · ${actual.nombre}") }
                            Button(onClick = { edicion = PuntoServidor(null, actual.id, "", "", "", "Bebedero", "Media") }) { Text("Nuevo punto") }
                            TextButton(onClick = { alta = true }) { Text("Registrar usuario") }
                            TextButton(enabled = !ocupado, onClick = { ejecutar { puntos = api.puntos(token) } }) { Text("Actualizar lista") }
                            puntos.filter { it.granjaId == actual.id }.forEach { item ->
                                Text("${item.codigo} · ${item.nombre}")
                                Row {
                                    TextButton(onClick = { edicion = item }) { Text("Editar") }
                                    TextButton(onClick = { borrar = item }) { Text("Eliminar") }
                                }
                            }
                        }
                    }
                }
            }
        })
}
