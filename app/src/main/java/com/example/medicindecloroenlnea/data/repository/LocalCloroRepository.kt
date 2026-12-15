package com.example.medicindecloroenlnea.data.repository

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.util.Log
import com.example.medicindecloroenlnea.data.local.AccionLocal
import com.example.medicindecloroenlnea.data.local.AlertaLocal
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.data.local.LecturaRemota
import com.example.medicindecloroenlnea.data.local.MedicionLocal
import com.example.medicindecloroenlnea.data.local.UsuarioAutenticado
import com.example.medicindecloroenlnea.data.remote.ApiAccionRequest
import com.example.medicindecloroenlnea.data.remote.ApiAuthResponse
import com.example.medicindecloroenlnea.data.remote.ApiLoginRequest
import com.example.medicindecloroenlnea.data.remote.ApiMedicionRequest
import com.example.medicindecloroenlnea.data.remote.ApiRegistroRequest
import com.example.medicindecloroenlnea.data.remote.ApiPerfilRequest
import com.example.medicindecloroenlnea.data.remote.ApiCredencialesRequest
import com.example.medicindecloroenlnea.data.remote.ApiSyncStore
import com.example.medicindecloroenlnea.data.remote.CloroApiClient
import com.example.medicindecloroenlnea.data.remote.CloroSyncWorker
import com.example.medicindecloroenlnea.domain.model.Accion
import com.example.medicindecloroenlnea.domain.model.Alerta
import com.example.medicindecloroenlnea.domain.model.Granja
import com.example.medicindecloroenlnea.domain.model.Medicion
import com.example.medicindecloroenlnea.domain.model.PuntoMedicion
import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.EstadoCloro
import com.example.medicindecloroenlnea.domain.model.calcularEstado
import com.example.medicindecloroenlnea.domain.model.normalizarNivelCloro
import com.example.medicindecloroenlnea.domain.model.puedeRegistrarMediciones
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.io.IOException
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import retrofit2.Response
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers

