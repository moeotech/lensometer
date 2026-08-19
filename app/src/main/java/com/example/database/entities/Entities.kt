package com.example.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "measurements")
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val eye: String, // RIGHT, LEFT, BOTH
    val lensType: String,
    val sphere: Double?,
    val cylinder: Double?,
    val axis: Double?,
    val add: Double?,
    val prismHorizontal: Double?,
    val prismVertical: Double?,
    val opticalCenterX: Double?,
    val opticalCenterY: Double?,
    val confidence: Double,
    val sphConfidence: Double,
    val cylConfidence: Double,
    val axisConfidence: Double,
    val prismConfidence: Double,
    val centerConfidence: Double,
    val calibrationVersion: String,
    val deviceModel: String,
    val status: String, // COMPLETED, UNCERTAIN, REJECTED
    val notes: String = "",
    val isTestRecord: Boolean = false
)

@Entity(tableName = "calibrations")
data class CalibrationEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val deviceModel: String,
    val cameraId: String,
    val intrinsicMatrixJson: String,
    val distortionCoefficientsJson: String,
    val focalLength: Double,
    val attachmentDistance: Double,
    val referenceDistance: Double,
    val scaleFactor: Double,
    val errorPixels: Double,
    val qualityScore: Double,
    val version: String,
    val isActive: Boolean
)

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val id: String,
    val deviceModel: String,
    val rawSupported: Boolean,
    val manualFocusSupported: Boolean,
    val manualExposureSupported: Boolean,
    val maxResolution: String,
    val sensorWidth: Double,
    val sensorHeight: Double,
    val deviceScore: Int
)

@Entity(tableName = "test_lenses")
data class TestLensEntity(
    @PrimaryKey val id: String,
    val name: String,
    val expectedSph: Double,
    val expectedCyl: Double,
    val expectedAxis: Double,
    val expectedAdd: Double,
    val expectedPrismH: Double,
    val expectedPrismV: Double
)

@Entity(tableName = "measurement_frames")
data class MeasurementFrameEntity(
    @PrimaryKey val id: String,
    val measurementId: String,
    val frameType: String, // REFERENCE, LENS, CALIBRATION
    val timestamp: Long,
    val imagePath: String,
    val sharpness: Double,
    val exposure: Double,
    val contrast: Double,
    val reflection: Double,
    val alignmentScore: Double
)
