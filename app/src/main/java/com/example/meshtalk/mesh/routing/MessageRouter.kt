package com.example.meshtalk.mesh.routing

import com.example.meshtalk.database.dao.MessageDao
import com.example.meshtalk.mesh.DeviceIdentity
import com.example.meshtalk.mesh.MeshConfig
import com.example.meshtalk.mesh.protocol.MeshMessage
import kotlinx.coroutines.delay
import java.util.Collections
import kotlin.random.Random
import javax.inject.Inject
import javax.inject.Singleton

enum class RouteDecision {
    DELIVER_AND_RELAY,
    DROP
}

@Singleton
class MessageRouter @Inject constructor(
    private val messageDao: MessageDao,
    private val deviceIdentity: DeviceIdentity
) {
    // LRU cache of seen message IDs for fast deduplication
    private val seenMessages: MutableSet<String> = Collections.synchronizedSet(
        object : LinkedHashSet<String>() {
            override fun add(element: String): Boolean {
                val added = super.add(element)
                if (size > MeshConfig.MESSAGE_CACHE_SIZE) {
                    iterator().let { it.next(); it.remove() }
                }
                return added
            }
        }
    )

    /**
     * Process an incoming mesh message with congestion control. Returns:
     * - DELIVER_AND_RELAY if valid and to be forwarded
     * - DROP if duplicate or expired
     */
    suspend fun processIncoming(message: MeshMessage): RouteDecision {
        // 1. Deduplication: Have we seen this message before?
        if (message.messageId in seenMessages) return RouteDecision.DROP
        if (messageDao.messageExists(message.messageId)) return RouteDecision.DROP

        // 2. TTL check: Has this message expired?
        if (message.ttl <= 0) return RouteDecision.DROP

        // 3. Loop prevention: Did we originate this message?
        if (message.sourceDeviceId == deviceIdentity.deviceId) return RouteDecision.DROP

        // 4. Mark as seen
        seenMessages.add(message.messageId)

        return RouteDecision.DELIVER_AND_RELAY
    }

    suspend fun applyRelayJitter() {
        val jitterMs = Random.nextLong(MeshConfig.MIN_RELAY_JITTER_MS, MeshConfig.MAX_RELAY_JITTER_MS)
        delay(jitterMs)
    }

    /**
     * Prepare a message for relaying: decrement TTL, update hop info
     */
    fun prepareForRelay(message: MeshMessage): MeshMessage? {
        val newTtl = message.ttl - 1
        if (newTtl <= 0) return null

        return message.copy(
            hopCount = message.hopCount + 1,
            ttl = newTtl,
            previousHopId = deviceIdentity.deviceId
        )
    }

    /**
     * Mark a message as seen (for outgoing messages created locally)
     */
    fun markAsSeen(messageId: String) {
        seenMessages.add(messageId)
    }
}
