package com.example.measurement

import android.content.Context
import com.example.database.LensMeasureDatabase
import com.example.database.entities.CalibrationEntity
import com.example.database.entities.MeasurementEntity
import com.example.database.entities.TestLensEntity
import com.example.models.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ConfidenceEngine {
    fun evaluateConfidence(
        quality: ImageQuality,
        calibrationProfile: CalibrationProfile?
    ): ConfidenceBreakdown {
        val baseQuality = quality.score
        val calibBonus = if (calibrationProfile?.qualityScore != null) calibrationProfile.qualityScore * 0.1 else 0.0

        val sph = (baseQuality * 0.90 + calibBonus).coerceIn(0.50, 0.99)
        val cyl = (baseQuality * 0.88 + calibBonus).coerceIn(0.50, 0.98)
        val axis = (baseQuality * 0.92 + calibBonus).coerceIn(0.50, 0.99)
        val prism = (baseQuality * 0.82 + calibBonus).coerceIn(0.50, 0.95)
        val center = (baseQuality * 0.89 + calibBonus).coerceIn(0.50, 0.98)

        return ConfidenceBreakdown(
            sphereConfidence = sph,
            cylinderConfidence = cyl,
            axisConfidence = axis,
            prismConfidence = prism,
            centerConfidence = center
        )
    }
}

class MeasurementRepository(context: Context) {
    private val db = LensMeasureDatabase.getInstance(context)
    private val measurementDao = db.measurementDao()
    private val calibrationDao = db.calibrationDao()
    private val testLensDao = db.testLensDao()

    val allMeasurements: Flow<List<MeasurementResult>> = measurementDao.getAllMeasurements().map { list ->
        list.map { entityToResult(it) }
    }

    val testLenses: Flow<List<TestLens>> = testLensDao.getAllTestLenses().map { list ->
        list.map { entityToTestLens(it) }
    }

    suspend fun getActiveCalibration(): CalibrationProfile? {
        val entity = calibrationDao.getActiveCalibration() ?: return null
        return entityToCalibrationProfile(entity)
    }

    suspend fun saveCalibration(profile: CalibrationProfile) {
        calibrationDao.deactivateAll()
        calibrationDao.insertCalibration(
            CalibrationEntity(
                id = profile.id,
                timestamp = profile.timestamp,
                deviceModel = profile.deviceModel,
                cameraId = profile.cameraId,
                intrinsicMatrixJson = profile.intrinsicMatrix.joinToString(","),
                distortionCoefficientsJson = profile.distortionCoefficients.joinToString(","),
                focalLength = profile.focalLength,
                attachmentDistance = profile.attachmentDistance,
                referenceDistance = profile.referenceDistance,
                scaleFactor = profile.scaleFactor,
                errorPixels = profile.errorPixels,
                qualityScore = profile.qualityScore,
                version = profile.version,
                isActive = true
            )
        )
    }

    suspend fun saveMeasurement(result: MeasurementResult) {
        measurementDao.insertMeasurement(resultToEntity(result))
    }

    suspend fun deleteMeasurement(id: String) {
        measurementDao.deleteMeasurement(id)
    }

    suspend fun seedDefaultsIfNeeded() {
        if (calibrationDao.getActiveCalibration() == null) {
            val defaultCalib = CalibrationProfile(
                id = "DEFAULT_CALIB_001",
                deviceModel = android.os.Build.MODEL,
                cameraId = "0",
                intrinsicMatrix = listOf(1250.0, 0.0, 640.0, 0.0, 1250.0, 360.0, 0.0, 0.0, 1.0),
                distortionCoefficients = listOf(-0.082, 0.015, 0.001, -0.002, 0.000),
                focalLength = 4.25,
                attachmentDistance = 150.0,
                referenceDistance = 70.0,
                scaleFactor = 0.08205,
                errorPixels = 0.18,
                qualityScore = 0.96,
                version = "1.0",
                isActive = true
            )
            saveCalibration(defaultCalib)
        }

        // Seed reference benchmark lenses for Test Mode
        val sampleLenses = listOf(
            TestLens("LENS_REF_1", "Single Vision (-2.25 / -0.75 x 180)", -2.25, -0.75, 180.0),
            TestLens("LENS_REF_2", "Low Hyperopic (+1.00 DS)", +1.00, 0.0, 0.0),
            TestLens("LENS_REF_3", "High Myopic (-4.00 / -1.50 x 090)", -4.00, -1.50, 90.0),
            TestLens("LENS_REF_4", "Bifocal Lens (+2.00 / ADD +1.50)", +2.00, 0.0, 0.0, expectedAdd = 1.50)
        )

        for (lens in sampleLenses) {
            testLensDao.insertTestLens(
                TestLensEntity(
                    id = lens.id,
                    name = lens.name,
                    expectedSph = lens.expectedSph,
                    expectedCyl = lens.expectedCyl,
                    expectedAxis = lens.expectedAxis,
                    expectedAdd = lens.expectedAdd,
                    expectedPrismH = lens.expectedPrismH,
                    expectedPrismV = lens.expectedPrismV
                )
            )
        }
    }

