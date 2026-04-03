package com.parentalcontrol.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.parentalcontrol.data.db.entity.PendingLocation

@Dao
interface PendingLocationDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(location: PendingLocation)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(locations: List<PendingLocation>)

    @Query("SELECT * FROM pending_locations WHERE uploaded = 0 ORDER BY timestamp ASC LIMIT 100")
    suspend fun queryPending(): List<PendingLocation>

    @Query("UPDATE pending_locations SET uploaded = 1 WHERE id IN (:ids)")
    suspend fun markUploaded(ids: List<Long>)

    @Query("DELETE FROM pending_locations WHERE uploaded = 1")
    suspend fun deleteUploaded()
}
