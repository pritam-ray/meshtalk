package com.example.meshtalk.mesh.routing

import com.example.meshtalk.database.dao.MessageDao
import com.example.meshtalk.mesh.DeviceIdentity
import com.example.meshtalk.mesh.MeshConfig
import com.example.meshtalk.mesh.protocol.MeshMessage
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

enum class RouteDecision {
    DELIVER_AND_RELAY,
    DROP
}

@Singleton
class MessageRouter internal constructor(
    private val messageDao: MessageDao,
    private val localDeviceId: () -> String
) {
    @Inject
    constructor(
        messageDao: MessageDao,
        deviceIdentity: DeviceIdentity
    ) : this(messageDao, { deviceIdentity.deviceId })
    private val seenLock = Mutex()
    private val seenMessages = LinkedHashSet<String>()

    suspend fun processIncoming(message: MeshMessage): RouteDecision = seenLock.withLock {
        if (message.ttl !in 1..MeshConfig.MAX_TTL) return@withLock RouteDecision.DROP
        if (message.sourceDeviceId == localDeviceId()) return@withLock RouteDecision.DROP
        if (message.messageId in seenMessages) return@withLock RouteDecision.DROP
        if (messageDao.messageExists(message.messageId)) {
            addSeenLocked(message.messageId)
            return@withLock RouteDecision.DROP
        }

        addSeenLocked(message.messageId)
        RouteDecision.DELIVER_AND_RELAY
    }

    suspend fun applyRelayJitter() {
        val jitterMs = Random.nextLong(MeshConfig.MIN_RELAY_JITTER_MS, MeshConfig.MAX_RELAY_JITTER_MS)
        delay(jitterMs)
    }

    fun prepareForRelay(message: MeshMessage): MeshMessage? {
        val newTtl = message.ttl - 1
        if (newTtl <= 0) return null

        return message.copy(
            hopCount = message.hopCount + 1,
            ttl = newTtl,
            previousHopId = localDeviceId()
        )
    }

    suspend fun markAsSeen(messageId: String) = seenLock.withLock {
        addSeenLocked(messageId)
    }

    private fun addSeenLocked(messageId: String) {
        seenMessages.add(messageId)
        if (seenMessages.size > MeshConfig.MESSAGE_CACHE_SIZE) {
            seenMessages.iterator().let { it.next(); it.remove() }
        }
    }
}
