package com.parentalcontrol.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pending_locations",
    indices = [Index(value = ["uploaded"]), Index(value = ["timestamp"])]
)
data class PendingLocation(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val deviceId: String,
    val lat: Double,
    val lng: Double,
    val accuracy: Float,
    val timestamp: Long,
    val uploaded: Boolean = false
)
