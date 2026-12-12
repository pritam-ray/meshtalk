package com.example.meshtalk.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.example.meshtalk.database.entity.PeerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PeerDao {
    @Query("SELECT * FROM peers WHERE isConnected = 1 ORDER BY lastSeen DESC")
    fun getConnectedPeers(): Flow<List<PeerEntity>>

    @Query("SELECT * FROM peers ORDER BY lastSeen DESC")
    fun getAllPeers(): Flow<List<PeerEntity>>

    @Upsert
    suspend fun upsertPeer(peer: PeerEntity)

    @Query("UPDATE peers SET isConnected = :isConnected, lastSeen = :lastSeen WHERE endpointId = :endpointId")
    suspend fun updateConnectionStatus(endpointId: String, isConnected: Boolean, lastSeen: Long)

    @Query("UPDATE peers SET isConnected = 0")
    suspend fun disconnectAll()

    @Query("SELECT * FROM peers WHERE endpointId = :endpointId")
    suspend fun getPeerByEndpoint(endpointId: String): PeerEntity?
}
