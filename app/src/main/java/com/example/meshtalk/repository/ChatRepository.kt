package com.example.meshtalk.repository

import com.example.meshtalk.crypto.CryptoManager
import com.example.meshtalk.crypto.DecryptionResult
import com.example.meshtalk.database.dao.GroupDao
import com.example.meshtalk.database.dao.MessageDao
import com.example.meshtalk.database.dao.PeerDao
import com.example.meshtalk.database.entity.GroupEntity
import com.example.meshtalk.database.entity.MessageEntity
import com.example.meshtalk.database.entity.PeerEntity
import com.example.meshtalk.mesh.DeviceIdentity
import com.example.meshtalk.mesh.MeshConfig
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepository @Inject constructor(
    private val messageDao: MessageDao,
    private val groupDao: GroupDao,
    private val peerDao: PeerDao,
    private val deviceIdentity: DeviceIdentity,
    private val cryptoManager: CryptoManager
) {
    fun getMessagesForGroup(groupId: String): Flow<List<MessageEntity>> =
        messageDao.getMessagesForGroup(groupId)

    fun getActiveGroups(): Flow<List<GroupEntity>> =
        groupDao.getActiveGroups()

    fun getGroup(groupId: String): Flow<GroupEntity?> =
        groupDao.getGroup(groupId)

    suspend fun getGroupOnce(groupId: String): GroupEntity? =
        groupDao.getGroupOnce(groupId)

    suspend fun createGroup(
        name: String,
        description: String,
        type: String,
        secretKey: String? = null
    ): GroupEntity {
        val joinCode = generateJoinCode()
        val group = GroupEntity(
            groupId = joinCode,  // Use joinCode as groupId for consistent mesh routing
            groupName = name,
            description = description,
            createdBy = deviceIdentity.deviceId,
            createdAt = System.currentTimeMillis(),
            groupType = type,
            isActive = true,
            lastMessageAt = System.currentTimeMillis(),
            unreadCount = 0,
            joinCode = joinCode,
            secretKey = secretKey?.ifBlank { null }
        )
        groupDao.upsertGroup(group)
        return group
    }

    suspend fun joinGroupByCode(joinCode: String, secretKey: String? = null): GroupEntity? {
        return groupDao.getGroupByJoinCode(joinCode)?.let { group ->
            val updated = group.copy(
                isActive = true,
                secretKey = secretKey?.ifBlank { group.secretKey }
            )
            groupDao.upsertGroup(updated)
            updated
        }
    }

    suspend fun joinGroupDirect(
        groupId: String,
        groupName: String,
        joinCode: String,
        secretKey: String? = null
    ): GroupEntity {
        val existing = groupDao.getGroupOnce(groupId)
        if (existing != null) {
            val updated = existing.copy(
                isActive = true,
                secretKey = secretKey?.ifBlank { existing.secretKey }
            )
            groupDao.upsertGroup(updated)
            return updated
        }

        val group = GroupEntity(
            groupId = groupId,
            groupName = groupName,
            description = "",
            createdBy = "",
            createdAt = System.currentTimeMillis(),
            groupType = "CHAT",
            isActive = true,
            lastMessageAt = System.currentTimeMillis(),
            unreadCount = 0,
            joinCode = joinCode,
            secretKey = secretKey?.ifBlank { null }
        )
        groupDao.upsertGroup(group)
        return group
    }

    suspend fun updateGroupSecretKey(groupId: String, secretKey: String) {
        val existing = groupDao.getGroupOnce(groupId) ?: return
        groupDao.upsertGroup(existing.copy(secretKey = secretKey.ifBlank { null }))
    }

    fun encryptPayload(content: String, secretKey: String?): String {
        if (secretKey.isNullOrBlank()) return content
        val key = cryptoManager.deriveKey(secretKey)
        return "ENC:" + cryptoManager.encryptWithKey(content, key)
    }

    fun decryptPayload(rawPayload: String, secretKey: String?): String {
        if (!rawPayload.startsWith("ENC:")) return rawPayload
        val encryptedPart = rawPayload.removePrefix("ENC:")

        if (secretKey.isNullOrBlank()) {
            return "🔒 Encrypted Message (Secret key required)"
        }

        val key = cryptoManager.deriveKey(secretKey)
        return when (val result = cryptoManager.decryptWithKey(encryptedPart, key)) {
            is DecryptionResult.Success -> result.plaintext
            is DecryptionResult.Failed -> "🔒 Encrypted Message (Key mismatch)"
        }
    }

    suspend fun markGroupRead(groupId: String) {
        groupDao.clearUnreadCount(groupId)
    }

    fun getConnectedPeers(): Flow<List<PeerEntity>> =
        peerDao.getConnectedPeers()

    fun getAllPeers(): Flow<List<PeerEntity>> =
        peerDao.getAllPeers()

    fun getDeviceId(): String = deviceIdentity.deviceId

    fun getFingerprint(): String = deviceIdentity.fingerprint

    fun getDisplayName(): String = deviceIdentity.displayName

    fun setDisplayName(name: String) {
        deviceIdentity.displayName = name
    }

    private fun generateJoinCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..MeshConfig.JOIN_CODE_LENGTH)
            .map { chars.random() }
            .joinToString("")
    }
}
