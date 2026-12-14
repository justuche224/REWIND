package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConversationEntity::class,
        MessageEntity::class,
        MessageRevisionEntity::class,
        MediaAssetEntity::class,
        MonitoredAppEntity::class,
        WatchedFolderEntity::class,
        DismissedMediaEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class EchoVaultDatabase : RoomDatabase() {
    abstract fun dao(): EchoVaultDao

    companion object {
        const val DATABASE_NAME = "echovault.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `dismissed_media` (
                        `originUri` TEXT NOT NULL,
                        `dismissedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`originUri`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: EchoVaultDatabase? = null

        fun getInstance(context: Context): EchoVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EchoVaultDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
