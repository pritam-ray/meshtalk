package com.example.meshtalk.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "relay_queue",
    indices = [Index(value = ["messageId"], unique = true)]
)
data class RelayQueueEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val messageId: String,
    val serializedPayload: ByteArray,
    val targetGroupId: String,
    val originDeviceId: String,
    val remainingTtl: Int,
    val addedAt: Long,
    val retryCount: Int = 0,
    val relayedTo: String = ""
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as RelayQueueEntity
        return id == other.id && messageId == other.messageId
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + messageId.hashCode()
        return result
    }
}
