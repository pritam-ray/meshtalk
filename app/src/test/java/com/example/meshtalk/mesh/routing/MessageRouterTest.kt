package com.example.meshtalk.mesh.routing

import com.example.meshtalk.database.dao.MessageDao
import com.example.meshtalk.database.entity.MessageEntity
import com.example.meshtalk.mesh.MeshConfig
import com.example.meshtalk.mesh.protocol.MeshMessage
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessageRouterTest {

    private class FakeMessageDao(private val existingIds: Set<String> = emptySet()) : MessageDao {
        override fun getMessagesForGroup(groupId: String): Flow<List<MessageEntity>> = emptyFlow()
        override suspend fun upsertMessage(message: MessageEntity) = Unit
        override suspend fun messageExists(messageId: String): Boolean = messageId in existingIds
        override suspend fun updateOutgoingStatus(messageId: String, status: String) = Unit
        override suspend fun markPendingAsSent(messageId: String) = Unit
        override suspend fun purgeOldMessages(cutoffTimestamp: Long) = Unit
    }

    private fun msg(
        id: String = "m1",
        source: String = "peer-a",
        ttl: Int = MeshConfig.DEFAULT_TTL
    ) = MeshMessage(
        messageId = id,
        sourceDeviceId = source,
        sourceDisplayName = "Peer",
        targetGroupId = "GRP123",
        payload = "hi",
        timestamp = 1_700_000_000_000L,
        hopCount = 0,
        ttl = ttl,
        messageType = "TEXT",
        previousHopId = source
    )

    @Test
    fun processIncoming_dropsDuplicatesSelfAndInvalidTtl() = runTest {
        val router = MessageRouter(FakeMessageDao(existingIds = setOf("persisted"))) { "me" }

        assertEquals(RouteDecision.DELIVER_AND_RELAY, router.processIncoming(msg(id = "fresh")))
        assertEquals(RouteDecision.DROP, router.processIncoming(msg(id = "fresh")))
        assertEquals(RouteDecision.DROP, router.processIncoming(msg(id = "persisted")))
        assertEquals(RouteDecision.DROP, router.processIncoming(msg(id = "self", source = "me")))
        assertEquals(RouteDecision.DROP, router.processIncoming(msg(id = "expired", ttl = 0)))
        assertEquals(RouteDecision.DROP, router.processIncoming(msg(id = "flood", ttl = MeshConfig.MAX_TTL + 1)))
    }

    @Test
    fun processIncoming_handlesConcurrentDeliveriesWithoutDoubleRelay() = runTest {
        val router = MessageRouter(FakeMessageDao()) { "me" }
        val decisions = (1..8).map {
            async { router.processIncoming(msg(id = "race-msg")) }
        }.awaitAll()

        assertEquals(1, decisions.count { it == RouteDecision.DELIVER_AND_RELAY })
        assertEquals(7, decisions.count { it == RouteDecision.DROP })
    }

    @Test
    fun prepareForRelay_decrementsTtlAndStopsAtZero() {
        val router = MessageRouter(FakeMessageDao()) { "me" }
        val relayed = router.prepareForRelay(msg(ttl = 2))
        assertEquals(1, relayed?.ttl)
        assertEquals(1, relayed?.hopCount)
        assertEquals("me", relayed?.previousHopId)

        assertNull(router.prepareForRelay(msg(ttl = 1)))
    }
}
