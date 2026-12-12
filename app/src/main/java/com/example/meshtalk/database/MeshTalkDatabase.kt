package com.example.meshtalk.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.meshtalk.database.dao.GroupDao
import com.example.meshtalk.database.dao.MessageDao
import com.example.meshtalk.database.dao.PeerDao
import com.example.meshtalk.database.dao.RelayQueueDao
import com.example.meshtalk.database.entity.GroupEntity
import com.example.meshtalk.database.entity.MessageEntity
import com.example.meshtalk.database.entity.PeerEntity
import com.example.meshtalk.database.entity.RelayQueueEntity

@Database(
    entities = [
        MessageEntity::class,
        GroupEntity::class,
        PeerEntity::class,
        RelayQueueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MeshTalkDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun groupDao(): GroupDao
    abstract fun peerDao(): PeerDao
    abstract fun relayQueueDao(): RelayQueueDao
}
