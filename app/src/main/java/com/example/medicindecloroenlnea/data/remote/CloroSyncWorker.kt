package com.example.medicindecloroenlnea.data.remote

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.medicindecloroenlnea.data.repository.LocalCloroRepository

class CloroSyncWorker(
    appContext: Context,
    workerParameters: WorkerParameters
) : Worker(appContext, workerParameters) {

    override fun doWork(): Result {
        val farmIds = inputData.getString(KEY_FARM_IDS)
            ?.split(",")
            ?.mapNotNull(String::toIntOrNull)
            ?.distinct()
            .orEmpty()
        val usuarioId = inputData.getLong(KEY_USER_ID, -1)
        if (farmIds.isEmpty() || usuarioId <= 0) return Result.success()

        return if (LocalCloroRepository(applicationContext).sincronizarPendientesRemotos(farmIds, usuarioId)) {
            Result.success()
        } else if (runAttemptCount < MAX_REINTENTOS) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    companion object {
        const val KEY_FARM_IDS = "farm_ids"
        const val KEY_USER_ID = "usuario_id"
        const val WORK_NAME = "cloro-pending-sync"
        private const val MAX_REINTENTOS = 4
    }
}
