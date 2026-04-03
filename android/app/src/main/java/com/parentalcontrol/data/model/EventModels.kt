package com.parentalcontrol.data.model

import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Backend POST /api/events/batch expects a **flat JSON array** of [EventItem].
 * The Retrofit call is annotated with @Body List<EventItem>.
 *
 * Backend-required fields (from events.ts):
 *   packageName     – app package identifier
 *   appName         – human-readable app name (empty string if unavailable)
 *   eventType       – "foreground" | "background"
 *   durationSeconds – seconds in foreground (0 for instantaneous events)
 *   occurredAt      – ISO-like timestamp "YYYY-MM-DD HH:mm:ss"
 */
data class EventItem(
    val packageName: String,
    val appName: String,
    val eventType: String,
    val durationSeconds: Int,
    val occurredAt: String
) : Serializable {

    companion object {
        private val DATE_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        /** Android accessibility event types → backend event types. */
        fun mapEventType(androidType: String): String = when (androidType) {
            "APP_SWITCH" -> "foreground"
            "APP_SESSION_END" -> "background"
            else -> "background"
        }

        fun formatTimestamp(epochMs: Long): String =
            DATE_FORMAT.format(Date(epochMs))
    }
}
