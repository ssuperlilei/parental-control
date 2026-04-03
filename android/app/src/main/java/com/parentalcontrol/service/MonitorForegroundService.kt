package com.parentalcontrol.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.parentalcontrol.data.AppPreferences
import com.parentalcontrol.data.repository.UploadRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

@AndroidEntryPoint
class MonitorForegroundService : Service() {

    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var uploadRepository: UploadRepository
    @Inject lateinit var screenCaptureHelper: ScreenCaptureHelper
    @Inject lateinit var locationHelper: LocationHelper

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var uploadJob: Job? = null
    private var screenshotJob: Job? = null
    private var mediaProjection: MediaProjection? = null

    private val isCapturing = AtomicBoolean(false)

    companion object {
        private const val TAG = "MonitorForegroundSvc"
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID = "monitor_channel"
        const val ACTION_START = "com.parentalcontrol.action.START"
        const val ACTION_STOP = "com.parentalcontrol.action.STOP"
        /**
         * Send this action from SetupActivity on Android 14+ **before** calling
         * createScreenCaptureIntent(). The service upgrades its foreground type to include
         * MEDIA_PROJECTION so the subsequent getMediaProjection() call is accepted.
         */
        const val ACTION_PREPARE_MEDIA_PROJECTION = "com.parentalcontrol.action.PREPARE_MEDIA_PROJECTION"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_PROJECTION_DATA = "extra_projection_data"
    }

    inner class LocalBinder : Binder() {
        fun getService(): MonitorForegroundService = this@MonitorForegroundService
    }

    private val binder = LocalBinder()

    override fun onCreate() {
        super.onCreate()
        startForegroundWithNotification()
        startUploadJob()
        startScreenshotJob()
        startLocationTracking()
        KeepAliveWorker.schedule(this)
        Log.i(TAG, "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PREPARE_MEDIA_PROJECTION -> {
                // Android 14+: must hold MEDIA_PROJECTION type before showing the consent dialog.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    upgradeForegroundTypeForMediaProjection()
                }
            }
            else -> {
                val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                    ?: Activity.RESULT_CANCELED
                val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent?.getParcelableExtra(EXTRA_PROJECTION_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent?.getParcelableExtra(EXTRA_PROJECTION_DATA)
                }
                if (resultCode == Activity.RESULT_OK && data != null) {
                    setMediaProjection(resultCode, data)
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onDestroy() {
        locationHelper.stopLocationUpdates()
        mediaProjection?.stop()
        mediaProjection = null
        serviceScope.cancel()
        Log.i(TAG, "Service destroyed")
        super.onDestroy()
    }

    // ── Public API ────────────────────────────────────────────────────────────

    fun setMediaProjection(resultCode: Int, data: Intent) {
        val mgr = getSystemService(MediaProjectionManager::class.java)
        mediaProjection?.stop()

        // Android 14+: ensure MEDIA_PROJECTION type is set before calling getMediaProjection().
        // ACTION_PREPARE_MEDIA_PROJECTION should have already done this; this call is a safety net.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            upgradeForegroundTypeForMediaProjection()
        }

        try {
            mediaProjection = mgr.getMediaProjection(resultCode, data)
            Log.d(TAG, "MediaProjection bound")
        } catch (e: Exception) {
            Log.e(TAG, "getMediaProjection failed: ${e.message}")
        }
    }

    fun updateConfig(intervalSeconds: Int) {
        serviceScope.launch { appPreferences.setUploadIntervalSeconds(intervalSeconds) }
    }

    // ── Foreground Type Management ────────────────────────────────────────────

    /**
     * Upgrades the foreground service type to include MEDIA_PROJECTION (API 34+).
     *
     * Tries combinations in order:
     *   1. LOCATION | MEDIA_PROJECTION  — normal case after setup is complete
     *   2. SPECIAL_USE | MEDIA_PROJECTION — fallback when location permission not granted
     *   3. MEDIA_PROJECTION alone         — last resort
     */
    private fun upgradeForegroundTypeForMediaProjection() {
        val notification = buildNotification()
        val attempts = listOf(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )
        for (type in attempts) {
            try {
                startForeground(NOTIFICATION_ID, notification, type)
                Log.d(TAG, "Foreground type upgraded to $type for MediaProjection")
                return
            } catch (e: Exception) {
                Log.w(TAG, "startForeground(type=$type) failed: ${e.message}")
            }
        }
        Log.e(TAG, "All attempts to upgrade foreground type for MediaProjection failed")
    }

    // ── Location Tracking ─────────────────────────────────────────────────────

    private fun startLocationTracking() {
        if (!hasLocationPermission()) {
            Log.w(TAG, "Location tracking skipped: permission not granted")
            return
        }
        locationHelper.startLocationUpdates { lat, lng, accuracy ->
            serviceScope.launch(Dispatchers.IO) {
                uploadRepository.uploadLocation(lat, lng, accuracy)
            }
        }
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    // ── Upload Job ────────────────────────────────────────────────────────────

    private fun startUploadJob() {
        uploadJob?.cancel()
        uploadJob = serviceScope.launch(Dispatchers.IO) {
            while (true) {
                val deviceId = appPreferences.deviceId.first()
                val hasToken = appPreferences.deviceSecret.first().isNotEmpty()
                if (hasToken) {
                    uploadRepository.sendHeartbeat()
                }
                if (deviceId.isNotEmpty()) {
                    uploadRepository.uploadPendingEvents()
                    uploadRepository.uploadPendingBrowseHistory()
                    uploadRepository.uploadPendingScreenshots()
                }
                val intervalSec = appPreferences.uploadIntervalSeconds.first().coerceIn(15, 3600)
                delay(intervalSec * 1000L)
            }
        }
    }

    // ── Screenshot Job ────────────────────────────────────────────────────────

    private fun startScreenshotJob() {
        screenshotJob?.cancel()
        screenshotJob = serviceScope.launch(Dispatchers.IO) {
            while (true) {
                val interval = appPreferences.screenshotIntervalSeconds.first()
                val projection = mediaProjection
                if (projection != null && isCapturing.compareAndSet(false, true)) {
                    runCatching {
                        val deviceId = appPreferences.deviceId.first()
                        screenCaptureHelper.captureScreen(projection, this@MonitorForegroundService, deviceId)
                    }.onFailure { Log.w(TAG, "captureScreen error: ${it.message}") }
                        .also { isCapturing.set(false) }
                }
                delay(interval * 1000L)
            }
        }
    }

    // ── Notification ──────────────────────────────────────────────────────────

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("家长监护运行中")
            .setContentText("设备监控已启动")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun startForegroundWithNotification() {
        val channel = NotificationChannel(
            CHANNEL_ID, "家长监护服务", NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "持续运行的设备监控服务"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Try LOCATION type first; fall back to SPECIAL_USE if location permission
            // is not yet granted (e.g. service started by BootReceiver before setup).
            try {
                startForeground(
                    NOTIFICATION_ID, buildNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } catch (e: SecurityException) {
                Log.w(TAG, "LOCATION type unavailable (permission not granted), using SPECIAL_USE")
                startForeground(
                    NOTIFICATION_ID, buildNotification(),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            }
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
    }
}
