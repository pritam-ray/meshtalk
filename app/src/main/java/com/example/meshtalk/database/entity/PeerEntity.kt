package com.example.meshtalk.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "peers")
data class PeerEntity(
    @PrimaryKey
    val deviceId: String,
    val displayName: String,
    val endpointId: String?,
    val lastSeen: Long,
    val isConnected: Boolean,
    val signalStrength: Int?,
    val publicKey: String?
)
