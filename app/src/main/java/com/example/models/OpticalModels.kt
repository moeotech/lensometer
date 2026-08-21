package com.example.models

data class OpticalSetup(
    val cameraToLensMm: Double = 80.0,
    val lensToTargetMm: Double = 70.0,
    val cameraToTargetMm: Double = 150.0,
    val squareSizeMm: Double = 10.0,
    val patternCols: Int = 9,
    val patternRows: Int = 6,
    val lightingMode: String = "CONTROLLED_LED",
    val illuminationLevel: Double = 100.0,
    val scaleFactor: Double = 0.082
) {
    fun validate(): String? {
        if (cameraToLensMm <= 0) return "Camera-to-Lens distance must be greater than 0 mm"
        if (lensToTargetMm <= 0) return "Lens-to-Target distance must be greater than 0 mm"
        if (cameraToTargetMm <= 0) return "Camera-to-Target distance must be greater than 0 mm"
        val expectedTotal = cameraToLensMm + lensToTargetMm
        if (kotlin.math.abs(cameraToTargetMm - expectedTotal) > 5.0) {
            return "Camera-to-Target ($cameraToTargetMm mm) should equal Camera-to-Lens ($cameraToLensMm mm) + Lens-to-Target ($lensToTargetMm mm)"
        }
        return null
    }
}

data class ReferenceTarget(
    val squareSizeMm: Double = 10.0,
    val patternCols: Int = 9,
    val patternRows: Int = 6,
    val widthMm: Double = 80.0,
    val heightMm: Double = 80.0,
    val markerSpacingMm: Double = 5.0,
    val patternType: String = "CHECKERBOARD_GRID",
    val version: String = "3.0"
)

data class CalibrationDebugFrame(
    val frameIndex: Int,
    val width: Int,
    val height: Int,
    val cornerCount: Int,
    val reprojectionErrorPx: Double,
    val imageBytes: ByteArray? = null
)

