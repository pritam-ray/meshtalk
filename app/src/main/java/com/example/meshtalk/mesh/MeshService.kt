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
import android.os.Build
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
import com.example.meshtalk.database.entity.GroupEntity
import com.example.meshtalk.database.entity.MessageEntity
import com.example.meshtalk.database.entity.PeerEntity
import com.example.meshtalk.database.entity.RelayQueueEntity
import com.example.meshtalk.mesh.protocol.MeshMessage
import com.example.meshtalk.mesh.routing.MessageRouter
import com.example.meshtalk.mesh.routing.RouteDecision
import com.example.meshtalk.repository.ChatRepository
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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
    @Inject lateinit var chatRepository: ChatRepository
    @Inject lateinit var deviceIdentity: DeviceIdentity
    @Inject lateinit var cryptoManager: CryptoManager

    private lateinit var connectionsClient: ConnectionsClient
    private val activeConnections = ConcurrentHashMap.newKeySet<String>()
    private val pendingConnections = ConcurrentHashMap<String, Long>()
    private val pendingPayloadMessageIds = ConcurrentHashMap<Long, String>()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var isAdvertising = false
    @Volatile private var isDiscovering = false
    @Volatile private var isForegroundStarted = false

    private val _meshStatus = MutableStateFlow(MeshStatus.DISCONNECTED)
    val meshStatus: StateFlow<MeshStatus> = _meshStatus.asStateFlow()

    private val _sendError = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val sendError: SharedFlow<String> = _sendError.asSharedFlow()

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            if (activeConnections.size >= MeshConfig.MAX_CONCURRENT_CONNECTIONS) {
                connectionsClient.rejectConnection(endpointId)
                pendingConnections.remove(endpointId)
                return
            }
            pendingConnections.putIfAbsent(endpointId, System.currentTimeMillis())
            connectionsClient.acceptConnection(endpointId, payloadCallback)
                .addOnFailureListener {
                    pendingConnections.remove(endpointId)
                }
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            pendingConnections.remove(endpointId)
            if (result.status.isSuccess) {
                activeConnections.add(endpointId)
                updateMeshStatus()
                updateNotification()

                serviceScope.launch {
                    // shortcut: Nearby Connections endpointId is ephemeral per session; exchange persistent deviceId in a peer handshake later.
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
            } else {
                Log.w(TAG, "Connection to $endpointId failed: ${result.status.statusCode}")
            }
        }

        override fun onDisconnected(endpointId: String) {
            activeConnections.remove(endpointId)
            pendingConnections.remove(endpointId)
            updateMeshStatus()
            updateNotification()

            serviceScope.launch {
                peerDao.updateConnectionStatus(endpointId, false, System.currentTimeMillis())
            }
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (activeConnections.contains(endpointId) || pendingConnections.containsKey(endpointId)) return
            if (activeConnections.size + pendingConnections.size >= MeshConfig.MAX_CONCURRENT_CONNECTIONS) return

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

        override fun onEndpointLost(endpointId: String) {
            pendingConnections.remove(endpointId)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            payload.asBytes()?.let { bytes ->
                serviceScope.launch { handleIncomingPayload(endpointId, bytes) }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            when (update.status) {
                PayloadTransferUpdate.Status.SUCCESS -> {
                    // shortcut: DELIVERED reflects transfer to >=1 direct peer; upgrade to E2E ACK if needed.
                    val msgId = pendingPayloadMessageIds.remove(update.payloadId) ?: return
                    serviceScope.launch { messageDao.updateOutgoingStatus(msgId, "DELIVERED") }
                }
                PayloadTransferUpdate.Status.FAILURE,
                PayloadTransferUpdate.Status.CANCELED -> {
                    pendingPayloadMessageIds.remove(update.payloadId)
                }
                else -> Unit
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        connectionsClient = Nearby.getConnectionsClient(this)
        createNotificationChannel()
        serviceScope.launch { peerDao.disconnectAll() }
        ensureForegroundAndStartMesh()

        serviceScope.launch {
            while (isActive) {
                delay(MeshConfig.SCAN_INTERVAL_MS)
                cleanStalePendingConnections()
                if (hasPermissions(this@MeshService) && activeConnections.isEmpty()) {
                    withContext(Dispatchers.Main) { ensureForegroundAndStartMesh(forceRestart = false) }
                }
                flushStaleData()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForegroundAndStartMesh()
        return START_STICKY
    }

    fun restartMesh() {
        ensureForegroundAndStartMesh(forceRestart = true)
    }

    private fun ensureForegroundAndStartMesh(forceRestart: Boolean = false) {
        if (!hasPermissions(this)) {
            Log.w(TAG, "Cannot start mesh: required permissions missing")
            _meshStatus.value = MeshStatus.DISCONNECTED
            return
        }
        if (!isForegroundStarted) {
            startForeground(NOTIFICATION_ID, createNotification())
            isForegroundStarted = true
        }
        startMeshInternal(forceRestart)
    }

    private fun startMeshInternal(forceRestart: Boolean) {
        try {
            val strategy = Strategy.P2P_CLUSTER
            if (forceRestart) {
                connectionsClient.stopAdvertising()
                connectionsClient.stopDiscovery()
                isAdvertising = false
                isDiscovering = false
            }

            if (!isAdvertising) {
                connectionsClient.startAdvertising(
                    deviceIdentity.displayName,
                    MeshConfig.SERVICE_ID,
                    connectionLifecycleCallback,
                    AdvertisingOptions.Builder().setStrategy(strategy).build()
                ).addOnSuccessListener {
                    isAdvertising = true
                    updateMeshStatus()
                }.addOnFailureListener { e ->
                    isAdvertising = (e as? ApiException)?.statusCode == ConnectionsStatusCodes.STATUS_ALREADY_ADVERTISING
                    updateMeshStatus()
                    if (!isAdvertising) Log.e(TAG, "Failed to start advertising", e)
                }
            }

            if (!isDiscovering) {
                connectionsClient.startDiscovery(
                    MeshConfig.SERVICE_ID,
                    endpointDiscoveryCallback,
                    DiscoveryOptions.Builder().setStrategy(strategy).build()
                ).addOnSuccessListener {
                    isDiscovering = true
                    updateMeshStatus()
                }.addOnFailureListener { e ->
                    isDiscovering = (e as? ApiException)?.statusCode == ConnectionsStatusCodes.STATUS_ALREADY_DISCOVERING
                    updateMeshStatus()
                    if (!isDiscovering) Log.e(TAG, "Failed to start discovery", e)
                }
            }
            updateMeshStatus()
        } catch (e: Exception) {
            Log.e(TAG, "Error starting mesh", e)
        }
    }

    private fun updateMeshStatus() {
        _meshStatus.value = when {
            activeConnections.isNotEmpty() -> MeshStatus.ACTIVE
            isAdvertising || isDiscovering -> MeshStatus.SCANNING
            else -> MeshStatus.DISCONNECTED
        }
    }

    private fun cleanStalePendingConnections() {
        val now = System.currentTimeMillis()
        val iterator = pendingConnections.entries.iterator()
        while (iterator.hasNext()) {
            val (endpointId, startedAt) = iterator.next()
            if (now - startedAt > 30_000L) {
                iterator.remove()
                connectionsClient.disconnectFromEndpoint(endpointId)
            }
        }
    }

    private suspend fun handleIncomingPayload(fromEndpoint: String, data: ByteArray) {
        try {
            val meshMessage = MeshMessage.fromBytesOrNull(data) ?: return
            if (messageRouter.processIncoming(meshMessage) != RouteDecision.DELIVER_AND_RELAY) return

            val isSignatureValid = meshMessage.senderPublicKey.isNotBlank() &&
                meshMessage.signature.isNotBlank() &&
                cryptoManager.verifySignature(
                    meshMessage.getSignableData(),
                    meshMessage.signature,
                    meshMessage.senderPublicKey
                )

            val senderFingerprint = if (meshMessage.senderPublicKey.isNotBlank()) {
                cryptoManager.getPublicKeyFingerprint(meshMessage.senderPublicKey)
            } else {
                "UNKNOWN"
            }

            val existingGroup = groupDao.getGroupOnce(meshMessage.targetGroupId)
                ?: groupDao.getGroupByJoinCode(meshMessage.targetGroupId)
            val targetGroupId = existingGroup?.groupId ?: meshMessage.targetGroupId

            if (existingGroup == null) {
                val isBroadcast = meshMessage.messageType == "ANNOUNCEMENT"
                groupDao.insertGroupIfAbsent(
                    GroupEntity(
                        groupId = targetGroupId,
                        groupName = "Group ${targetGroupId.take(6)}",
                        description = "",
                        createdBy = meshMessage.sourceDeviceId,
                        createdAt = meshMessage.timestamp,
                        groupType = if (isBroadcast) "BROADCAST" else "CHAT",
                        isActive = isBroadcast,
                        lastMessageAt = meshMessage.timestamp,
                        unreadCount = 0,
                        joinCode = targetGroupId,
                        secretKey = null
                    )
                )
            }

            val entity = MessageEntity(
                messageId = meshMessage.messageId,
                groupId = targetGroupId,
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

            val unreadDelta = if (chatRepository.activeGroupId == targetGroupId) 0 else 1
            groupDao.updateLastMessage(targetGroupId, meshMessage.timestamp, unreadDelta)

            messageRouter.prepareForRelay(meshMessage)?.let { relayMsg ->
                serviceScope.launch {
                    messageRouter.applyRelayJitter()
                    val relayBytes = relayMsg.toBytes()
                    val sentEndpoints = activeConnections.filter { endpointId ->
                        endpointId != fromEndpoint && sendBytesToEndpoint(endpointId, relayBytes)
                    }
                    val relayedTo = (sentEndpoints + fromEndpoint).distinct().joinToString(",")
                    relayQueueDao.enqueue(
                        RelayQueueEntity(
                            messageId = relayMsg.messageId,
                            serializedPayload = relayBytes,
                            targetGroupId = relayMsg.targetGroupId,
                            originDeviceId = relayMsg.sourceDeviceId,
                            remainingTtl = relayMsg.ttl,
                            addedAt = System.currentTimeMillis(),
                            relayedTo = relayedTo
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to process payload", e)
        }
    }

    private fun sendBytesToEndpoint(
        endpointId: String,
        bytes: ByteArray,
        trackMessageId: String? = null
    ): Boolean {
        return try {
            val payload = Payload.fromBytes(bytes)
            if (trackMessageId != null) {
                pendingPayloadMessageIds[payload.id] = trackMessageId
            }
            connectionsClient.sendPayload(endpointId, payload).addOnFailureListener {
                if (trackMessageId != null) pendingPayloadMessageIds.remove(payload.id)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "Send failed to $endpointId", e)
            false
        }
    }

    private suspend fun syncPendingMessages(newEndpointId: String) {
        val pending = relayQueueDao.getPendingRelays()
        val toSync = pending.filter { relay ->
            relay.relayedTo.split(',').none { it == newEndpointId }
        }
        if (toSync.isEmpty()) return

        messageRouter.applyRelayJitter()
        toSync.forEach { relay ->
            if (!activeConnections.contains(newEndpointId)) return
            val trackId = if (relay.originDeviceId == deviceIdentity.deviceId) relay.messageId else null
            if (sendBytesToEndpoint(newEndpointId, relay.serializedPayload, trackId)) {
                val updatedRelayedTo = if (relay.relayedTo.isBlank()) {
                    newEndpointId
                } else {
                    "${relay.relayedTo},$newEndpointId"
                }
                relayQueueDao.markRelayed(relay.messageId, updatedRelayedTo)
                if (trackId != null) {
                    messageDao.markPendingAsSent(trackId)
                }
            }
        }
    }

    private suspend fun flushStaleData() {
        val now = System.currentTimeMillis()
        relayQueueDao.purgeStale(now - MeshConfig.RELAY_QUEUE_EXPIRY_HOURS * 3_600_000L)
        messageDao.purgeOldMessages(now - MeshConfig.MESSAGE_EXPIRY_HOURS * 3_600_000L)
    }

    fun sendMessage(groupId: String, content: String, messageType: String = "TEXT") {
        serviceScope.launch {
            val secretKey = groupDao.getGroupOnce(groupId)?.secretKey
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
            val signature = cryptoManager.signData(unsignedMsg.getSignableData(), deviceIdentity.privateKey)
            val payloadBytes = unsignedMsg.copy(signature = signature).toBytes()

            if (payloadBytes.size > MeshConfig.MAX_PAYLOAD_SIZE_BYTES) {
                _sendError.tryEmit("Message too large for mesh (${payloadBytes.size} / ${MeshConfig.MAX_PAYLOAD_SIZE_BYTES} bytes)")
                return@launch
            }

            messageRouter.markAsSeen(messageId)

            val sentEndpoints = activeConnections.filter { endpointId ->
                sendBytesToEndpoint(endpointId, payloadBytes, messageId)
            }

            messageDao.upsertMessage(
                MessageEntity(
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
                    status = if (sentEndpoints.isNotEmpty()) "SENT" else "PENDING",
                    isFromMe = true,
                    messageType = messageType
                )
            )
            groupDao.updateLastMessage(groupId, timestamp, unreadDelta = 0)

            relayQueueDao.enqueue(
                RelayQueueEntity(
                    messageId = messageId,
                    serializedPayload = payloadBytes,
                    targetGroupId = groupId,
                    originDeviceId = deviceIdentity.deviceId,
                    remainingTtl = MeshConfig.DEFAULT_TTL,
                    addedAt = timestamp,
                    relayedTo = sentEndpoints.joinToString(",")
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
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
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
        if (!isForegroundStarted) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, createNotification())
    }

    override fun onDestroy() {
        try {
            connectionsClient.stopAdvertising()
            connectionsClient.stopDiscovery()
            connectionsClient.stopAllEndpoints()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping connections", e)
        }
        isAdvertising = false
        isDiscovering = false
        isForegroundStarted = false
        _meshStatus.value = MeshStatus.DISCONNECTED
        runBlocking(Dispatchers.IO) {
            withTimeoutOrNull(1_000L) { peerDao.disconnectAll() }
        }
        serviceScope.cancel()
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

        fun hasPermissions(context: Context): Boolean {
            val fineLocation = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val btGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            val nearbyWifiGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            return fineLocation && btGranted && nearbyWifiGranted
        }

        fun startService(context: Context) {
            if (!hasPermissions(context)) return
            context.startForegroundService(Intent(context, MeshService::class.java))
        }
    }
}

enum class MeshStatus {
    ACTIVE,
    SCANNING,
    DISCONNECTED
}
