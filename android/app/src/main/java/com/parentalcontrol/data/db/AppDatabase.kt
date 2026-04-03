package com.parentalcontrol.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.parentalcontrol.data.db.dao.PendingBrowseHistoryDao
import com.parentalcontrol.data.db.dao.PendingEventDao
import com.parentalcontrol.data.db.dao.PendingLocationDao
import com.parentalcontrol.data.db.dao.PendingScreenshotDao
import com.parentalcontrol.data.db.entity.PendingBrowseHistory
import com.parentalcontrol.data.db.entity.PendingEvent
import com.parentalcontrol.data.db.entity.PendingLocation
import com.parentalcontrol.data.db.entity.PendingScreenshot

@Database(
    entities = [
        PendingEvent::class,
        PendingLocation::class,
        PendingScreenshot::class,
        PendingBrowseHistory::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun pendingEventDao(): PendingEventDao
    abstract fun pendingBrowseHistoryDao(): PendingBrowseHistoryDao
    abstract fun pendingLocationDao(): PendingLocationDao
    abstract fun pendingScreenshotDao(): PendingScreenshotDao

    companion object {
        const val DATABASE_NAME = "parental_control.db"
    }
}
