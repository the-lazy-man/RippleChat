package com.example.ripplechat.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.ripplechat.core.data.local.MessageDao
import com.example.ripplechat.core.data.local.MessageEntity
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [MessageEntity::class], version = 2)
abstract class AppDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
}

// 2. DEFINE MIGRATION OBJECT
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        // Add the new columns to the existing 'messages' table
        database.execSQL("ALTER TABLE messages ADD COLUMN edited INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE messages ADD COLUMN mediaUrl TEXT")
        database.execSQL("ALTER TABLE messages ADD COLUMN isMedia INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE messages ADD COLUMN mediaType TEXT")
    }
}
