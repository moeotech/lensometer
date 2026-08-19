package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.database.dao.*
import com.example.database.entities.*

@Database(
    entities = [
        MeasurementEntity::class,
        CalibrationEntity::class,
        DeviceEntity::class,
        TestLensEntity::class,
        MeasurementFrameEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LensMeasureDatabase : RoomDatabase() {
    abstract fun measurementDao(): MeasurementDao
    abstract fun calibrationDao(): CalibrationDao
    abstract fun deviceDao(): DeviceDao
    abstract fun testLensDao(): TestLensDao
    abstract fun measurementFrameDao(): MeasurementFrameDao

    companion object {
        @Volatile
        private var INSTANCE: LensMeasureDatabase? = null

        fun getInstance(context: Context): LensMeasureDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LensMeasureDatabase::class.java,
                    "lens_measure_db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
