package com.parentalcontrol.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pending_browse_history",
    indices = [Index(value = ["uploaded"]), Index(value = ["timestamp"])]
)
data class PendingBrowseHistory(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val url: String,
    val title: String = "",
    val packageName: String = "",
    val timestamp: Long,
    val uploaded: Boolean = false
)
