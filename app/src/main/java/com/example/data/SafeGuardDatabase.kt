package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        BlockRuleEntity::class,
        AppPolicyEntity::class,
        BlockLogEntity::class,
        DailyStatsEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class SafeGuardDatabase : RoomDatabase() {
    abstract fun dao(): SafeGuardDao

    companion object {
        @Volatile
        private var instance: SafeGuardDatabase? = null

        fun getInstance(context: Context): SafeGuardDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SafeGuardDatabase::class.java,
                    "safeguard_local.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
