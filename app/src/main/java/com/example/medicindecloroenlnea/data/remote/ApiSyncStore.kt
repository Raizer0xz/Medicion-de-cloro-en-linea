package com.example.medicindecloroenlnea.data.remote

import android.content.Context
import java.util.UUID

class ApiSyncStore(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences("cloro-api-sync", Context.MODE_PRIVATE)

    fun remoteMeasurementId(localId: Long): Long? =
        preferences.getLong(measurementKey(localId), INVALID_ID)
            .takeIf { it != INVALID_ID }

    fun localIdsMedicionesRemotas(): Map<Long, Long> = preferences.all.mapNotNull { (clave, valor) ->
        if (!clave.startsWith("measurement:")) return@mapNotNull null
        val localId = clave.substringAfter(':').toLongOrNull() ?: return@mapNotNull null
        val remotoId = valor as? Long ?: return@mapNotNull null
        remotoId to localId
    }.toMap()

    fun markMeasurementSynced(localId: Long, remoteId: Long): Boolean =
        preferences.edit().putLong(measurementKey(localId), remoteId).commit()

    fun isActionSynced(localId: Long): Boolean =
        preferences.contains(actionKey(localId))

    fun markActionSynced(localId: Long, remoteId: Long): Boolean =
        preferences.edit().putLong(actionKey(localId), remoteId).commit()

    fun actionRequestId(localId: Long): String? = deviceId()?.let { "$it:$localId" }

    fun measurementRequestId(localId: Long): String? = deviceId()?.let {
        UUID.nameUUIDFromBytes("$it:measurement:$localId".toByteArray(Charsets.UTF_8)).toString()
    }

    private fun deviceId(): String? {
        var deviceId = preferences.getString(DEVICE_ID_KEY, null)
        if (deviceId == null) {
            deviceId = UUID.randomUUID().toString()
            if (!preferences.edit().putString(DEVICE_ID_KEY, deviceId).commit()) return null
        }
        return deviceId
    }

    fun isAlertClosedRemotely(localId: Long): Boolean =
        preferences.contains(closedAlertKey(localId))

    fun markAlertClosedRemotely(localId: Long, remoteId: Long): Boolean =
        preferences.edit().putLong(closedAlertKey(localId), remoteId).commit()

    private fun measurementKey(localId: Long) = "measurement:$localId"
    private fun actionKey(localId: Long) = "action:$localId"
    private fun closedAlertKey(localId: Long) = "closed-alert:$localId"

    companion object {
        private const val DEVICE_ID_KEY = "device-id"
        private const val INVALID_ID = -1L
    }
}
