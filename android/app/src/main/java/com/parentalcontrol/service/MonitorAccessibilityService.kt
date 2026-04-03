package com.parentalcontrol.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.pm.PackageManager
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.parentalcontrol.data.AppPreferences
import com.parentalcontrol.data.db.dao.PendingBrowseHistoryDao
import com.parentalcontrol.data.db.dao.PendingEventDao
import com.parentalcontrol.data.db.entity.PendingBrowseHistory
import com.parentalcontrol.data.db.entity.PendingEvent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import javax.inject.Inject

@AndroidEntryPoint
class MonitorAccessibilityService : AccessibilityService() {

    @Inject lateinit var pendingEventDao: PendingEventDao
    @Inject lateinit var pendingBrowseHistoryDao: PendingBrowseHistoryDao
    @Inject lateinit var appPreferences: AppPreferences

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var urlCaptureJob: Job? = null
    private var lastStoredBrowseKey: String = ""
    private var lastStoredBrowseAt: Long = 0L
    /** Debounce rapid WINDOW_CONTENT_CHANGED storms from WebView. */
    private var lastBrowseScheduleWallMs: Long = 0L
    /** Debounce rapid window/content events from the same browser package. */
    private var lastBrowserUrlScheduleWallMs: Long = 0L
    private var lastBrowserUrlSchedulePackage: String = ""

    /** Last top-window package; used to compute foreground duration on switch. */
    private var lastForegroundPackage: String? = null
    private var lastForegroundStartMs: Long = 0L

    companion object {
        private const val TAG = "MonitorA11yService"
        private const val MAX_TEXT_LENGTH = 200
        private const val MAX_SESSION_SECONDS = 24 * 3600

        // Event type string constants used as Room eventType values
        private const val TYPE_APP_SESSION_END = "APP_SESSION_END"
        private const val TYPE_TEXT_INPUT = "TEXT_INPUT"
        private const val TYPE_NOTIFICATION = "NOTIFICATION"
        private const val TYPE_BUTTON_CLICK = "BUTTON_CLICK"
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPES_ALL_MASK
            feedbackType = AccessibilityServiceInfo.FEEDBACK_ALL_MASK
            notificationTimeout = 50
            flags = flags or
                    AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        Log.i(TAG, "Accessibility service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val packageName = event.packageName?.toString() ?: return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> handleWindowStateChanged(event, packageName)
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ->
                maybeScheduleBrowseOnContentChange(packageName)
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> handleTextInput(event, packageName)
            AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED -> handleNotification(event, packageName)
            AccessibilityEvent.TYPE_VIEW_CLICKED -> handleButtonClick(event, packageName)
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "Accessibility service interrupted")
    }

