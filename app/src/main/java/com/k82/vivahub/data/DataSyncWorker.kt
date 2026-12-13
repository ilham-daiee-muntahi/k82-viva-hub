package com.k82.vivahub.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class DataSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = DataSyncPrefs(applicationContext)
        val manager = DataSyncManager(applicationContext)
        if (!manager.isOnline(requireWifi = prefs.wifiOnly)) {
            return Result.retry()
        }
        return when (val res = manager.syncNow(forceAll = false)) {
            is DataSyncManager.SyncResult.Updated -> {
                if (res.changedCount > 0) {
                    prefs.pendingReloadCount += res.changedCount
                }
                Result.success()
            }
            is DataSyncManager.SyncResult.UpToDate -> Result.success()
            is DataSyncManager.SyncResult.Error -> Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "k82_viva_auto_data_sync"

        fun schedule(context: Context, interval: SyncInterval, wifiOnly: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (interval == SyncInterval.OFF || interval.hours <= 0L) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<DataSyncWorker>(
                interval.hours,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
