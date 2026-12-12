package com.example.meshtalk.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "messages",
    indices = [
        Index(value = ["groupId", "timestamp"]),
        Index(value = ["messageId"], unique = true),
        Index(value = ["status"])
    ]
)
data class MessageEntity(
    @PrimaryKey
    val messageId: String,
    val groupId: String,
    val senderId: String,
    val senderDisplayName: String,
    val senderFingerprint: String = "",
    val isVerified: Boolean = true,
    val content: String,
    val timestamp: Long,
    val receivedAt: Long,
    val hopCount: Int,
    val ttl: Int,
    val status: String,
    val isFromMe: Boolean,
    val messageType: String
)
