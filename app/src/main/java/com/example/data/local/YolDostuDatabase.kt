package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TripEntity::class,
        TrackPointEntity::class,
        MaintenanceReminderEntity::class,
        FuelLogEntity::class,
        RoutePinEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class YolDostuDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun garageDao(): GarageDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `maintenance_reminders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `dueDateMillis` INTEGER,
                        `dueOdometerKm` INTEGER,
                        `notes` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `fuel_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `fuelType` TEXT NOT NULL,
                        `litersOrKwh` REAL NOT NULL,
                        `totalCost` REAL NOT NULL,
                        `odometerKm` INTEGER,
                        `stationName` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `route_pins` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `tripId` INTEGER,
                        `latitude` REAL NOT NULL,
                        `longitude` REAL NOT NULL,
                        `label` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_route_pins_tripId` ON `route_pins` (`tripId`)")
            }
        }

        fun getInstance(context: Context): YolDostuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YolDostuDatabase::class.java,
                    "yoldostu_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
