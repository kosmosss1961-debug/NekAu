package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SavedMessageEntity::class, MessageEditHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class NekoAyuDatabase : RoomDatabase() {
    abstract fun ayuArchiveDao(): AyuArchiveDao

    companion object {
        @Volatile
        private var instance: NekoAyuDatabase? = null

        fun getInstance(context: Context): NekoAyuDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NekoAyuDatabase::class.java,
                    "nekoayu_archive.db"
                ).build().also { instance = it }
            }
        }
    }
}
