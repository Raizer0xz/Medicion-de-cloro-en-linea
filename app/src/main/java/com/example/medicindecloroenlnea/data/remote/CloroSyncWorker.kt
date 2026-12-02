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
        if (farmIds.isEmpty()) return Result.failure()

        return if (LocalCloroRepository(applicationContext).sincronizarPendientesRemotos(farmIds)) {
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        const val KEY_FARM_IDS = "farm_ids"
        const val WORK_NAME = "cloro-pending-sync"
    }
}
