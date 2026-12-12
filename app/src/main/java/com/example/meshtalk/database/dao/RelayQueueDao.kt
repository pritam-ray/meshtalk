package com.example.meshtalk.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.meshtalk.database.entity.RelayQueueEntity

@Dao
interface RelayQueueDao {
    @Query("SELECT * FROM relay_queue WHERE remainingTtl > 0 ORDER BY addedAt ASC")
    suspend fun getPendingRelays(): List<RelayQueueEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(relay: RelayQueueEntity): Long

    @Query("DELETE FROM relay_queue WHERE messageId = :messageId")
    suspend fun dequeue(messageId: String)

    @Query("UPDATE relay_queue SET retryCount = retryCount + 1, relayedTo = :relayedTo WHERE messageId = :messageId")
    suspend fun markRelayed(messageId: String, relayedTo: String)

    @Query("DELETE FROM relay_queue WHERE addedAt < :cutoff OR retryCount > :maxRetries")
    suspend fun purgeStale(cutoff: Long, maxRetries: Int = 10)
}