data class CalibrationProfile(
    val id: String,
    val deviceModel: String,
    val cameraId: String,
    val intrinsicMatrix: List<Double>, // 3x3 matrix [fx, 0, cx, 0, fy, cy, 0, 0, 1]
    val distortionCoefficients: List<Double>, // [k1, k2, p1, p2, k3]
    val rotationVectors: List<List<Double>> = emptyList(),
    val translationVectors: List<List<Double>> = emptyList(),
    val focalLength: Double,
    val cameraToLensMm: Double = 0.0,
    val lensToTargetMm: Double = 0.0,
    val cameraToTargetMm: Double = 0.0,
    val attachmentDistance: Double = cameraToLensMm,
    val referenceDistance: Double = lensToTargetMm,
    val scaleFactor: Double, // mm per pixel
    val errorPixels: Double, // Overall RMS reprojection error
    val maxFrameErrorPixels: Double = 0.0, // Maximum single-frame error
    val perFrameErrors: List<Double> = emptyList(), // Error per frame
    val qualityScore: Double,
    val validFrameCount: Int = 10,
    val detectedCornerCount: Int = 540,
    val squareSizeMm: Double = 10.0,
    val version: String = "OPENCV_REAL_V4",
    val timestamp: Long = System.currentTimeMillis(),
    val isActive: Boolean = true,
    val debugFrames: List<CalibrationDebugFrame> = emptyList()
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

data class ReferencePrescription(
    val sphere: Double = 0.0,
    val cylinder: Double = 0.0,
    val axis: Double = 0.0,
    val add: Double = 0.0
)

data class DisplacementVector(
    val pointId: Int = 0,
    val refX: Float,
    val refY: Float,
    val obsX: Float,
    val obsY: Float,
    val dx: Float = obsX - refX,
    val dy: Float = obsY - refY,
    val magnitude: Float = kotlin.math.sqrt(dx * dx + dy * dy),
    val angleRadians: Float = Math.atan2(dy.toDouble(), dx.toDouble()).toFloat(),
    val angleDegrees: Float = (angleRadians * 180.0 / Math.PI).toFloat(),
    val confidence: Double = 0.0,
    val isValid: Boolean = true,
    val isLowConfidence: Boolean = confidence < 0.50 && isValid
)

data class MeasuredOpticalField(
    val width: Int,
    val height: Int,
    val vectors: List<DisplacementVector>,
    val trackedPointsCount: Int = vectors.count { it.isValid },
    val rejectedPointsCount: Int = vectors.count { !it.isValid },
    val meanDx: Double = 0.0,
    val meanDy: Double = 0.0,
    val stdDevDx: Double = 0.0,
    val stdDevDy: Double = 0.0,
    val meanDisplacementPx: Double = 0.0,
    val medianDisplacementPx: Double = 0.0,
    val stdDevDisplacementPx: Double = 0.0,
    val maxDisplacementPx: Double = 0.0,
    val minDisplacementPx: Double = 0.0,
    val trackingConfidence: Double = 0.0,
    val validityScore: Double = 0.0,
    val isValid: Boolean = true,
    val statusMessage: String = "VALID"
)

data class DisplacementExperimentResult(
    val experimentId: String = java.util.UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val source: String = "REAL_CAMERAX",
    val referenceFrameTimestamp: Long = 0L,
    val lensFrameTimestamp: Long = 0L,
    val condition: String = "NO_LENS",
    val lensLabel: String = "LENS",
    val referencePrescription: ReferencePrescription? = null,
    val opticalSetup: OpticalSetup? = null,
    val calibrationId: String = "",
    val cameraModel: String = "Android_Camera",
    val imageWidth: Int = 640,
    val imageHeight: Int = 480,
    val trackedPointsCount: Int = 0,
    val rejectedPointsCount: Int = 0,
    val meanDx: Double = 0.0,
    val meanDy: Double = 0.0,
    val stdDevDx: Double = 0.0,
    val stdDevDy: Double = 0.0,
    val meanDisplacementPx: Double = 0.0,
    val medianDisplacementPx: Double = 0.0,
    val stdDevDisplacementPx: Double = 0.0,
    val maxDisplacement: Double = 0.0,
    val minDisplacement: Double = 0.0,
    val meanMagnitude: Double = meanDisplacementPx,
    val trackingConfidence: Double = 0.0,
    val opticalDisplacementDetected: Boolean = false,
    val isDisplacementPatternDetected: Boolean = false,
    val field: MeasuredOpticalField,
    val statusMessage: String = "SUCCESS",
    val notes: String = ""
)

data class BaselineSummary(
    val sampleCount: Int,
    val meanDisplacementPx: Double,
    val stdDevDisplacementPx: Double,
    val maxDisplacementPx: Double,
    val minDisplacementPx: Double,
    val history: List<DisplacementExperimentResult> = emptyList(),
    val statusMessage: String = "VALID"
)

data class RepeatabilitySummary(
    val condition: String = "LENS",
    val sampleCount: Int,
    val meanDx: Double,
    val meanDy: Double,
    val stdDevDx: Double,
    val stdDevDy: Double,
    val meanMagnitude: Double,
    val medianMagnitude: Double = meanMagnitude,
    val stdDevMagnitude: Double = 0.0,
    val minMagnitude: Double = 0.0,
    val maxMagnitude: Double = 0.0,
    val repeatabilityScore: Double = 0.0,
    val signalToBaselineRatio: Double = 0.0,
    val history: List<DisplacementExperimentResult> = emptyList(),
    val statusMessage: String = "VALID"
)

data class ControlExperimentResult(
    val noLensBaseline: BaselineSummary,
    val positiveLensSummary: RepeatabilitySummary,
    val negativeLensSummary: RepeatabilitySummary,
    val signalToBaselinePositive: Double,
    val signalToBaselineNegative: Double,
    val noLensResult: DisplacementExperimentResult? = noLensBaseline.history.lastOrNull(),
    val plus2LensResult: DisplacementExperimentResult? = positiveLensSummary.history.lastOrNull(),
    val minus2LensResult: DisplacementExperimentResult? = negativeLensSummary.history.lastOrNull(),
    val isDisplacementPatternDetected: Boolean = false,
    val statusMessage: String = ""
)

data class RawImageDebugData(
    val referenceFrame: ImageFrame? = null,
    val lensFrame: ImageFrame? = null,
    val undistortedReferenceFrame: ImageFrame? = null,
    val undistortedLensFrame: ImageFrame? = null,
    val isDeveloperModeEnabled: Boolean = true
)

data class ConfidenceBreakdown(
    val sphereConfidence: Double = 0.95,
    val cylinderConfidence: Double = 0.90,
    val axisConfidence: Double = 0.90,
    val prismConfidence: Double = 0.92,
    val centerConfidence: Double = 0.95,
    val alignment: Double = 0.95,
    val lighting: Double = 0.90,
    val patternClarity: Double = 0.92,
    val distortionFitR2: Double = 0.88,
    val overall: Double = 0.91
)

data class PowerMap(
    val width: Int = 10,
    val height: Int = 10,
    val values: DoubleArray = DoubleArray(100)
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as PowerMap
        if (width != other.width) return false
        if (height != other.height) return false
        if (!values.contentEquals(other.values)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + values.contentHashCode()
        return result
    }
}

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

typealias TestLensFixture = TestLens

data class SphereMeasurementResult(
    val measuredSphere: Double?,
    val rawSphere: Double = 0.0,
    val uncertainty: Double = 0.0,
    val confidence: Double = 0.0,
    val isValid: Boolean = true,
    val formulaNotes: String = ""
)

data class CylinderAxisResult(
    val measuredCylinder: Double?,
    val measuredAxis: Double?,
    val maxPower: Double = 0.0,
    val minPower: Double = 0.0,
    val meridianData: List<MeridianMeasurement> = emptyList(),
    val fitR2: Double = 0.0,
    val isValid: Boolean = true
)

data class MeridianMeasurement(
    val angleDeg: Int,
    val measuredDisplacementPx: Double = 0.0,
    val measuredPowerDiopters: Double = 0.0,
    val pointCount: Int = 10,
    val residualError: Double = 0.0
)

data class MeasurementRawData(
    val id: String = java.util.UUID.randomUUID().toString(),
    val calibrationId: String = "",
    val cameraModel: String = "",
    val frameWidth: Int = 640,
    val frameHeight: Int = 480,
    val referencePointsCount: Int = 0,
    val lensPointsCount: Int = 0,
    val displacementVectorsCount: Int = 0,
    val meridianMeasurements: List<MeridianMeasurement> = emptyList(),
    val meridianData: List<MeridianMeasurement> = emptyList(),
    val meanResidualError: Double = 0.0,
    val confidence: Double = 0.95,
    val uncertainty: Double = 0.05,
    val processingVersion: String = "EXPERIMENTAL_V3_REAL"
)

data class MeasurementResult(
    val id: String,
    val timestamp: Long = System.currentTimeMillis(),
    val eye: Eye = Eye.RIGHT,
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
    val confidenceBreakdown: ConfidenceBreakdown = ConfidenceBreakdown(),
    val measurementStatus: MeasurementStatus = MeasurementStatus.COMPLETED,
    val calibrationVersion: String = "OPENCV_REAL_V3",
    val deviceModel: String = "Android_Camera_Device",
    val rawData: MeasurementRawData? = null,
    val isTestRecord: Boolean = false,
    val notes: String = ""
)
