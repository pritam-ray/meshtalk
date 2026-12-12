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
import java.security.SecureRandom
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
    private val joinCodeRandom = SecureRandom()

    @Volatile
    var activeGroupId: String? = null

    fun getMessagesForGroup(groupId: String): Flow<List<MessageEntity>> =
        messageDao.getMessagesForGroup(groupId)

    fun getActiveGroups(): Flow<List<GroupEntity>> =
        groupDao.getActiveGroups()

    fun getGroup(groupId: String): Flow<GroupEntity?> =
        groupDao.getGroup(groupId)

    suspend fun createGroup(
        name: String,
        description: String,
        type: String,
        secretKey: String? = null
    ): GroupEntity {
        val joinCode = generateUniqueJoinCode()
        val now = System.currentTimeMillis()
        val group = GroupEntity(
            groupId = joinCode,
            groupName = name.trim(),
            description = description.trim(),
            createdBy = deviceIdentity.deviceId,
            createdAt = now,
            groupType = type,
            isActive = true,
            lastMessageAt = now,
            unreadCount = 0,
            joinCode = joinCode,
            secretKey = secretKey?.trim()?.ifBlank { null }
        )
        groupDao.upsertGroup(group)
        return group
    }

    suspend fun joinGroup(joinCode: String, secretKey: String? = null): GroupEntity {
        val code = joinCode.trim().uppercase()
        val cleanKey = secretKey?.trim()?.ifBlank { null }
        val existing = groupDao.getGroupByJoinCode(code) ?: groupDao.getGroupOnce(code)
        if (existing != null) {
            val updated = existing.copy(
                isActive = true,
                secretKey = cleanKey ?: existing.secretKey
            )
            groupDao.upsertGroup(updated)
            return updated
        }

        val now = System.currentTimeMillis()
        val group = GroupEntity(
            groupId = code,
            groupName = "Group $code",
            description = "",
            createdBy = "",
            createdAt = now,
            groupType = "CHAT",
            isActive = true,
            lastMessageAt = now,
            unreadCount = 0,
            joinCode = code,
            secretKey = cleanKey
        )
        groupDao.upsertGroup(group)
        return group
    }

    suspend fun updateGroupSecretKey(groupId: String, secretKey: String) {
        val existing = groupDao.getGroupOnce(groupId) ?: return
        groupDao.upsertGroup(existing.copy(secretKey = secretKey.trim().ifBlank { null }))
    }

    fun decryptPayload(rawPayload: String, secretKey: String?): String {
        if (!rawPayload.startsWith("ENC:")) return rawPayload
        if (secretKey.isNullOrBlank()) return "🔒 Encrypted Message (Secret key required)"

        val encryptedPart = rawPayload.removePrefix("ENC:")
        val key = cryptoManager.deriveKey(secretKey)
        return when (val result = cryptoManager.decryptWithKey(encryptedPart, key)) {
            is DecryptionResult.Success -> result.plaintext
            is DecryptionResult.Failed -> "🔒 Encrypted Message (Key mismatch)"
        }
    }

    suspend fun markGroupRead(groupId: String) {
        groupDao.clearUnreadCount(groupId)
    }

    fun getConnectedPeers(): Flow<List<PeerEntity>> = peerDao.getConnectedPeers()

    fun getAllPeers(): Flow<List<PeerEntity>> = peerDao.getAllPeers()

    fun getDeviceId(): String = deviceIdentity.deviceId

    fun getFingerprint(): String = deviceIdentity.fingerprint

    fun getDisplayName(): String = deviceIdentity.displayName

    fun setDisplayName(name: String) {
        deviceIdentity.displayName = name
    }

    private suspend fun generateUniqueJoinCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(10) {
            val code = buildString(MeshConfig.JOIN_CODE_LENGTH) {
                repeat(MeshConfig.JOIN_CODE_LENGTH) {
                    append(chars[joinCodeRandom.nextInt(chars.length)])
                }
            }
            if (groupDao.getGroupOnce(code) == null) return code
        }
        return buildString(MeshConfig.JOIN_CODE_LENGTH) {
            repeat(MeshConfig.JOIN_CODE_LENGTH) { append(chars[joinCodeRandom.nextInt(chars.length)]) }
        }
    }
}
