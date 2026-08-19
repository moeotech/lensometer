package com.example.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.database.entities.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements ORDER BY timestamp DESC")
    fun getAllMeasurements(): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements WHERE id = :id")
    suspend fun getMeasurementById(id: String): MeasurementEntity?

    @Query("SELECT * FROM measurements WHERE isTestRecord = 1 ORDER BY timestamp DESC")
    fun getTestRecordings(): Flow<List<MeasurementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurement(measurement: MeasurementEntity)

    @Query("DELETE FROM measurements WHERE id = :id")
    suspend fun deleteMeasurement(id: String)

    @Query("DELETE FROM measurements")
    suspend fun deleteAll()
}

@Dao
interface CalibrationDao {
    @Query("SELECT * FROM calibrations WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveCalibration(): CalibrationEntity?

    @Query("SELECT * FROM calibrations ORDER BY timestamp DESC")
    fun getAllCalibrations(): Flow<List<CalibrationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalibration(calibration: CalibrationEntity)

    @Query("UPDATE calibrations SET isActive = 0")
    suspend fun deactivateAll()
}

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices WHERE deviceModel = :model LIMIT 1")
    suspend fun getDeviceByModel(model: String): DeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDevice(device: DeviceEntity)
}

@Dao
interface TestLensDao {
    @Query("SELECT * FROM test_lenses ORDER BY name ASC")
    fun getAllTestLenses(): Flow<List<TestLensEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTestLens(lens: TestLensEntity)

    @Query("DELETE FROM test_lenses WHERE id = :id")
    suspend fun deleteTestLens(id: String)
}

@Dao
interface MeasurementFrameDao {
    @Query("SELECT * FROM measurement_frames WHERE measurementId = :measurementId")
    suspend fun getFramesForMeasurement(measurementId: String): List<MeasurementFrameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFrame(frame: MeasurementFrameEntity)
}
