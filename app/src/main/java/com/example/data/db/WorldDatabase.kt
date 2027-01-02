package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    WorldPlayerEntity::class,
    WorldCoachEntity::class,
    WorldMetaEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
abstract class WorldDatabase : RoomDatabase() {
  abstract fun worldPlayerDao(): WorldPlayerDao

  companion object {
    const val DB_NAME: String = "road_to_pro_world.db"

    val MIGRATION_1_2: Migration =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE world_players ADD COLUMN heightCm INTEGER NOT NULL DEFAULT 0")
        }
      }

    @Volatile private var instance: WorldDatabase? = null

    fun getInstance(context: Context): WorldDatabase =
      instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
              context.applicationContext,
              WorldDatabase::class.java,
              DB_NAME,
            )
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { instance = it }
        }
  }
}
