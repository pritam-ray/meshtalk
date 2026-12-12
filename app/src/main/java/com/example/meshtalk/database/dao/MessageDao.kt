package com.example.meshtalk.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.meshtalk.database.entity.MessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE groupId = :groupId ORDER BY timestamp ASC")
    fun getMessagesForGroup(groupId: String): Flow<List<MessageEntity>>

    @Upsert
    suspend fun upsertMessage(message: MessageEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE messageId = :messageId)")
    suspend fun messageExists(messageId: String): Boolean

    @Query("UPDATE messages SET status = :status WHERE messageId = :messageId AND isFromMe = 1")
    suspend fun updateOutgoingStatus(messageId: String, status: String)

    @Query("UPDATE messages SET status = 'SENT' WHERE messageId = :messageId AND isFromMe = 1 AND status = 'PENDING'")
    suspend fun markPendingAsSent(messageId: String)

    @Query("DELETE FROM messages WHERE timestamp < :cutoffTimestamp")
    suspend fun purgeOldMessages(cutoffTimestamp: Long)
}
