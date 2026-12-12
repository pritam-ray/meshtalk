package com.example.meshtalk.mesh.protocol

import com.example.meshtalk.mesh.MeshConfig
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Test

class MeshMessageTest {

    private fun sampleMessage(
        ttl: Int = MeshConfig.DEFAULT_TTL,
        hopCount: Int = 0,
        timestamp: Long = 1_700_000_000_000L,
        payload: String = "hello"
    ) = MeshMessage(
        messageId = "msg-1",
        sourceDeviceId = "dev-1",
        sourceDisplayName = "Alice",
        targetGroupId = "ABC234",
        payload = payload,
        timestamp = timestamp,
        hopCount = hopCount,
        ttl = ttl,
        messageType = "TEXT",
        previousHopId = "dev-1"
    )

    @Test
    fun fromBytesOrNull_roundtripsValidAndRejectsInvalidPackets() {
        val valid = sampleMessage()
        val decoded = MeshMessage.fromBytesOrNull(valid.toBytes())
        assertEquals(valid, decoded)

        assertNull(MeshMessage.fromBytesOrNull(ByteArray(0)))
        assertNull(MeshMessage.fromBytesOrNull(sampleMessage(ttl = 0).toBytes()))
        assertNull(MeshMessage.fromBytesOrNull(sampleMessage(ttl = MeshConfig.MAX_TTL + 1).toBytes()))
        assertNull(MeshMessage.fromBytesOrNull(sampleMessage(hopCount = -1).toBytes()))
        assertNull(MeshMessage.fromBytesOrNull(sampleMessage(timestamp = 0L).toBytes()))

        val oversized = sampleMessage(payload = "x".repeat(MeshConfig.MAX_PAYLOAD_SIZE_BYTES + 100)).toBytes()
        assertNotNull(oversized)
        assertNull(MeshMessage.fromBytesOrNull(oversized))
    }

    @Test
    fun getSignableData_coversDisplayNameAndMessageType() {
        val base = sampleMessage()
        val alteredName = base.copy(sourceDisplayName = "Impersonator")
        val alteredType = base.copy(messageType = "ANNOUNCEMENT")

        assertFalse(base.getSignableData().contentEquals(alteredName.getSignableData()))
        assertFalse(base.getSignableData().contentEquals(alteredType.getSignableData()))
    }
}
