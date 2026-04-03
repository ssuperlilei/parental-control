package com.parentalcontrol.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.parentalcontrol.ui.SetupActivity

class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
        private const val CHANNEL_ID = "boot_alert_channel"
        private const val NOTIFICATION_ID = 2001
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != "android.intent.action.LOCKED_BOOT_COMPLETED"
        ) return

        Log.i(TAG, "Boot completed — starting monitor service")

        // Start main foreground service
        val serviceIntent = Intent(context, MonitorForegroundService::class.java).apply {
            action = MonitorForegroundService.ACTION_START
        }
        ContextCompat.startForegroundService(context, serviceIntent)

        // Warn the parent if accessibility service is not enabled
        if (!isAccessibilityEnabled(context)) {
            Log.w(TAG, "Accessibility service not enabled — sending reminder notification")
            sendAccessibilityReminder(context)
        }
    }

    // ── Accessibility Check ───────────────────────────────────────────────────

    private fun isAccessibilityEnabled(context: Context): Boolean {
        val componentName = ComponentName(
            context.packageName,
            MonitorAccessibilityService::class.java.canonicalName!!
        ).flattenToString()

        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        return enabledServices.split(':').any { it.equals(componentName, ignoreCase = true) }
    }

    // ── Notification ──────────────────────────────────────────────────────────

    private fun sendAccessibilityReminder(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)

        val channel = NotificationChannel(
            CHANNEL_ID,
            "设置提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "家长控制权限设置提醒"
        }
        nm.createNotificationChannel(channel)

        // Tap → open SetupActivity at the accessibility step
        val tapIntent = Intent(context, SetupActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(SetupActivity.EXTRA_JUMP_TO_STEP, SetupActivity.STEP_ACCESSIBILITY)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("家长监护需要您的操作")
            .setContentText("无障碍服务未开启，点击此通知立即开启，确保正常监控")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("无障碍服务已关闭，家长监护功能无法正常工作。\n请点击此通知，在设置页面重新开启无障碍权限。"))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        nm.notify(NOTIFICATION_ID, notification)
    }
}
