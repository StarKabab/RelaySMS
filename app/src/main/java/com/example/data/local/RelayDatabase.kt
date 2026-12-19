package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ForwardingRuleEntity::class,
        EmailTemplateEntity::class,
        RecipientEntity::class,
        ForwardLogEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class RelayDatabase : RoomDatabase() {
    abstract fun ruleDao(): ForwardingRuleDao
    abstract fun templateDao(): EmailTemplateDao
    abstract fun recipientDao(): RecipientDao
    abstract fun logDao(): ForwardLogDao

    companion object {
        @Volatile
        private var INSTANCE: RelayDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE forwarding_rules ADD COLUMN bodyTemplate TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `email_templates` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `subjectTemplate` TEXT NOT NULL,
                        `bodyTemplate` TEXT NOT NULL,
                        `isDefault` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): RelayDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RelayDatabase::class.java,
                    "relaysms.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