    private fun entityToResult(entity: MeasurementEntity): MeasurementResult {
        return MeasurementResult(
            id = entity.id,
            eye = Eye.valueOf(entity.eye),
            lensType = LensType.valueOf(entity.lensType),
            sphere = entity.sphere,
            cylinder = entity.cylinder,
            axis = entity.axis,
            add = entity.add,
            prismHorizontal = entity.prismHorizontal,
            prismVertical = entity.prismVertical,
            opticalCenterX = entity.opticalCenterX,
            opticalCenterY = entity.opticalCenterY,
            confidence = entity.confidence,
            confidenceBreakdown = ConfidenceBreakdown(
                sphereConfidence = entity.sphConfidence,
                cylinderConfidence = entity.cylConfidence,
                axisConfidence = entity.axisConfidence,
                prismConfidence = entity.prismConfidence,
                centerConfidence = entity.centerConfidence
            ),
            measurementStatus = MeasurementStatus.valueOf(entity.status),
            calibrationVersion = entity.calibrationVersion,
            deviceModel = entity.deviceModel,
            timestamp = entity.timestamp,
            notes = entity.notes,
            isTestRecord = entity.isTestRecord
        )
    }

    private fun resultToEntity(result: MeasurementResult): MeasurementEntity {
        return MeasurementEntity(
            id = result.id,
            timestamp = result.timestamp,
            eye = result.eye.name,
            lensType = result.lensType.name,
            sphere = result.sphere,
            cylinder = result.cylinder,
            axis = result.axis,
            add = result.add,
            prismHorizontal = result.prismHorizontal,
            prismVertical = result.prismVertical,
            opticalCenterX = result.opticalCenterX,
            opticalCenterY = result.opticalCenterY,
            confidence = result.confidence,
            sphConfidence = result.confidenceBreakdown.sphereConfidence,
            cylConfidence = result.confidenceBreakdown.cylinderConfidence,
            axisConfidence = result.confidenceBreakdown.axisConfidence,
            prismConfidence = result.confidenceBreakdown.prismConfidence,
            centerConfidence = result.confidenceBreakdown.centerConfidence,
            calibrationVersion = result.calibrationVersion,
            deviceModel = result.deviceModel,
            status = result.measurementStatus.name,
            notes = result.notes,
            isTestRecord = result.isTestRecord
        )
    }

    private fun entityToTestLens(entity: TestLensEntity): TestLens {
        return TestLens(
            id = entity.id,
            name = entity.name,
            expectedSph = entity.expectedSph,
            expectedCyl = entity.expectedCyl,
            expectedAxis = entity.expectedAxis,
            expectedAdd = entity.expectedAdd,
            expectedPrismH = entity.expectedPrismH,
            expectedPrismV = entity.expectedPrismV
        )
    }

    private fun entityToCalibrationProfile(entity: CalibrationEntity): CalibrationProfile {
        return CalibrationProfile(
            id = entity.id,
            deviceModel = entity.deviceModel,
            cameraId = entity.cameraId,
            intrinsicMatrix = entity.intrinsicMatrixJson.split(",").mapNotNull { it.toDoubleOrNull() },
            distortionCoefficients = entity.distortionCoefficientsJson.split(",").mapNotNull { it.toDoubleOrNull() },
            focalLength = entity.focalLength,
            attachmentDistance = entity.attachmentDistance,
            referenceDistance = entity.referenceDistance,
            scaleFactor = entity.scaleFactor,
            errorPixels = entity.errorPixels,
            qualityScore = entity.qualityScore,
            version = entity.version,
            timestamp = entity.timestamp,
            isActive = entity.isActive
        )
    }
}
