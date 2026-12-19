package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ForwardingRuleEntity::class,
        RecipientEntity::class,
        ForwardLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class RelayDatabase : RoomDatabase() {
    abstract fun ruleDao(): ForwardingRuleDao
    abstract fun recipientDao(): RecipientDao
    abstract fun logDao(): ForwardLogDao

    companion object {
        @Volatile
        private var INSTANCE: RelayDatabase? = null

        fun getInstance(context: Context): RelayDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RelayDatabase::class.java,
                    "relaysms.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
