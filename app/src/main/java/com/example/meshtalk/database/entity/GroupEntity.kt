package com.example.meshtalk.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey
    val groupId: String,
    val groupName: String,
    val description: String,
    val createdBy: String,
    val createdAt: Long,
    val groupType: String,
    val isActive: Boolean,
    val lastMessageAt: Long,
    val unreadCount: Int,
    val joinCode: String,
    val secretKey: String? = null
)
