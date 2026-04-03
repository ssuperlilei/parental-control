package com.parentalcontrol.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pending_screenshots",
    indices = [Index(value = ["uploaded"]), Index(value = ["timestamp"])]
)
data class PendingScreenshot(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val deviceId: String,
    val filePath: String,
    val timestamp: Long,
    val uploaded: Boolean = false
)
