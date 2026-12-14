package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE chat_sessions ADD COLUMN cloudId TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE chat_sessions SET cloudId = 'local_' || id WHERE cloudId = ''")
        db.execSQL("ALTER TABLE chat_messages ADD COLUMN cloudId TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE chat_messages SET cloudId = 'local_msg_' || id WHERE cloudId = ''")
        db.execSQL("ALTER TABLE chat_messages ADD COLUMN attachmentName TEXT")
        db.execSQL("ALTER TABLE chat_messages ADD COLUMN attachmentMimeType TEXT")
        db.execSQL("ALTER TABLE chat_messages ADD COLUMN groundingSourcesJson TEXT")
    }
}

@Database(
    entities = [
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        CustomThemeEntity::class,
        StitchBlueprintEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DevDatabase : RoomDatabase() {
    abstract fun chatDao(): ChatDao
    abstract fun customThemeDao(): CustomThemeDao
    abstract fun stitchBlueprintDao(): StitchBlueprintDao

    companion object {
        @Volatile
        private var INSTANCE: DevDatabase? = null

        fun getInstance(context: Context): DevDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DevDatabase::class.java,
                    "dev_hydrogen_stitch.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
