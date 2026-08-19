package com.example.models

data class OpticalSetup(
    val cameraToTargetMm: Double = 150.0,
    val cameraToLensMm: Double = 80.0,
    val targetToLensMm: Double = 70.0,
    val targetSizeMm: Double = 80.0,
    val illuminationLevel: Double = 100.0,
    val scaleFactor: Double = 0.082 // mm per pixel baseline
)

data class ReferenceTarget(
    val widthMm: Double = 80.0,
    val heightMm: Double = 80.0,
    val markerSpacingMm: Double = 5.0,
    val patternType: String = "CHECKERBOARD_GRID",
    val version: String = "2.0"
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
    val version: String = "2.0",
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

data class DisplacementVector(
    val refX: Float,
    val refY: Float,
    val obsX: Float,
    val obsY: Float,
    val dx: Float,
    val dy: Float,
    val confidence: Double
)

data class MeasuredOpticalField(
    val width: Int,
    val height: Int,
    val vectors: List<DisplacementVector>,
    val meanDisplacementPx: Double,
    val maxDisplacementPx: Double,
    val validityScore: Double,
    val isValid: Boolean
)

data class SphereMeasurementResult(
    val measuredSphere: Double?,
    val rawSphere: Double,
    val uncertainty: Double,
    val confidence: Double,
    val isValid: Boolean,
    val formulaNotes: String = "Thin Lens Paraxial Deflection Equation: P = delta_d / (r * d_TL)"
)

data class MeridianMeasurement(
    val angleDeg: Int,
    val measuredDisplacementPx: Double,
    val measuredPowerDiopters: Double,
    val pointCount: Int,
    val residualError: Double
)

data class CylinderAxisResult(
    val measuredCylinder: Double?,
    val measuredAxis: Double?,
    val maxPower: Double,
    val minPower: Double,
    val meridianData: List<MeridianMeasurement>,
    val fitR2: Double,
    val isValid: Boolean
)

data class ConfidenceBreakdown(
    val sphereConfidence: Double,
    val cylinderConfidence: Double,
    val axisConfidence: Double,
    val prismConfidence: Double,
    val centerConfidence: Double
)

data class PowerMap(
    val width: Int,
    val height: Int,
    val values: Array<DoubleArray>,
    val isAvailable: Boolean = true
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as PowerMap
        if (width != other.width) return false
        if (height != other.height) return false
        if (isAvailable != other.isAvailable) return false
        if (!values.contentDeepEquals(other.values)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + isAvailable.hashCode()
        result = 31 * result + values.contentDeepHashCode()
        return result
    }
}

data class MeasurementRawData(
    val id: String,
    val calibrationId: String,
    val cameraModel: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val referencePointsCount: Int,
    val lensPointsCount: Int,
    val displacementVectorsCount: Int,
    val meridianMeasurements: List<MeridianMeasurement>,
    val meanResidualError: Double,
    val processingVersion: String = "EXPERIMENTAL_V2"
)

data class MeasurementResult(
    val id: String,
    val eye: Eye,
    val lensType: LensType = LensType.SINGLE_VISION,
    val sphere: Double?,
    val cylinder: Double?,
    val axis: Double?,
    val add: Double?, // null if unknown/not measurable
    val prismHorizontal: Double?,
    val prismVertical: Double?,
    val opticalCenterX: Double?,
    val opticalCenterY: Double?,
    val confidence: Double,
    val confidenceBreakdown: ConfidenceBreakdown,
    val measurementStatus: MeasurementStatus,
    val calibrationVersion: String,
    val deviceModel: String,
    val rawData: MeasurementRawData? = null,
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
    val sphError: Double?,
    val cylError: Double?,
    val axisError: Double?,
    val addError: Double?,
    val percentageError: Double?,
    val isWithinTolerance: Boolean
)

data class RepeatabilitySummary(
    val sampleCount: Int,
    val meanSph: Double,
    val medianSph: Double,
    val stdDevSph: Double,
    val minSph: Double,
    val maxSph: Double,
    val repeatabilityScore: Double,
    val history: List<MeasurementResult>
)
