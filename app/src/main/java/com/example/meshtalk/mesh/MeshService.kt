package com.example.meshtalk.mesh

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Binder
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.meshtalk.MainActivity
import com.example.meshtalk.R
import com.example.meshtalk.crypto.CryptoManager
import com.example.meshtalk.database.dao.GroupDao
import com.example.meshtalk.database.dao.MessageDao
import com.example.meshtalk.database.dao.PeerDao
import com.example.meshtalk.database.dao.RelayQueueDao
import com.example.meshtalk.database.entity.MessageEntity
import com.example.meshtalk.database.entity.PeerEntity
import com.example.meshtalk.database.entity.RelayQueueEntity
import com.example.meshtalk.mesh.protocol.MeshMessage
import com.example.meshtalk.mesh.routing.MessageRouter
import com.example.meshtalk.mesh.routing.RouteDecision
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@AndroidEntryPoint
class MeshService : Service() {

    @Inject lateinit var messageRouter: MessageRouter
    @Inject lateinit var messageDao: MessageDao
    @Inject lateinit var groupDao: GroupDao
    @Inject lateinit var relayQueueDao: RelayQueueDao
    @Inject lateinit var peerDao: PeerDao
    @Inject lateinit var deviceIdentity: DeviceIdentity
    @Inject lateinit var cryptoManager: CryptoManager

    private lateinit var connectionsClient: ConnectionsClient
    private val activeConnections = ConcurrentHashMap<String, String>()
    private val pendingConnections = ConcurrentHashMap<String, Long>()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _meshStatus = MutableStateFlow(MeshStatus.DISCONNECTED)
    val meshStatus: StateFlow<MeshStatus> = _meshStatus.asStateFlow()

