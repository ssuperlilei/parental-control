package com.parentalcontrol.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.parentalcontrol.data.db.entity.PendingEvent

@Dao
interface PendingEventDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: PendingEvent)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<PendingEvent>)

    @Query("SELECT * FROM pending_events WHERE uploaded = 0 ORDER BY timestamp ASC LIMIT 100")
    suspend fun queryPending(): List<PendingEvent>

    @Query("UPDATE pending_events SET uploaded = 1 WHERE id IN (:ids)")
    suspend fun markUploaded(ids: List<Long>)

    @Query("DELETE FROM pending_events WHERE uploaded = 1")
    suspend fun deleteUploaded()
}
