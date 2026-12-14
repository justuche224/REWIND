package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MessageRevisionEntity::class,
        MediaAssetEntity::class,
        MonitoredAppEntity::class,
        WatchedFolderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class EchoVaultDatabase : RoomDatabase() {
    abstract fun dao(): EchoVaultDao

    companion object {
        const val DATABASE_NAME = "echovault.db"

        @Volatile
        private var INSTANCE: EchoVaultDatabase? = null

        fun getInstance(context: Context): EchoVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EchoVaultDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
