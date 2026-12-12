package com.example.meshtalk.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.example.meshtalk.database.entity.GroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {
    @Query("SELECT * FROM groups WHERE isActive = 1 ORDER BY lastMessageAt DESC")
    fun getActiveGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM groups WHERE groupId = :groupId")
    fun getGroup(groupId: String): Flow<GroupEntity?>

    @Query("SELECT * FROM groups WHERE groupId = :groupId")
    suspend fun getGroupOnce(groupId: String): GroupEntity?

    @Query("SELECT * FROM groups WHERE joinCode = :code")
    suspend fun getGroupByJoinCode(code: String): GroupEntity?

    @Upsert
    suspend fun upsertGroup(group: GroupEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroupIfAbsent(group: GroupEntity)

    @Query("UPDATE groups SET unreadCount = 0 WHERE groupId = :groupId")
    suspend fun clearUnreadCount(groupId: String)

    @Query("UPDATE groups SET lastMessageAt = :timestamp, unreadCount = unreadCount + :unreadDelta WHERE groupId = :groupId")
    suspend fun updateLastMessage(groupId: String, timestamp: Long, unreadDelta: Int)
}
