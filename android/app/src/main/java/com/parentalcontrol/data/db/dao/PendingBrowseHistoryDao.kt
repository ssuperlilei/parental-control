package com.parentalcontrol.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.parentalcontrol.data.db.entity.PendingBrowseHistory

@Dao
interface PendingBrowseHistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(row: PendingBrowseHistory)

    @Query("SELECT * FROM pending_browse_history WHERE uploaded = 0 ORDER BY timestamp ASC LIMIT 100")
    suspend fun queryPending(): List<PendingBrowseHistory>

    @Query("UPDATE pending_browse_history SET uploaded = 1 WHERE id IN (:ids)")
    suspend fun markUploaded(ids: List<Long>)

    @Query("DELETE FROM pending_browse_history WHERE uploaded = 1")
    suspend fun deleteUploaded()
}