    override fun onDestroy() {
        urlCaptureJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    // ── Event Handlers ────────────────────────────────────────────────────────

    @Suppress("UNUSED_PARAMETER")
    private fun handleWindowStateChanged(event: AccessibilityEvent, packageName: String) {
        val now = System.currentTimeMillis()
        if (lastForegroundPackage != packageName) {
            if (lastForegroundPackage != null) {
                val durationSec = ((now - lastForegroundStartMs) / 1000)
                    .toInt()
                    .coerceIn(0, MAX_SESSION_SECONDS)
                insertEvent(
                    packageName = lastForegroundPackage!!,
                    eventType = TYPE_APP_SESSION_END,
                    text = "",
                    durationSeconds = durationSec,
                    timestamp = now
                )
            }
            lastForegroundPackage = packageName
            lastForegroundStartMs = now
        }
        // Same-app navigation (e.g. opening 百度 inside Chrome) often only fires
        // WINDOW_STATE_CHANGED with the same package — still try to read the URL.
        scheduleBrowserUrlCapture(packageName)
    }

    private fun maybeScheduleBrowseOnContentChange(packageName: String) {
        if (!BrowserUrlCapture.isBrowserPackage(packageName)) return
        val now = System.currentTimeMillis()
        if (now - lastBrowseScheduleWallMs < 900L) return
        lastBrowseScheduleWallMs = now
        scheduleBrowserUrlCapture(packageName)
    }

    private fun scheduleBrowserUrlCapture(packageName: String) {
        if (!BrowserUrlCapture.isBrowserPackage(packageName)) return
        urlCaptureJob?.cancel()
        urlCaptureJob = serviceScope.launch {
            val delaysMs = longArrayOf(400L, 1100L, 2200L, 3800L)
            var prev = 0L
            for (target in delaysMs) {
                delay(target - prev)
                prev = target
                val root = rootInActiveWindow ?: continue
                try {
                    val url = BrowserUrlCapture.extractUrl(root, packageName)
                    if (url != null) {
                        persistBrowseRecord(url, packageName)
                        Log.d(TAG, "Captured browse URL for $packageName")
                        return@launch
                    }
                } finally {
                    root.recycle()
                }
            }
            Log.d(TAG, "No URL extracted for $packageName after retries")
        }
    }

    private suspend fun persistBrowseRecord(url: String, packageName: String) {
        val now = System.currentTimeMillis()
        val key = "$packageName|$url"
        if (key == lastStoredBrowseKey && now - lastStoredBrowseAt < 60_000L) return
        lastStoredBrowseKey = key
        lastStoredBrowseAt = now
        try {
            pendingBrowseHistoryDao.insert(
                PendingBrowseHistory(
                    url = url.take(2000),
                    title = "",
                    packageName = packageName,
                    timestamp = now
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "persistBrowseRecord failed: ${e.message}")
        }
    }

    private fun handleTextInput(event: AccessibilityEvent, packageName: String) {
        val rawText = event.text.joinToString(separator = "") { it?.toString() ?: "" }
        if (rawText.isBlank()) return

        val text = if (rawText.length > MAX_TEXT_LENGTH) {
            rawText.substring(0, MAX_TEXT_LENGTH)
        } else {
            rawText
        }
        insertEvent(
            packageName = packageName,
            eventType = TYPE_TEXT_INPUT,
            text = text
        )
    }

    private fun handleNotification(event: AccessibilityEvent, packageName: String) {
        val notificationText = event.text.joinToString(separator = " ") { it?.toString() ?: "" }
        if (notificationText.isBlank()) return

        insertEvent(
            packageName = packageName,
            eventType = TYPE_NOTIFICATION,
            text = notificationText.take(MAX_TEXT_LENGTH)
        )
    }

    private fun handleButtonClick(event: AccessibilityEvent, packageName: String) {
        val description = event.contentDescription?.toString() ?: ""
        val text = if (description.isNotBlank()) {
            description
        } else {
            event.text.joinToString(separator = " ") { it?.toString() ?: "" }
        }
        if (text.isBlank()) return

        insertEvent(
            packageName = packageName,
            eventType = TYPE_BUTTON_CLICK,
            text = text.take(MAX_TEXT_LENGTH)
        )
    }

    // ── Room Insert ───────────────────────────────────────────────────────────

    private fun resolveApplicationLabel(packageName: String): String {
        return try {
            val pm: PackageManager = packageManager
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            ""
        }
    }

    private fun insertEvent(
        packageName: String,
        eventType: String,
        text: String,
        durationSeconds: Int = 0,
        timestamp: Long = System.currentTimeMillis()
    ) {
        serviceScope.launch {
            try {
                val deviceId = appPreferences.deviceId.first()
                val entity = PendingEvent(
                    deviceId = deviceId,
                    packageName = packageName,
                    appName = resolveApplicationLabel(packageName),
                    eventType = eventType,
                    text = text,
                    durationSeconds = durationSeconds,
                    timestamp = timestamp
                )
                pendingEventDao.insert(entity)
            } catch (e: Exception) {
                Log.w(TAG, "insertEvent failed: ${e.message}")
            }
        }
    }
}
