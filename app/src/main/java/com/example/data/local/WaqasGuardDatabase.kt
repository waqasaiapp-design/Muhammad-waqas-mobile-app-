package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [SecurityEventEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(SecurityConverters::class)
abstract class WaqasGuardDatabase : RoomDatabase() {

    abstract fun securityEventDao(): SecurityEventDao

    companion object {
        @Volatile
        private var INSTANCE: WaqasGuardDatabase? = null

        fun getInstance(context: Context): WaqasGuardDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WaqasGuardDatabase::class.java,
                    "waqas_phone_guard.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
