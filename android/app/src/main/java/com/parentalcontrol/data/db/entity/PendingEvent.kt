package com.parentalcontrol.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pending_events",
    indices = [Index(value = ["uploaded"]), Index(value = ["timestamp"])]
)
data class PendingEvent(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val deviceId: String,
    val packageName: String,
    val appName: String = "",
    val eventType: String,
    val text: String = "",
    /** Foreground session length in seconds (used for usage stats). */
    val durationSeconds: Int = 0,
    val timestamp: Long,
    val uploaded: Boolean = false
)
