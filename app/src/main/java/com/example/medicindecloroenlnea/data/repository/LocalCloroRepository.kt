package com.example.medicindecloroenlnea.data.repository

import android.content.Context
import android.util.Log
import com.example.medicindecloroenlnea.data.local.AccionLocal
import com.example.medicindecloroenlnea.data.local.AlertaLocal
import com.example.medicindecloroenlnea.data.local.CloroLocalDatabase
import com.example.medicindecloroenlnea.data.local.MedicionLocal
import com.example.medicindecloroenlnea.data.local.UsuarioAutenticado
import com.example.medicindecloroenlnea.data.remote.ApiAccionRequest
import com.example.medicindecloroenlnea.data.remote.ApiLoginRequest
import com.example.medicindecloroenlnea.data.remote.ApiMedicionRequest
import com.example.medicindecloroenlnea.data.remote.ApiRegistroRequest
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
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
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

    override fun obtenerAlertas(): Flow<List<Alerta>> = observar {
        database.obtenerAlertas().map { it.toDomain() }
    }

    fun obtenerAlertasLocales(): Flow<List<AlertaLocal>> = observar(database::obtenerAlertas)

    fun obtenerPendientesSincronizacion(granjasPermitidas: List<Int>): Flow<Int> =
        observar {
            val pendientesMedicion = database.contarPendientesSincronizacion(granjasPermitidas)
            if (apiClient.tokenStore.token == null) {
                pendientesMedicion
            } else {
                val pendientesAccion = database.obtenerAccionesParaSincronizar(granjasPermitidas)
                    .count { !syncStore.isActionSynced(it.id) }
                val pendientesCierre = database.obtenerAlertasParaSincronizar(granjasPermitidas)
                    .count { it.atendida && !syncStore.isAlertClosedRemotely(it.id) }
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
        granjasIds: List<Int>
    ): UsuarioAutenticado? {
        val user = database.registrarUsuario(nombre, correo, direccion, clave, rol, granjasIds)
            ?: return null
        if (rol == RolUsuario.OPERARIO || rol == RolUsuario.AUDITOR) {
            registrarEnBackend(user, clave)
            if (rol.puedeRegistrarMediciones() && apiClient.tokenStore.token != null) {
                programarSincronizacion(user.granjasIds)
            }
        }
        return user
    }

    fun autenticar(correo: String, clave: String): UsuarioAutenticado? {
        apiClient.tokenStore.token = null
        val user = database.autenticar(correo, clave) ?: return null
        autenticarEnBackend(user, clave)
        if (user.rol.puedeRegistrarMediciones() && apiClient.tokenStore.token != null) {
            programarSincronizacion(user.granjasIds)
        }
        return user
    }

    fun registrarMedicion(
        puntoId: Int,
        nivel: Double,
        usuarioId: Long?,
        granjasPermitidas: List<Int>
    ): Boolean {
        if (usuarioId != null && database.obtenerGranjasUsuario(usuarioId).none { it in granjasPermitidas }) {
            return false
        }
        val saved = database.registrarMedicion(puntoId, nivel, usuarioId)
        if (saved && apiClient.tokenStore.token != null) programarSincronizacion(granjasPermitidas)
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
        if (saved && apiClient.tokenStore.token != null) programarSincronizacion(granjasPermitidas)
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
        if (saved && apiClient.tokenStore.token != null) programarSincronizacion(granjasPermitidas)
        return saved
    }

    fun cerrarAlerta(alertaId: Long, usuarioId: Long): Boolean {
        val closed = database.cerrarAlerta(alertaId, usuarioId)
        if (closed && apiClient.tokenStore.token != null) {
            programarSincronizacion(database.obtenerGranjasUsuario(usuarioId))
        }
        return closed
    }

    fun estadoMedicion(
        puntoId: Int,
        nivel: Double,
        granjasPermitidas: List<Int>
    ): EstadoCloro? = database.estadoMedicion(puntoId, nivel, granjasPermitidas)

    fun cerrarSesion() {
        apiClient.tokenStore.token = null
        WorkManager.getInstance(appContext).cancelUniqueWork(CloroSyncWorker.WORK_NAME)
    }

    fun sincronizarPendientesRemotos(granjasPermitidas: List<Int>): Boolean {
        if (!apiClient.configurado) return true
        val pendingMeasurementCount = database.contarPendientesSincronizacion(granjasPermitidas)
        val pendingActions = database.obtenerAccionesParaSincronizar(granjasPermitidas)
            .filterNot { syncStore.isActionSynced(it.id) }
        val localAlerts = database.obtenerAlertasParaSincronizar(granjasPermitidas)
        val pendingClosures = localAlerts.filter {
            it.atendida && !syncStore.isAlertClosedRemotely(it.id)
        }
        if (pendingMeasurementCount == 0 && pendingActions.isEmpty() && pendingClosures.isEmpty()) {
            return true
        }
        val token = apiClient.tokenStore.token ?: return false
        return try {
            val remoteFarmsResponse = apiClient.service.misGranjas("Bearer $token").execute()
            if (!remoteFarmsResponse.isSuccessful) {
                Log.w(TAG, "No se pudieron consultar las granjas remotas (HTTP ${remoteFarmsResponse.code()}).")
                return false
            }
            val remoteFarmIdsByName = remoteFarmsResponse.body().orEmpty()
                .associate { normalizar(it.nombre) to it.id }
            val farmIdMapping = database.obtenerGranjas(granjasPermitidas)
                .mapNotNull { (localId, name) ->
                    remoteFarmIdsByName[normalizar(name)]?.let { localId to it }
                }
                .toMap()
            if (farmIdMapping.size != granjasPermitidas.distinct().size) {
                Log.w(TAG, "No fue posible asociar todas las granjas locales con las del backend.")
                return false
            }

            var allSynced = true
            if (pendingMeasurementCount > 0) {
                val remotePointsResponse = apiClient.service.puntos().execute()
                if (!remotePointsResponse.isSuccessful) {
                    Log.w(TAG, "No se pudieron consultar los puntos remotos (HTTP ${remotePointsResponse.code()}).")
                    return false
                }
                val remotePointsByFarmAndCode = remotePointsResponse.body().orEmpty()
                    .associateBy { "${it.granjaId}:${normalizar(it.codigo)}" }

                for (localFarmId in granjasPermitidas.distinct()) {
                    val remoteFarmId = farmIdMapping[localFarmId]
                    if (remoteFarmId == null) {
                        allSynced = false
                        continue
                    }
                    for (localPoint in database.obtenerPuntos(localFarmId, granjasPermitidas)) {
                        val pending = database.obtenerMediciones(
                            localPoint.id,
                            granjasPermitidas,
                            soloPendientes = true
                        )
                        if (pending.isEmpty()) continue
                        val remotePoint = remotePointsByFarmAndCode[
                            "$remoteFarmId:${normalizar(localPoint.codigo)}"
                        ]
                        if (remotePoint == null) {
                            Log.w(TAG, "El punto ${localPoint.codigo} no existe en el backend.")
                            allSynced = false
                            continue
                        }
                        for (measurement in pending) {
                            val remoteMeasurementId = syncStore.remoteMeasurementId(measurement.id)
                            val request = ApiMedicionRequest(
                                remotePoint.id,
                                normalizarNivelCloro(measurement.valor),
                                measurement.fechaHora
                            )
                            val response = if (remoteMeasurementId == null) {
                                apiClient.service.registrarMedicion(request).execute()
                            } else {
                                apiClient.service.actualizarMedicion(remoteMeasurementId, request).execute()
                            }
                            if (!response.isSuccessful) {
                                val errorDetail = response.errorBody()?.string()?.take(500).orEmpty()
                                Log.w(
                                    TAG,
                                    "La medición ${measurement.id} sigue pendiente " +
                                        "(HTTP ${response.code()}): $errorDetail"
                                )
                                return false
                            }
                            if (remoteMeasurementId == null) {
                                val createdMeasurementId = response.body()?.id
                                if (
                                    createdMeasurementId == null ||
                                    !syncStore.markMeasurementSynced(measurement.id, createdMeasurementId)
                                ) {
                                    Log.w(TAG, "No se pudo guardar la relación de la medición ${measurement.id}.")
                                    allSynced = false
                                    continue
                                }
                            }
                            database.marcarMedicionSincronizada(measurement.id)
                        }
                    }
                }
            }

            if (pendingActions.isNotEmpty() || pendingClosures.isNotEmpty()) {
                val remoteAlertsResponse = apiClient.service.alertas().execute()
                if (!remoteAlertsResponse.isSuccessful) {
                    Log.w(TAG, "No se pudieron consultar las alertas remotas (HTTP ${remoteAlertsResponse.code()}).")
                    return false
                }
                val remoteAlertsByMeasurement = remoteAlertsResponse.body().orEmpty()
                    .associateBy { it.medicionId }
                val localAlertsById = localAlerts.associateBy { it.id }

                for (action in pendingActions) {
                    val localAlert = localAlertsById[action.alertaId]
                    val remoteMeasurementId = localAlert?.let {
                        syncStore.remoteMeasurementId(it.medicionId)
                    }
                    val remoteAlert = remoteMeasurementId?.let(remoteAlertsByMeasurement::get)
                    val requestId = syncStore.actionRequestId(action.id)
                    if (remoteAlert == null || requestId == null) {
                        Log.w(TAG, "No se pudo relacionar la acción ${action.id} con una alerta remota.")
                        allSynced = false
                        continue
                    }
                    val response = apiClient.service.registrarAccion(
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
                        allSynced = false
                    }
                }

                for (alert in pendingClosures) {
                    val remoteMeasurementId = syncStore.remoteMeasurementId(alert.medicionId)
                    val remoteAlert = remoteMeasurementId?.let(remoteAlertsByMeasurement::get)
                    if (remoteAlert == null) {
                        Log.w(TAG, "No se pudo relacionar el cierre local ${alert.id} con una alerta remota.")
                        allSynced = false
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
                    val response = apiClient.service.cerrarAlerta(remoteAlert.id).execute()
                    if (response.isSuccessful && response.body()?.atendida == true) {
                        if (syncStore.markAlertClosedRemotely(alert.id, remoteAlert.id)) {
                            database.notificarCambios()
                        } else {
                            allSynced = false
                        }
                    } else if (response.code() == 409) {
                        val currentAlert = apiClient.service.alerta(remoteAlert.id).execute()
                        if (currentAlert.isSuccessful && currentAlert.body()?.atendida == true &&
                            syncStore.markAlertClosedRemotely(alert.id, remoteAlert.id)
                        ) {
                            database.notificarCambios()
                        } else {
                            Log.w(TAG, "El cierre remoto de la alerta ${alert.id} sigue pendiente.")
                            allSynced = false
                        }
                    } else {
                        Log.w(TAG, "No se pudo cerrar la alerta ${alert.id} (HTTP ${response.code()}).")
                        allSynced = false
                    }
                }
            }
            allSynced
        } catch (error: IOException) {
            Log.w(TAG, "La sincronización quedó pendiente: no se pudo conectar con el backend.", error)
            false
        }
    }

    fun simularMediciones() = database.simularMediciones()

    private fun <T> observar(query: () -> T): Flow<T> = flow {
        emit(query())
        database.cambios.collect { emit(query()) }
    }.flowOn(Dispatchers.IO)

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

    private fun registrarEnBackend(user: UsuarioAutenticado, clave: String) {
        if (!apiClient.configurado) return
        try {
            val remoteFarms = granjasRemotas(user.granjasIds) ?: return
            val response = apiClient.service.registrar(
                ApiRegistroRequest(
                    user.nombre,
                    user.correo,
                    user.direccion,
                    clave,
                    user.rol.name,
                    remoteFarms
                )
            ).execute()
            if (response.isSuccessful) {
                apiClient.tokenStore.token = response.body()?.token
            } else if (response.code() == 409) {
                autenticarEnBackend(user, clave)
            } else {
                Log.w(TAG, "No se pudo registrar la cuenta en el backend (HTTP ${response.code()}).")
            }
        } catch (error: IOException) {
            Log.i(TAG, "La cuenta se guardó localmente; el backend no está disponible.")
        }
    }

    private fun autenticarEnBackend(user: UsuarioAutenticado, clave: String) {
        if (!apiClient.configurado) return
        try {
            val response = apiClient.service.iniciarSesion(
                ApiLoginRequest(user.correo, clave)
            ).execute()
            if (response.isSuccessful) {
                apiClient.tokenStore.token = response.body()?.token
            } else if (
                response.code() == 401 &&
                (user.rol == RolUsuario.OPERARIO || user.rol == RolUsuario.AUDITOR)
            ) {
                registrarEnBackend(user, clave)
            } else {
                Log.i(TAG, "El backend rechazó el login (HTTP ${response.code()}); se mantiene el acceso local.")
            }
        } catch (error: IOException) {
            Log.i(TAG, "Login local: el backend no está disponible.")
        }
    }

    private fun granjasRemotas(localFarmIds: List<Int>): List<Long>? {
        val localFarms = database.obtenerGranjas(localFarmIds)
        if (localFarms.size != localFarmIds.distinct().size) {
            Log.w(TAG, "Una o más granjas seleccionadas no están disponibles localmente.")
            return null
        }
        val response = apiClient.service.granjasDisponibles().execute()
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

    private fun programarSincronizacion(granjasPermitidas: List<Int>) {
        if (!apiClient.configurado || granjasPermitidas.isEmpty()) return
        val request = OneTimeWorkRequestBuilder<CloroSyncWorker>()
            .setInputData(
                workDataOf(CloroSyncWorker.KEY_FARM_IDS to granjasPermitidas.distinct().joinToString(","))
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

    companion object {
        private const val TAG = "LocalCloroRepository"
    }
}
