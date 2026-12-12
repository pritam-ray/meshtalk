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

    @Query("SELECT * FROM messages WHERE groupId = :groupId ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentMessages(groupId: String, limit: Int): Flow<List<MessageEntity>>

    @Upsert
    suspend fun upsertMessage(message: MessageEntity)

    @Upsert
    suspend fun upsertMessages(messages: List<MessageEntity>)

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE messageId = :messageId)")
    suspend fun messageExists(messageId: String): Boolean

    @Query("DELETE FROM messages WHERE timestamp < :cutoffTimestamp")
    suspend fun purgeOldMessages(cutoffTimestamp: Long)

    @Query("SELECT COUNT(*) FROM messages WHERE groupId = :groupId AND receivedAt > :since AND isFromMe = 0")
    fun getUnreadCount(groupId: String, since: Long): Flow<Int>
}
