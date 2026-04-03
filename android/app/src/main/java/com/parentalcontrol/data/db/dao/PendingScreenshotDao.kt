package com.parentalcontrol.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.parentalcontrol.data.db.entity.PendingScreenshot

@Dao
interface PendingScreenshotDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(screenshot: PendingScreenshot)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(screenshots: List<PendingScreenshot>)

    @Query("SELECT * FROM pending_screenshots WHERE uploaded = 0 ORDER BY timestamp ASC LIMIT 100")
    suspend fun queryPending(): List<PendingScreenshot>

    @Query("UPDATE pending_screenshots SET uploaded = 1 WHERE id IN (:ids)")
    suspend fun markUploaded(ids: List<Long>)

    @Query("DELETE FROM pending_screenshots WHERE uploaded = 1")
    suspend fun deleteUploaded()
}
