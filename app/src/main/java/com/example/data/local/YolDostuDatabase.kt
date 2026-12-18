package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [TripEntity::class, TrackPointEntity::class],
    version = 2,
    exportSchema = false
)
abstract class YolDostuDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao

    companion object {
        @Volatile
        private var INSTANCE: YolDostuDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN startAddress TEXT")
                db.execSQL("ALTER TABLE trips ADD COLUMN endAddress TEXT")
                db.execSQL("ALTER TABLE trips ADD COLUMN startLat REAL")
                db.execSQL("ALTER TABLE trips ADD COLUMN startLon REAL")
                db.execSQL("ALTER TABLE trips ADD COLUMN endLat REAL")
                db.execSQL("ALTER TABLE trips ADD COLUMN endLon REAL")
                db.execSQL("ALTER TABLE trips ADD COLUMN drivingScore INTEGER NOT NULL DEFAULT 100")
                db.execSQL("ALTER TABLE trips ADD COLUMN harshBrakingCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trips ADD COLUMN rapidAccelCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trips ADD COLUMN speedLimitExceedCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trips ADD COLUMN idleSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trips ADD COLUMN movingSeconds INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trips ADD COLUMN elevationGainMeters REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE trips ADD COLUMN estimatedFuelCost REAL NOT NULL DEFAULT 0.0")
            }
        }

        fun getInstance(context: Context): YolDostuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YolDostuDatabase::class.java,
                    "yoldostu_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
