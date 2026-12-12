package com.example.meshtalk.mesh.protocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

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
     * Compute data byte array to sign/verify for anti-impersonation:
     * SHA256withECDSA(messageId + sourceDeviceId + targetGroupId + payload + timestamp)
     */
    fun getSignableData(): ByteArray {
        val raw = "$messageId:$sourceDeviceId:$targetGroupId:$payload:$timestamp"
        return raw.toByteArray(Charsets.UTF_8)
    }

    fun toBytes(): ByteArray = Json.encodeToString(this).toByteArray(Charsets.UTF_8)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private const val MAX_RAW_PAYLOAD_BYTES = 64 * 1024

        fun fromBytesOrNull(bytes: ByteArray): MeshMessage? {
            return try {
                if (bytes.isEmpty() || bytes.size > MAX_RAW_PAYLOAD_BYTES) return null
                val stringData = String(bytes, Charsets.UTF_8)
                val msg = json.decodeFromString<MeshMessage>(stringData)
                if (msg.messageId.isBlank() || msg.sourceDeviceId.isBlank() || msg.targetGroupId.isBlank()) {
                    null
                } else {
                    msg
                }
            } catch (e: Exception) {
                null
            }
        }
    }
}