    private val _connectedPeerCount = MutableStateFlow(0)
    val connectedPeerCount: StateFlow<Int> = _connectedPeerCount.asStateFlow()

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            Log.d(TAG, "Connection initiated with endpoint: $endpointId (${info.endpointName})")
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            pendingConnections.remove(endpointId)
            if (result.status.isSuccess) {
                Log.d(TAG, "Successfully connected to peer: $endpointId")
                activeConnections[endpointId] = endpointId
                _connectedPeerCount.value = activeConnections.size
                _meshStatus.value = MeshStatus.ACTIVE

                serviceScope.launch {
                    peerDao.upsertPeer(
                        PeerEntity(
                            deviceId = endpointId,
                            displayName = endpointId.take(8),
                            endpointId = endpointId,
                            lastSeen = System.currentTimeMillis(),
                            isConnected = true,
                            signalStrength = null,
                            publicKey = null
                        )
                    )
                    syncPendingMessages(endpointId)
                }
                updateNotification()
            } else {
                Log.w(TAG, "Connection to $endpointId failed with status: ${result.status.statusCode}")
            }
        }

        override fun onDisconnected(endpointId: String) {
            Log.d(TAG, "Disconnected from peer: $endpointId")
            activeConnections.remove(endpointId)
            pendingConnections.remove(endpointId)
            _connectedPeerCount.value = activeConnections.size
            if (activeConnections.isEmpty()) {
                _meshStatus.value = MeshStatus.SCANNING
            }

            serviceScope.launch {
                peerDao.updateConnectionStatus(endpointId, false, System.currentTimeMillis())
            }
            updateNotification()
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            Log.d(TAG, "Endpoint found: $endpointId (${info.endpointName})")
            if (activeConnections.containsKey(endpointId) || pendingConnections.containsKey(endpointId)) {
                return
            }

            if (activeConnections.size < MeshConfig.MAX_CONCURRENT_CONNECTIONS) {
                pendingConnections[endpointId] = System.currentTimeMillis()
                connectionsClient.requestConnection(
                    deviceIdentity.displayName,
                    endpointId,
                    connectionLifecycleCallback
                ).addOnFailureListener { e ->
                    Log.w(TAG, "requestConnection failed for $endpointId", e)
                    pendingConnections.remove(endpointId)
                }
            }
        }

        override fun onEndpointLost(endpointId: String) {
            Log.d(TAG, "Endpoint lost: $endpointId")
            pendingConnections.remove(endpointId)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            payload.asBytes()?.let { bytes ->
                serviceScope.launch { handleIncomingPayload(endpointId, bytes) }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    override fun onCreate() {
        super.onCreate()
        connectionsClient = Nearby.getConnectionsClient(this)
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        startMesh()

        // Background maintenance loop: auto-restart advertising/discovery and flush pending messages
        serviceScope.launch {
            while (isActive) {
                delay(15_000L) // Every 15 seconds
                cleanStalePendingConnections()
                if (hasPermissions()) {
                    if (activeConnections.isEmpty()) {
                        Log.d(TAG, "Auto-refreshing mesh advertising & discovery...")
                        startMeshInternal()
                    }
                }
                flushRelayQueue()
            }
        }
    }

    fun restartMesh() {
        serviceScope.launch {
            Log.d(TAG, "Manual restartMesh requested")
            startMeshInternal()
        }
    }

    private fun hasPermissions(): Boolean {
        val fineLocation = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val btScan = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
        } else true
        return fineLocation && btScan
    }

    private fun startMesh() {
        if (!hasPermissions()) {
            Log.w(TAG, "Cannot start mesh: permissions not yet granted")
            _meshStatus.value = MeshStatus.DISCONNECTED
            return
        }
        startMeshInternal()
    }

    private fun startMeshInternal() {
        try {
            _meshStatus.value = MeshStatus.SCANNING
            val strategy = Strategy.P2P_CLUSTER

            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()

            connectionsClient.startAdvertising(
                deviceIdentity.displayName,
                MeshConfig.SERVICE_ID,
                connectionLifecycleCallback,
                AdvertisingOptions.Builder().setStrategy(strategy).build()
            ).addOnSuccessListener {
                Log.d(TAG, "Mesh advertising started successfully")
            }.addOnFailureListener { e ->
                Log.e(TAG, "Failed to start advertising", e)
            }

            connectionsClient.startDiscovery(
                MeshConfig.SERVICE_ID,
                endpointDiscoveryCallback,
                DiscoveryOptions.Builder().setStrategy(strategy).build()
            ).addOnSuccessListener {
                Log.d(TAG, "Mesh discovery started successfully")
            }.addOnFailureListener { e ->
                Log.e(TAG, "Failed to start discovery", e)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in startMeshInternal", e)
        }
    }

    private fun cleanStalePendingConnections() {
        val now = System.currentTimeMillis()
        pendingConnections.entries.removeIf { now - it.value > 30_000L }
    }

    private suspend fun handleIncomingPayload(fromEndpoint: String, data: ByteArray) {
        try {
            val meshMessage = MeshMessage.fromBytesOrNull(data) ?: return
            Log.d(TAG, "Received mesh message ${meshMessage.messageId} from $fromEndpoint (group: ${meshMessage.targetGroupId})")

            when (messageRouter.processIncoming(meshMessage)) {
                RouteDecision.DELIVER_AND_RELAY -> {
                    // Cryptographic Anti-Impersonation Verification
                    val isSignatureValid = if (meshMessage.senderPublicKey.isNotBlank() && meshMessage.signature.isNotBlank()) {
                        cryptoManager.verifySignature(
                            meshMessage.getSignableData(),
                            meshMessage.signature,
                            meshMessage.senderPublicKey
                        )
                    } else {
                        false
                    }

                    val senderFingerprint = if (meshMessage.senderPublicKey.isNotBlank()) {
                        cryptoManager.getPublicKeyFingerprint(meshMessage.senderPublicKey)
                    } else {
                        "UNKNOWN"
                    }

                    // Auto-create group if message arrives for a group we've joined but metadata hasn't synced
                    var group = groupDao.getGroupOnce(meshMessage.targetGroupId)
                    if (group == null) {
                        group = groupDao.getGroupByJoinCode(meshMessage.targetGroupId)
                    }
                    if (group == null) {
                        val isBroadcast = meshMessage.messageType == "ANNOUNCEMENT"
                        val autoGroup = com.example.meshtalk.database.entity.GroupEntity(
                            groupId = meshMessage.targetGroupId,
                            groupName = "Group ${meshMessage.targetGroupId.take(6)}",
                            description = "",
                            createdBy = meshMessage.sourceDeviceId,
                            createdAt = meshMessage.timestamp,
                            groupType = if (isBroadcast) "BROADCAST" else "CHAT",
                            isActive = isBroadcast, // Broadcast channels pop up, private groups stay hidden until joined by code
                            lastMessageAt = meshMessage.timestamp,
                            unreadCount = 0,
                            joinCode = meshMessage.targetGroupId,
                            secretKey = null
                        )
                        groupDao.upsertGroup(autoGroup)
                    }

                    val entity = MessageEntity(
                        messageId = meshMessage.messageId,
                        groupId = meshMessage.targetGroupId,
                        senderId = meshMessage.sourceDeviceId,
                        senderDisplayName = meshMessage.sourceDisplayName,
                        senderFingerprint = senderFingerprint,
                        isVerified = isSignatureValid,
                        content = meshMessage.payload,
                        timestamp = meshMessage.timestamp,
                        receivedAt = System.currentTimeMillis(),
                        hopCount = meshMessage.hopCount,
                        ttl = meshMessage.ttl,
                        status = "DELIVERED",
                        isFromMe = false,
                        messageType = meshMessage.messageType
                    )
                    messageDao.upsertMessage(entity)
                    groupDao.updateLastMessage(meshMessage.targetGroupId, meshMessage.timestamp)

                    messageRouter.prepareForRelay(meshMessage)?.let { relayMsg ->
                        serviceScope.launch {
                            messageRouter.applyRelayJitter()
                            relayToAllExcept(relayMsg, fromEndpoint)
                        }
                        relayQueueDao.enqueue(
                            RelayQueueEntity(
                                messageId = relayMsg.messageId,
                                serializedPayload = relayMsg.toBytes(),
                                targetGroupId = relayMsg.targetGroupId,
                                originDeviceId = relayMsg.sourceDeviceId,
                                remainingTtl = relayMsg.ttl,
                                addedAt = System.currentTimeMillis(),
                                relayedTo = fromEndpoint
                            )
                        )
                    }
                }
                RouteDecision.DROP -> { }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process payload", e)
        }
    }

    private fun relayToAllExcept(message: MeshMessage, excludeEndpoint: String) {
        val payload = Payload.fromBytes(message.toBytes())
        activeConnections.keys
            .filter { it != excludeEndpoint }
            .forEach { endpointId ->
                try {
                    connectionsClient.sendPayload(endpointId, payload)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to relay to $endpointId", e)
                }
            }
    }

    private suspend fun syncPendingMessages(newEndpointId: String) {
        // 1. Sync pending relays
        val pending = relayQueueDao.getPendingRelays()
        pending.forEach { relay ->
            if (!relay.relayedTo.contains(newEndpointId)) {
                try {
                    val payload = Payload.fromBytes(relay.serializedPayload)
                    connectionsClient.sendPayload(newEndpointId, payload)
                    relayQueueDao.markRelayed(
                        relay.messageId,
                        "${relay.relayedTo},$newEndpointId"
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to sync relay to $newEndpointId", e)
                }
            }
        }
    }

    private suspend fun flushRelayQueue() {
        val cutoff = System.currentTimeMillis() - (MeshConfig.RELAY_QUEUE_EXPIRY_HOURS * 3600 * 1000)
        relayQueueDao.purgeStale(cutoff)
    }

    fun sendMessage(groupId: String, content: String, messageType: String = "TEXT") {
        serviceScope.launch {
            val group = groupDao.getGroupOnce(groupId)
            val secretKey = group?.secretKey

            val finalPayload = if (!secretKey.isNullOrBlank()) {
                val derivedKey = cryptoManager.deriveKey(secretKey)
                "ENC:" + cryptoManager.encryptWithKey(content, derivedKey)
            } else {
                content
            }

            val messageId = UUID.randomUUID().toString()
            val timestamp = System.currentTimeMillis()

            val unsignedMsg = MeshMessage(
                messageId = messageId,
                sourceDeviceId = deviceIdentity.deviceId,
                sourceDisplayName = deviceIdentity.displayName,
                targetGroupId = groupId,
                payload = finalPayload,
                timestamp = timestamp,
                hopCount = 0,
                ttl = MeshConfig.DEFAULT_TTL,
                messageType = messageType,
                previousHopId = deviceIdentity.deviceId,
                senderPublicKey = deviceIdentity.publicKeyBase64
            )

            // Digitally Sign the Message with sender's Private Key
            val signature = cryptoManager.signData(
                unsignedMsg.getSignableData(),
                deviceIdentity.privateKey
            )

            val signedMeshMessage = unsignedMsg.copy(signature = signature)

            messageRouter.markAsSeen(messageId)

            val hasPeers = activeConnections.isNotEmpty()
            val entity = MessageEntity(
                messageId = messageId,
                groupId = groupId,
                senderId = deviceIdentity.deviceId,
                senderDisplayName = deviceIdentity.displayName,
                senderFingerprint = deviceIdentity.fingerprint,
                isVerified = true,
                content = finalPayload,
                timestamp = timestamp,
                receivedAt = timestamp,
                hopCount = 0,
                ttl = MeshConfig.DEFAULT_TTL,
                status = if (hasPeers) "SENT" else "PENDING",
                isFromMe = true,
                messageType = messageType
            )
            messageDao.upsertMessage(entity)
            groupDao.updateLastMessage(groupId, timestamp)

            val payloadBytes = signedMeshMessage.toBytes()
            val payload = Payload.fromBytes(payloadBytes)
            
            // Broadcast to active peers
            activeConnections.keys.forEach { endpointId ->
                try {
                    connectionsClient.sendPayload(endpointId, payload)
                    Log.d(TAG, "Sent message $messageId to $endpointId")
                } catch (e: Exception) {
                    Log.w(TAG, "Send failed to $endpointId", e)
                }
            }

            // Always enqueue in relay queue so it auto-syncs when out-of-range nodes connect later
            relayQueueDao.enqueue(
                RelayQueueEntity(
                    messageId = messageId,
                    serializedPayload = payloadBytes,
                    targetGroupId = groupId,
                    originDeviceId = deviceIdentity.deviceId,
                    remainingTtl = signedMeshMessage.ttl,
                    addedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "MeshTalk Mesh Network",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val peerCount = activeConnections.size
        val statusText = if (peerCount > 0) {
            "Connected to $peerCount peer${if (peerCount > 1) "s" else ""}"
        } else {
            "Scanning for nearby devices..."
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("MeshTalk Active")
            .setContentText(statusText)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, createNotification())
    }

    override fun onDestroy() {
        try {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
            connectionsClient.stopAllEndpoints()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping connections", e)
        }
        serviceScope.cancel()
        _meshStatus.value = MeshStatus.DISCONNECTED
        super.onDestroy()
    }

    override fun onBind(intent: Intent): IBinder = MeshBinder()

    inner class MeshBinder : Binder() {
        fun getService(): MeshService = this@MeshService
    }

    companion object {
        private const val TAG = "MeshService"
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID = "mesh_network_channel"

        fun startService(context: Context) {
            val intent = Intent(context, MeshService::class.java)
            context.startForegroundService(intent)
        }
    }
}

enum class MeshStatus {
    ACTIVE,
    SCANNING,
    DISCONNECTED
}