class LocalCloroRepository internal constructor(
    context: Context,
    private val database: CloroLocalDatabase = CloroLocalDatabase.getInstance(context.applicationContext),
    private val apiClient: CloroApiClient = CloroApiClient(context.applicationContext),
    private val syncStore: ApiSyncStore = ApiSyncStore(context.applicationContext)
) : CloroRepository {
    private val appContext = context.applicationContext

    override fun obtenerGranjas(): Flow<List<Granja>> = observar {
        database.obtenerGranjas(null).map { Granja(it.first, it.second) }
    }

    fun obtenerGranjas(granjasPermitidas: List<Int>): Flow<List<Granja>> = observar {
        database.obtenerGranjas(granjasPermitidas).map { Granja(it.first, it.second) }
    }

    override fun obtenerPuntos(granjaId: Int): Flow<List<PuntoMedicion>> = observar {
        database.obtenerPuntos(granjaId, null).map { point ->
            PuntoMedicion(
                id = point.id,
                granjaId = point.granjaId,
                nombre = point.nombre,
                nivelActual = point.nivel,
                estado = calcularEstado(point.nivel, point.rango),
                ultimaActualizacion = point.actualizado,
                codigo = point.codigo,
                galpon = point.galpon,
                tipo = point.tipo,
                rango = point.rango
            )
        }
    }

    fun obtenerPuntos(granjaId: Int, granjasPermitidas: List<Int>): Flow<List<PuntoMedicion>> = observar {
        database.obtenerPuntos(granjaId, granjasPermitidas).map { point ->
            PuntoMedicion(
                id = point.id,
                granjaId = point.granjaId,
                nombre = point.nombre,
                nivelActual = point.nivel,
                estado = calcularEstado(point.nivel, point.rango),
                ultimaActualizacion = point.actualizado,
                codigo = point.codigo,
                galpon = point.galpon,
                tipo = point.tipo,
                rango = point.rango
            )
        }
    }

    override fun obtenerMediciones(puntoId: Int): Flow<List<Medicion>> = observar {
        database.obtenerMediciones(puntoId).map { it.toDomain() }
    }

    fun obtenerMediciones(puntoId: Int, granjasPermitidas: List<Int>): Flow<List<Medicion>> = observar {
        database.obtenerMediciones(puntoId, granjasPermitidas).map { it.toDomain() }
    }

    fun refrescarHistorialRemoto(puntoId: Int, usuarioId: Long) {
        if (!apiClient.configurado) return
        synchronized(operacionesRemotas) {
            val sesion = apiClient.tokenStore.sesion?.takeIf { it.usuarioId == usuarioId } ?: return
            val punto = database.obtenerPuntoPorId(puntoId) ?: return
            if (punto.granjaId !in database.obtenerGranjasUsuario(usuarioId)) return
            val granjaLocal = database.obtenerGranjas(listOf(punto.granjaId)).singleOrNull()?.second ?: return
            val api = apiClient.paraSesion(sesion)
            try {
                val granjas = api.misGranjas("Bearer ${sesion.token}").execute()
                if (!granjas.isSuccessful) return
                val granjaRemota = granjas.body().orEmpty().singleOrNull {
                    normalizar(it.nombre) == normalizar(granjaLocal)
                } ?: return
                val puntos = api.puntos().execute()
                if (!puntos.isSuccessful) return
                val puntoRemoto = puntos.body().orEmpty().singleOrNull {
                    it.granjaId == granjaRemota.id && normalizar(it.codigo) == normalizar(punto.codigo)
                } ?: return
                val respuesta = api.historial(puntoRemoto.id).execute()
                if (!respuesta.isSuccessful) {
                    Log.w(TAG, "No se pudo consultar el historial remoto (HTTP ${respuesta.code()}).")
                    return
                }
                val lecturas = respuesta.body().orEmpty().mapNotNull {
                    val nivel = it.nivelCloroMgL ?: return@mapNotNull null
                    val fecha = it.fechaHora?.let(::fechaRemotaLocal) ?: return@mapNotNull null
                    if (it.id <= 0 || it.puntoId != puntoRemoto.id || !nivel.isFinite() ||
                        nivel !in 0.0..CloroLocalDatabase.MAX_NIVEL
                    ) return@mapNotNull null
                    LecturaRemota(it.id, nivel, fecha)
                }
                if (apiClient.tokenStore.sesion == sesion) {
                    database.incorporarHistorial(punto, lecturas, syncStore.localIdsMedicionesRemotas())
                }
            } catch (error: IOException) {
                Log.i(TAG, "El historial sigue disponible en el dispositivo.")
            } catch (error: com.google.gson.JsonParseException) {
                Log.w(TAG, "El servidor devolvió un historial inválido.", error)
            }
        }
    }

    private fun fechaRemotaLocal(fecha: String): String? {
        val local = try {
            LocalDateTime.parse(fecha)
        } catch (_: DateTimeParseException) {
            try {
                OffsetDateTime.parse(fecha).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
            } catch (_: DateTimeParseException) {
                return null
            }
        }
        return local.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
    }

    override fun obtenerAlertas(): Flow<List<Alerta>> = observar {
        database.obtenerAlertas().map { it.toDomain() }
    }

    fun obtenerAlertasLocales(): Flow<List<AlertaLocal>> = observar(database::obtenerAlertas)

    fun obtenerPendientesSincronizacion(granjasPermitidas: List<Int>): Flow<Int> =
        observar {
            val pendientesMedicion = database.contarPendientesSincronizacion(granjasPermitidas)
            val sesion = apiClient.tokenStore.sesion
            if (sesion == null) {
                pendientesMedicion
            } else {
                val pendientesAccion = database.obtenerAccionesParaSincronizar(granjasPermitidas, sesion.usuarioId)
                    .count { !syncStore.isActionSynced(it.id) }
                val pendientesCierre = database.obtenerAlertasParaSincronizar(granjasPermitidas, sesion.usuarioId)
                    .count { !syncStore.isAlertClosedRemotely(it.id) }
                pendientesMedicion + pendientesAccion + pendientesCierre
            }
        }

    fun obtenerAcciones(alertaId: Long): Flow<List<Accion>> = observar {
        database.obtenerAcciones(alertaId).map { it.toDomain() }
    }

    fun registrarUsuario(
        nombre: String,
        correo: String,
        direccion: String,
        clave: String,
        rol: RolUsuario,
        granjasIds: List<Int>,
        modoDemostracion: Boolean = false
    ): UsuarioAutenticado? {
        if (rol != RolUsuario.OPERARIO && rol != RolUsuario.AUDITOR) return null
        if (modoDemostracion) return database.registrarUsuario(nombre, correo, direccion, clave, rol, granjasIds)
        check(apiClient.configurado) {
            "El servidor de autenticaci\u00f3n no est\u00e1 configurado. Elige el modo de demostraci\u00f3n local solo para pruebas sin conexi\u00f3n."
        }
        val response = try {
            registrarEnBackend(nombre, correo, direccion, clave, rol, granjasIds)
        } catch (error: IOException) {
            throw IOException("No se pudo conectar con el servidor de registro. Comprueba la red e int\u00e9ntalo nuevamente.", error)
        }
        if (response.code() == 409) return null
        if (response.code() == 401 || response.code() == 403) {
            throw IllegalStateException("Las cuentas conectadas deben ser creadas o invitadas por un administrador autorizado.")
        }
        check(response.isSuccessful) { "El servidor rechaz\u00f3 el registro (HTTP " + response.code() + ")." }
        return guardarSesionRemota(response.body(), correo, clave)
    }
    fun autenticar(correo: String, clave: String, modoDemostracion: Boolean = false): UsuarioAutenticado? {
        cerrarSesion()
        if (modoDemostracion) return database.autenticar(correo, clave)
        check(apiClient.configurado) {
            "El servidor de autenticaci\u00f3n no est\u00e1 configurado. Selecciona el modo de demostraci\u00f3n local si corresponde."
        }
        val response = try {
            apiClient.service.iniciarSesion(ApiLoginRequest(correo.trim(), clave)).execute()
        } catch (error: IOException) {
            throw IOException("No se pudo conectar con el servidor de autenticaci\u00f3n. Comprueba la red e int\u00e9ntalo nuevamente.", error)
        }
        if (response.isSuccessful) return guardarSesionRemota(response.body(), correo, clave)
        if (response.code() == 401) return null
        val detalle = when (response.code()) {
            403 -> "El servidor rechaz\u00f3 la operaci\u00f3n por permisos."
            404 -> "El servidor no encontr\u00f3 la ruta de autenticaci\u00f3n configurada."
            else -> "El servidor de autenticaci\u00f3n respondi\u00f3 HTTP " + response.code() + "."
        }
        throw IllegalStateException(detalle)
    }

    fun actualizarPerfilRemoto(nombre: String, direccion: String, telefono: String?): UsuarioAutenticado {
        val sesion = apiClient.tokenStore.sesion ?: throw IOException("Inicia sesión para editar tu perfil.")
        val response = apiClient.paraSesion(sesion).actualizarPerfil(ApiPerfilRequest(nombre.trim(), direccion.trim(), telefono?.trim()?.ifBlank { null })).execute()
        if (!response.isSuccessful) throw IOException("El servidor rechazó el perfil (HTTP ${response.code()}).")
        val remote = response.body() ?: throw IOException("El servidor no devolvió el perfil actualizado.")
        return database.actualizarPerfilRemoto(sesion.usuarioId, remote)
    }

    fun actualizarCredencialesRemoto(claveActual: String, correoNuevo: String?, claveNueva: String?): UsuarioAutenticado {
        val sesion = apiClient.tokenStore.sesion ?: throw IOException("Inicia sesión para cambiar tus credenciales.")
        val response = apiClient.paraSesion(sesion).actualizarCredenciales(
            ApiCredencialesRequest(claveActual, correoNuevo?.trim()?.ifBlank { null }, claveNueva?.ifBlank { null })
        ).execute()
        if (!response.isSuccessful) throw IOException("No se actualizaron las credenciales. Verifica tu contraseña actual y que el correo esté disponible.")
        val renewed = response.body() ?: throw IOException("El servidor no devolvió la sesión renovada.")
        apiClient.tokenStore.guardar(renewed.token, sesion.usuarioId)
        return database.actualizarPerfilRemoto(sesion.usuarioId, renewed.usuario, claveNueva)
    }
    fun registrarMedicion(
        puntoId: Int,
        nivel: Double,
        usuarioId: Long?,
        granjasPermitidas: List<Int>
    ): Boolean {
        if (usuarioId == null) return false
        val punto = database.obtenerPuntoPorId(puntoId) ?: return false
        if (punto.granjaId !in granjasPermitidas) return false
        val saved = database.registrarMedicion(puntoId, nivel, usuarioId)
        if (saved) programarSincronizacion(granjasPermitidas, usuarioId)
        return saved
    }

    fun actualizarMedicion(
        medicionId: Int,
        nivel: Double,
        usuarioId: Long?,
        granjasPermitidas: List<Int>
    ): Boolean {
        if (usuarioId == null) return false
        val saved = database.actualizarMedicion(
            medicionId.toLong(),
            nivel,
            usuarioId,
            granjasPermitidas
        )
        if (saved) programarSincronizacion(granjasPermitidas, usuarioId)
        return saved
    }

    fun registrarAccion(
        alertaId: Long,
        descripcion: String,
        fotoUri: String?,
        responsable: String,
        usuarioId: Long,
        granjasPermitidas: List<Int>
    ): Boolean {
        val saved = database.registrarAccion(
            alertaId,
            descripcion,
            fotoUri,
            responsable,
            usuarioId,
            granjasPermitidas
        )
        if (saved) programarSincronizacion(granjasPermitidas, usuarioId)
        return saved
    }

    fun cerrarAlerta(alertaId: Long, usuarioId: Long): Boolean {
        val closed = database.cerrarAlerta(alertaId, usuarioId)
        if (closed) {
            programarSincronizacion(database.obtenerGranjasUsuario(usuarioId), usuarioId)
        }
        return closed
    }

    fun estadoMedicion(
        puntoId: Int,
        nivel: Double,
        granjasPermitidas: List<Int>
    ): EstadoCloro? = database.estadoMedicion(puntoId, nivel, granjasPermitidas)

    fun cerrarSesion() {
        apiClient.tokenStore.cerrar()
        WorkManager.getInstance(appContext).cancelUniqueWork(CloroSyncWorker.WORK_NAME)
    }

    fun sincronizarPendientesRemotos(granjasPermitidas: List<Int>, usuarioId: Long): Boolean {
        return synchronized(operacionesRemotas) {
            enviarPendientesRemotos(granjasPermitidas, usuarioId)
        }
    }

    private fun enviarPendientesRemotos(granjasPermitidas: List<Int>, usuarioId: Long): Boolean {
        if (!apiClient.configurado) return true
        val sesion = apiClient.tokenStore.sesion?.takeIf { it.usuarioId == usuarioId } ?: return true
        val granjas = granjasPermitidas.intersect(database.obtenerGranjasUsuario(usuarioId).toSet()).toList()
        if (granjas.isEmpty()) return true
        val api = apiClient.paraSesion(sesion)
        val pendingMeasurementCount = database.contarPendientesSincronizacion(granjas, usuarioId)
        val pendingActions = database.obtenerAccionesParaSincronizar(granjas, usuarioId)
            .filterNot { syncStore.isActionSynced(it.id) }
        val localAlerts = database.obtenerAlertasParaSincronizar(granjas)
        val pendingClosures = database.obtenerAlertasParaSincronizar(granjas, usuarioId)
            .filterNot { syncStore.isAlertClosedRemotely(it.id) }
        if (pendingMeasurementCount == 0 && pendingActions.isEmpty() && pendingClosures.isEmpty()) {
            return true
        }
        return try {
            val remoteFarmsResponse = api.misGranjas("Bearer ${sesion.token}").execute()
            if (!remoteFarmsResponse.isSuccessful) {
                Log.w(TAG, "No se pudieron consultar las granjas remotas (HTTP ${remoteFarmsResponse.code()}).")
                return !esReintentable(remoteFarmsResponse.code())
            }
            val remoteFarmIdsByName = remoteFarmsResponse.body().orEmpty()
                .associate { normalizar(it.nombre) to it.id }
            val farmIdMapping = database.obtenerGranjas(granjas)
                .mapNotNull { (localId, name) ->
                    remoteFarmIdsByName[normalizar(name)]?.let { localId to it }
                }
                .toMap()

            var allSynced = true
            if (pendingMeasurementCount > 0) {
                val remotePointsResponse = api.puntos().execute()
                if (!remotePointsResponse.isSuccessful) {
                    Log.w(TAG, "No se pudieron consultar los puntos remotos (HTTP ${remotePointsResponse.code()}).")
                    return !esReintentable(remotePointsResponse.code())
                }
                val remotePointsByFarmAndCode = remotePointsResponse.body().orEmpty()
                    .associateBy { "${it.granjaId}:${normalizar(it.codigo)}" }

                for ((localFarmId, remoteFarmId) in farmIdMapping) {
                    for (localPoint in database.obtenerPuntos(localFarmId, granjas, incluirArchivados = true)) {
                        val pending = database.obtenerMediciones(
                            localPoint.id,
                            granjas,
                            soloPendientes = true,
                            usuarioSyncId = usuarioId
                        )
                        if (pending.isEmpty()) continue
                        val remotePoint = remotePointsByFarmAndCode[
                            "$remoteFarmId:${normalizar(localPoint.codigo)}"
                        ]
                        if (remotePoint == null) {
                            Log.w(TAG, "El punto ${localPoint.codigo} no existe en el backend.")
                            continue
                        }
                        for (measurement in pending) {
                            if (apiClient.tokenStore.sesion != sesion) return true
                            val remoteMeasurementId = idMedicionRemota(measurement.id)
                            val request = ApiMedicionRequest(
                                remotePoint.id,
                                normalizarNivelCloro(measurement.valor),
                                measurement.fechaHora
                            )
                            val response = if (remoteMeasurementId == null) {
                                val requestId = syncStore.measurementRequestId(measurement.id)
                                if (requestId == null) {
                                    allSynced = false
                                    continue
                                }
                                api.registrarMedicion(requestId, request).execute()
                            } else {
                                api.actualizarMedicion(remoteMeasurementId, request).execute()
                            }
                            if (!response.isSuccessful) {
                                Log.w(
                                    TAG,
                                    "La medición ${measurement.id} sigue pendiente " +
                                        "(HTTP ${response.code()})."
                                )
                                if (esReintentable(response.code())) allSynced = false
                                if (response.code() == 401) return true
                                continue
                            }
                            if (remoteMeasurementId == null) {
                                val createdMeasurementId = response.body()?.id
                                if (
                                    createdMeasurementId == null ||
                                    !database.vincularMedicionRemota(measurement.id, createdMeasurementId)
                                ) {
                                    Log.w(TAG, "No se pudo guardar la relación de la medición ${measurement.id}.")
                                    allSynced = false
                                    continue
                                }
                            }
                            database.marcarMedicionSincronizada(measurement.id, measurement.revision)
                        }
                    }
                }
            }

            if (pendingActions.isNotEmpty() || pendingClosures.isNotEmpty()) {
                val remoteAlertsResponse = api.alertas().execute()
                if (!remoteAlertsResponse.isSuccessful) {
                    Log.w(TAG, "No se pudieron consultar las alertas remotas (HTTP ${remoteAlertsResponse.code()}).")
                    return allSynced && !esReintentable(remoteAlertsResponse.code())
                }
                val remoteAlertsByMeasurement = remoteAlertsResponse.body().orEmpty()
                    .associateBy { it.medicionId }
                val localAlertsById = localAlerts.associateBy { it.id }

                for (action in pendingActions) {
                    if (apiClient.tokenStore.sesion != sesion) return true
                    val localAlert = localAlertsById[action.alertaId]
                    val remoteMeasurementId = localAlert?.let {
                        idMedicionRemota(it.medicionId)
                    }
                    val remoteAlert = remoteMeasurementId?.let(remoteAlertsByMeasurement::get)
                    if (remoteAlert == null) {
                        Log.w(TAG, "No se pudo relacionar la acción ${action.id} con una alerta remota.")
                        continue
                    }
                    val requestId = syncStore.actionRequestId(action.id) ?: return false
                    val response = api.registrarAccion(
                        remoteAlert.id,
                        ApiAccionRequest(action.descripcion, requestId)
                    ).execute()
                    val remoteActionId = response.body()?.id
                    if (response.isSuccessful && remoteActionId != null) {
                        if (syncStore.markActionSynced(action.id, remoteActionId)) {
                            database.notificarCambios()
                        } else {
                            Log.w(TAG, "No se pudo guardar el estado remoto de la acción ${action.id}.")
                            allSynced = false
                        }
                    } else {
                        Log.w(TAG, "La acción ${action.id} sigue pendiente (HTTP ${response.code()}).")
                        if (esReintentable(response.code())) allSynced = false
                        if (response.code() == 401) return true
                    }
                }

                for (alert in pendingClosures) {
                    if (apiClient.tokenStore.sesion != sesion) return true
                    val remoteMeasurementId = idMedicionRemota(alert.medicionId)
                    val remoteAlert = remoteMeasurementId?.let(remoteAlertsByMeasurement::get)
                    if (remoteAlert == null) {
                        Log.w(TAG, "No se pudo relacionar el cierre local ${alert.id} con una alerta remota.")
                        continue
                    }
                    if (remoteAlert.atendida) {
                        if (syncStore.markAlertClosedRemotely(alert.id, remoteAlert.id)) {
                            database.notificarCambios()
                        } else {
                            allSynced = false
                        }
                        continue
                    }
                    val response = api.cerrarAlerta(remoteAlert.id).execute()
                    if (response.isSuccessful && response.body()?.atendida == true) {
                        if (syncStore.markAlertClosedRemotely(alert.id, remoteAlert.id)) {
                            database.notificarCambios()
                        } else {
                            allSynced = false
                        }
                    } else if (response.code() == 409) {
                        val currentAlert = api.alerta(remoteAlert.id).execute()
                        if (currentAlert.isSuccessful && currentAlert.body()?.atendida == true &&
                            syncStore.markAlertClosedRemotely(alert.id, remoteAlert.id)
                        ) {
                            database.notificarCambios()
                        } else {
                            Log.w(TAG, "El cierre remoto de la alerta ${alert.id} sigue pendiente.")
                            if (esReintentable(currentAlert.code())) allSynced = false
                        }
                    } else {
                        Log.w(TAG, "No se pudo cerrar la alerta ${alert.id} (HTTP ${response.code()}).")
                        if (esReintentable(response.code())) allSynced = false
                        if (response.code() == 401) return true
                    }
                }
            }
            allSynced
        } catch (error: IOException) {
            Log.w(TAG, "La sincronización quedó pendiente: no se pudo conectar con el backend.", error)
            false
        } catch (error: com.google.gson.JsonParseException) {
            Log.w(TAG, "El servidor devolvió datos de sincronización inválidos.", error)
            true
        } catch (error: SQLiteConstraintException) {
            Log.w(TAG, "El servidor devolvió un identificador de medición incompatible.", error)
            true
        }
    }

    private fun idMedicionRemota(medicionId: Long): Long? =
        database.idMedicionRemota(medicionId) ?: syncStore.remoteMeasurementId(medicionId)

    fun simularMediciones() = database.simularMediciones()

    private fun <T> observar(query: () -> T): Flow<T> =
        database.cambios.map { query() }.flowOn(Dispatchers.IO)

    private fun MedicionLocal.toDomain() = Medicion(
        id = id.toInt(),
        puntoId = puntoId,
        nivelCloro = valor,
        fechaHora = fechaHora,
        estado = estado,
        direccion = direccion,
        sincronizada = sincronizada
    )

    private fun AlertaLocal.toDomain() = Alerta(
        id = id.toInt(),
        puntoId = puntoId,
        nivelCloro = valor,
        estado = estado,
        fechaHora = fechaHora,
        atendida = atendida,
        direccion = direccion
    )

    private fun AccionLocal.toDomain() = Accion(
        id = id.toInt(),
        puntoId = puntoId,
        descripcion = descripcion,
        responsable = responsable,
        fechaHora = fechaHora,
        alertaId = alertaId.toInt(),
        estado = estado,
        medicionId = medicionId.toInt(),
        fotoUri = fotoUri
    )

    private fun registrarEnBackend(
        nombre: String,
        correo: String,
        direccion: String,
        clave: String,
        rol: RolUsuario,
        granjasIds: List<Int>
    ): Response<ApiAuthResponse> {
        val remotas = checkNotNull(granjasRemotas(granjasIds)) {
            "El servidor no ofrece las granjas seleccionadas."
        }
        return apiClient.service.registrar(
            ApiRegistroRequest(nombre.trim(), correo.trim(), direccion.trim(), clave, rol.name, remotas)
        ).execute()
    }

    private fun guardarSesionRemota(
        respuesta: ApiAuthResponse?,
        correo: String,
        clave: String
    ): UsuarioAutenticado {
        val usuario = respuesta?.usuario
        val token = respuesta?.token
        check(usuario != null && !token.isNullOrBlank() && usuario.id > 0 &&
            usuario.correo.equals(correo.trim(), ignoreCase = true)) {
            "La sesión devuelta por el servidor es inválida."
        }
        val rol = RolUsuario.entries.firstOrNull { it.name == usuario.rol }
            ?: error("El servidor devolvió un rol desconocido.")
        val respuestaGranjas = apiClient.service.misGranjas("Bearer $token").execute()
        if (servidorNoDisponible(respuestaGranjas.code())) {
            throw IOException("El servidor no puede consultar las granjas.")
        }
        check(respuestaGranjas.isSuccessful) { "No se pudieron validar las granjas de la cuenta." }
        val ids = usuario.granjasIds.toSet()
        val granjas = respuestaGranjas.body().orEmpty().filter { it.id in ids }
        check(granjas.map { it.id }.toSet() == ids) { "El servidor devolvió granjas incompletas." }
        val perfil = database.guardarUsuarioRemoto(usuario, clave, rol, granjas.map { it.id to it.nombre })
        apiClient.tokenStore.guardar(token, perfil.id)
        programarSincronizacion(perfil.granjasIds, perfil.id)
        return perfil
    }

    private inline fun <T> intentarConexion(operacion: () -> T): T? = try {
        operacion()
    } catch (error: IOException) {
        Log.i(TAG, "No se pudo conectar con el servidor. Se mantiene el acceso local.")
        null
    } catch (error: com.google.gson.JsonParseException) {
        throw IllegalStateException("El servidor devolvió una respuesta inválida.", error)
    }

    private fun granjasRemotas(localFarmIds: List<Int>): List<Long>? {
        val localFarms = database.obtenerGranjas(localFarmIds)
        if (localFarms.size != localFarmIds.distinct().size) {
            Log.w(TAG, "Una o más granjas seleccionadas no están disponibles localmente.")
            return null
        }
        val response = apiClient.service.granjasDisponibles().execute()
        if (servidorNoDisponible(response.code())) {
            throw IOException("El servidor no puede consultar las granjas para registro.")
        }
        if (!response.isSuccessful) {
            Log.w(TAG, "No se pudieron cargar las granjas del backend (HTTP ${response.code()}).")
            return null
        }
        val remoteIdsByName = response.body().orEmpty()
            .associate { normalizar(it.nombre) to it.id }
        val remoteIds = localFarms.mapNotNull { (_, name) -> remoteIdsByName[normalizar(name)] }
        if (remoteIds.size != localFarms.size) {
            Log.w(TAG, "No se pudieron asociar las granjas locales con las del backend.")
            return null
        }
        return remoteIds
    }

    private fun programarSincronizacion(granjasPermitidas: List<Int>, usuarioId: Long) {
        if (!apiClient.configurado || granjasPermitidas.isEmpty() ||
            apiClient.tokenStore.sesion?.usuarioId != usuarioId) return
        val request = OneTimeWorkRequestBuilder<CloroSyncWorker>()
            .setInputData(
                workDataOf(
                    CloroSyncWorker.KEY_FARM_IDS to granjasPermitidas.distinct().joinToString(","),
                    CloroSyncWorker.KEY_USER_ID to usuarioId
                )
            )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            CloroSyncWorker.WORK_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }

    private fun normalizar(value: String) = value.trim().lowercase(java.util.Locale.ROOT)

    private fun esReintentable(codigo: Int) = codigo == 408 || codigo == 429 || codigo in 500..599

    private fun servidorNoDisponible(codigo: Int) = codigo in setOf(404, 405, 408) || codigo in 500..599

    companion object {
        private const val TAG = "LocalCloroRepository"
        private val operacionesRemotas = Any()
    }
}
