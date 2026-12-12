package com.example.meshtalk.di

import android.content.Context
import androidx.room.Room
import com.example.meshtalk.database.MeshTalkDatabase
import com.example.meshtalk.database.dao.GroupDao
import com.example.meshtalk.database.dao.MessageDao
import com.example.meshtalk.database.dao.PeerDao
import com.example.meshtalk.database.dao.RelayQueueDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MeshTalkDatabase =
        Room.databaseBuilder(context, MeshTalkDatabase::class.java, "meshtalk.db")
            .fallbackToDestructiveMigration(true)
            .build()

    @Provides
    fun provideMessageDao(db: MeshTalkDatabase): MessageDao = db.messageDao()

    @Provides
    fun provideGroupDao(db: MeshTalkDatabase): GroupDao = db.groupDao()

    @Provides
    fun providePeerDao(db: MeshTalkDatabase): PeerDao = db.peerDao()

    @Provides
    fun provideRelayQueueDao(db: MeshTalkDatabase): RelayQueueDao = db.relayQueueDao()
}
