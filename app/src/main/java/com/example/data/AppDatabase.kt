package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [CallRecordingEntity::class, ExcludedContactEntity::class],
  version = 2,
  exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun callRecordingDao(): CallRecordingDao
  abstract fun excludedContactDao(): ExcludedContactDao

  companion object {
    @Volatile
    private var INSTANCE: AppDatabase? = null

    private val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `excluded_contacts` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `displayName` TEXT NOT NULL,
              `phoneNumber` TEXT NOT NULL,
              `normalizedDigits` TEXT NOT NULL,
              `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    fun getInstance(context: Context): AppDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          AppDatabase::class.java,
          "call_recorder_db",
        )
          .addMigrations(MIGRATION_1_2)
          .fallbackToDestructiveMigration(true)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
