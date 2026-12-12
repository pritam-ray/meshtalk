package com.example.meshtalk.mesh.protocol

import com.example.meshtalk.mesh.MeshConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MeshMessage(
    val messageId: String,
    val sourceDeviceId: String,
    val sourceDisplayName: String,
    val targetGroupId: String,
    val payload: String,
    val timestamp: Long,
    val hopCount: Int,
    val ttl: Int,
    val messageType: String,
    val previousHopId: String,
    val senderPublicKey: String = "",
    val signature: String = "",
    val protocolVersion: Int = 1
) {
    /**
     * Length-prefixed canonical signable representation covering all immutable origin fields.
     */
    fun getSignableData(): ByteArray {
        val fields = listOf(
            protocolVersion.toString(),
            messageId,
            sourceDeviceId,
            sourceDisplayName,
            targetGroupId,
            messageType,
            payload,
            timestamp.toString()
        )
        return fields.joinToString("|") { "${it.length}:$it" }.toByteArray(Charsets.UTF_8)
    }

    fun toBytes(): ByteArray = json.encodeToString(this).toByteArray(Charsets.UTF_8)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromBytesOrNull(bytes: ByteArray): MeshMessage? {
            return try {
                if (bytes.isEmpty() || bytes.size > MeshConfig.MAX_PAYLOAD_SIZE_BYTES) return null
                val msg = json.decodeFromString<MeshMessage>(String(bytes, Charsets.UTF_8))
                val isValid = msg.messageId.isNotBlank() &&
                    msg.sourceDeviceId.isNotBlank() &&
                    msg.targetGroupId.isNotBlank() &&
                    msg.ttl in 1..MeshConfig.MAX_TTL &&
                    msg.hopCount >= 0 &&
                    msg.timestamp > 0L
                if (isValid) msg else null
            } catch (_: Exception) {
                null
            }
        }
    }
}
