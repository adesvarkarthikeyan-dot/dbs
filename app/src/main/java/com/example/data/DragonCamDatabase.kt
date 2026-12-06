package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MediaEntity::class, EffectPresetEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class DragonCamDatabase : RoomDatabase() {
    abstract fun dragonCamDao(): DragonCamDao

    companion object {
        @Volatile
        private var instance: DragonCamDatabase? = null

        fun getInstance(context: Context): DragonCamDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DragonCamDatabase::class.java,
                    "dragon_cam_db",
                ).build().also { instance = it }
            }
        }
    }
}
