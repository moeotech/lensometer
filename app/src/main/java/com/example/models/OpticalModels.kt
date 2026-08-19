package com.example.models

data class OpticalSetup(
    val cameraToTargetMm: Double = 150.0,
    val cameraToLensMm: Double = 80.0,
    val targetToLensMm: Double = 70.0,
    val illuminationLevel: Double = 100.0,
    val scaleFactor: Double = 0.082 // mm per pixel baseline
)

data class ReferenceTarget(
    val widthMm: Double = 80.0,
    val heightMm: Double = 80.0,
    val markerSpacingMm: Double = 5.0,
    val patternType: String = "GRID_CONCENTRIC",
    val version: String = "1.0"
)

data class CalibrationProfile(
    val id: String,
    val deviceModel: String,
    val cameraId: String,
    val intrinsicMatrix: List<Double>, // 3x3 matrix [fx, 0, cx, 0, fy, cy, 0, 0, 1]
    val distortionCoefficients: List<Double>, // [k1, k2, p1, p2, k3]
    val focalLength: Double,
    val attachmentDistance: Double,
    val referenceDistance: Double,
    val scaleFactor: Double, // mm per pixel
    val errorPixels: Double,
    val qualityScore: Double,
    val version: String = "1.0",
    val timestamp: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

data class DeviceCapabilities(
    val rawSupported: Boolean = true,
    val manualFocusSupported: Boolean = true,
    val manualExposureSupported: Boolean = true,
    val cameraResolution: String = "1920x1080",
    val sensorWidthMm: Double = 5.6,
    val sensorHeightMm: Double = 4.2,
    val supported: Boolean = true,
    val deviceScore: Int = 92
)

data class ConfidenceBreakdown(
    val sphereConfidence: Double,
    val cylinderConfidence: Double,
    val axisConfidence: Double,
    val prismConfidence: Double,
    val centerConfidence: Double
)

data class PowerMap(
    val width: Int = 10,
    val height: Int = 10,
    val values: Array<DoubleArray> = Array(10) { DoubleArray(10) }
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as PowerMap
        if (width != other.width) return false
        if (height != other.height) return false
        if (!values.contentDeepEquals(other.values)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + values.contentDeepHashCode()
        return result
    }
}

data class MeasurementResult(
    val id: String,
    val eye: Eye,
    val lensType: LensType = LensType.SINGLE_VISION,
    val sphere: Double?,
    val cylinder: Double?,
    val axis: Double?,
    val add: Double?,
    val prismHorizontal: Double?,
    val prismVertical: Double?,
    val opticalCenterX: Double?,
    val opticalCenterY: Double?,
    val confidence: Double,
    val confidenceBreakdown: ConfidenceBreakdown,
    val measurementStatus: MeasurementStatus,
    val calibrationVersion: String,
    val deviceModel: String,
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = "",
    val isTestRecord: Boolean = false
)

data class TestLens(
    val id: String,
    val name: String,
    val expectedSph: Double,
    val expectedCyl: Double,
    val expectedAxis: Double,
    val expectedAdd: Double = 0.0,
    val expectedPrismH: Double = 0.0,
    val expectedPrismV: Double = 0.0
)

data class ComparisonResult(
    val testLens: TestLens,
    val result: MeasurementResult,
    val sphError: Double,
    val cylError: Double,
    val axisError: Double,
    val addError: Double,
    val percentageError: Double,
    val isWithinTolerance: Boolean
)
