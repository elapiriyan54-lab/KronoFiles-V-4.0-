package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FileIndexEntity::class,
        TrashEntryEntity::class,
        ExportJobEntity::class,
        SyncQueueEntity::class,
        AudioPlaylistEntity::class,
        AudioQueueTrackEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class KronoDatabase : RoomDatabase() {
    abstract fun fileIndexDao(): FileIndexDao
    abstract fun trashDao(): TrashDao
    abstract fun exportJobDao(): ExportJobDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun audioDao(): AudioDao

    companion object {
        @Volatile
        private var INSTANCE: KronoDatabase? = null

        fun getInstance(context: Context): KronoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KronoDatabase::class.java,
                    "kronofiles_v4.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
