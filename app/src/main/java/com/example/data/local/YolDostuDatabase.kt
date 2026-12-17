package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TripEntity::class, TrackPointEntity::class],
    version = 1,
    exportSchema = false
)
abstract class YolDostuDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao

    companion object {
        @Volatile
        private var INSTANCE: YolDostuDatabase? = null

        fun getInstance(context: Context): YolDostuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    YolDostuDatabase::class.java,
                    "yoldostu_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
