package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        CustomThemeEntity::class,
        StitchBlueprintEntity::class
    ],
    version = 1,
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
                ).build().also { INSTANCE = it }
            }
    }
}
