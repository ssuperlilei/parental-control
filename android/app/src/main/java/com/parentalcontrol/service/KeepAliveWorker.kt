package com.parentalcontrol.service

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

/**
 * Periodic keep-alive worker that runs every 15 minutes.
 *
 * Responsibilities:
 *  - Ensure [MonitorForegroundService] is always running.
 *
 * Scheduled via [WorkManager.enqueueUniquePeriodicWork] with KEEP policy so only
 * one instance ever exists, even after reboots (WorkManager persists the request).
 */
@HiltWorker
class KeepAliveWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    companion object {
        private const val TAG = "KeepAliveWorker"
        const val WORK_NAME = "keep_alive"
        private const val INTERVAL_MINUTES = 15L

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<KeepAliveWorker>(
                INTERVAL_MINUTES, TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            Log.d(TAG, "KeepAliveWorker scheduled (interval=${INTERVAL_MINUTES}m)")
        }
    }

    override suspend fun doWork(): Result {
        Log.d(TAG, "doWork — checking services")
        ensureMonitorServiceRunning()
        return Result.success()
    }

    // ── Service Checks ────────────────────────────────────────────────────────

    private fun ensureMonitorServiceRunning() {
        if (!isServiceRunning(MonitorForegroundService::class.java)) {
            Log.w(TAG, "MonitorForegroundService not running — restarting")
            val intent = Intent(context, MonitorForegroundService::class.java).apply {
                action = MonitorForegroundService.ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        } else {
            Log.d(TAG, "MonitorForegroundService is running")
        }
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    @Suppress("DEPRECATION")
    private fun isServiceRunning(serviceClass: Class<*>): Boolean {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return manager.getRunningServices(Int.MAX_VALUE)
            .any { it.service.className == serviceClass.name }
    }
}
