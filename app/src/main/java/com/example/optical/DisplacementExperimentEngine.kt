package com.example.optical

import com.example.models.*
import com.example.vision.ComputerVisionEngine
import kotlin.math.*

class DisplacementExperimentEngine {

    private val visionEngine = ComputerVisionEngine()

    fun runDisplacementExperiment(
        referenceFrame: ImageFrame,
        lensFrame: ImageFrame,
        calibration: CalibrationProfile?,
        lensRegion: LensRegion? = null,
        targetPattern: ReferencePattern? = null,
        condition: String = "NO_LENS",
        lensLabel: String = "EXPERIMENTAL_LENS",
        referencePrescription: ReferencePrescription? = null
    ): DisplacementExperimentResult {

        if (referenceFrame.width != lensFrame.width || referenceFrame.height != lensFrame.height) {
            val emptyField = MeasuredOpticalField(
                width = lensFrame.width,
                height = lensFrame.height,
                vectors = emptyList(),
                trackedPointsCount = 0,
                rejectedPointsCount = 0,
                isValid = false,
                statusMessage = "RESOLUTION_MISMATCH"
            )
            return DisplacementExperimentResult(
                condition = condition,
                lensLabel = lensLabel,
                referencePrescription = referencePrescription,
                calibrationId = calibration?.id ?: "",
                cameraModel = calibration?.deviceModel ?: "Android_Camera",
                imageWidth = lensFrame.width,
                imageHeight = lensFrame.height,
                trackedPointsCount = 0,
                rejectedPointsCount = 0,
                meanDx = 0.0,
                meanDy = 0.0,
                stdDevDx = 0.0,
                stdDevDy = 0.0,
                maxDisplacement = 0.0,
                minDisplacement = 0.0,
                meanMagnitude = 0.0,
                trackingConfidence = 0.0,
                opticalDisplacementDetected = false,
                field = emptyField,
                statusMessage = "RESOLUTION_MISMATCH",
                notes = "Reference frame and lens frame must have identical resolutions."
            )
        }

        if (calibration == null || calibration.cameraToLensMm <= 0.0 || calibration.lensToTargetMm <= 0.0 || calibration.cameraToTargetMm <= 0.0 || calibration.squareSizeMm <= 0.0) {
            val emptyField = MeasuredOpticalField(
                width = lensFrame.width,
                height = lensFrame.height,
                vectors = emptyList(),
                trackedPointsCount = 0,
                rejectedPointsCount = 0,
                isValid = false,
                statusMessage = "OPTICAL_SETUP_REQUIRED"
            )
            return DisplacementExperimentResult(
                condition = condition,
                lensLabel = lensLabel,
                referencePrescription = referencePrescription,
                calibrationId = calibration?.id ?: "",
                cameraModel = calibration?.deviceModel ?: "Android_Camera",
                imageWidth = lensFrame.width,
                imageHeight = lensFrame.height,
                trackedPointsCount = 0,
                rejectedPointsCount = 0,
                meanDx = 0.0,
                meanDy = 0.0,
                stdDevDx = 0.0,
                stdDevDy = 0.0,
                maxDisplacement = 0.0,
                minDisplacement = 0.0,
                meanMagnitude = 0.0,
                trackingConfidence = 0.0,
                opticalDisplacementDetected = false,
                field = emptyField,
                statusMessage = "OPTICAL_SETUP_REQUIRED",
                notes = "Optical setup parameters must be explicitly provided and > 0 mm."
            )
        }

        val field = visionEngine.computeDisplacementField(
            referenceFrame = referenceFrame,
            lensFrame = lensFrame,
            calibration = calibration,
            lensRegion = lensRegion,
            targetPattern = targetPattern
        )

        val validVectors = field.vectors.filter { it.isValid }
        val trackedPointsCount = validVectors.size
        val rejectedPointsCount = field.vectors.size - trackedPointsCount

        val meanDx = field.meanDx
        val meanDy = field.meanDy
        val stdDevDx = field.stdDevDx
        val stdDevDy = field.stdDevDy
        val maxDisp = field.maxDisplacementPx
        val minDisp = field.minDisplacementPx
        val meanMag = field.meanDisplacementPx
        val conf = field.trackingConfidence

        val opticalDisplacementDetected = field.isValid && meanMag > 0.35 && conf >= 0.20

        val notes = if (field.statusMessage != "VALID") {
            "Measurement error: ${field.statusMessage}"
        } else if (opticalDisplacementDetected) {
            "Optical displacement successfully detected from image distortion."
        } else {
            "Optical displacement below threshold or feature tracking noise."
        }

        val now = System.currentTimeMillis()
        return DisplacementExperimentResult(
            condition = condition,
            lensLabel = lensLabel,
            referencePrescription = referencePrescription,
            opticalSetup = OpticalSetup(
                cameraToLensMm = calibration.cameraToLensMm,
                lensToTargetMm = calibration.lensToTargetMm,
                cameraToTargetMm = calibration.cameraToTargetMm,
                squareSizeMm = calibration.squareSizeMm
            ),
            calibrationId = calibration.id,
            cameraModel = calibration.deviceModel,
            imageWidth = lensFrame.width,
            imageHeight = lensFrame.height,
            source = "REAL_CAMERAX",
            referenceFrameTimestamp = now, // In real scenario, extract from frame metadata if available
            lensFrameTimestamp = now,
            trackedPointsCount = trackedPointsCount,
            rejectedPointsCount = rejectedPointsCount,
            meanDx = meanDx,
            meanDy = meanDy,
            stdDevDx = stdDevDx,
            stdDevDy = stdDevDy,
            meanDisplacementPx = meanMag,
            medianDisplacementPx = field.medianDisplacementPx,
            stdDevDisplacementPx = field.stdDevDisplacementPx,
            maxDisplacement = maxDisp,
            minDisplacement = minDisp,
            meanMagnitude = meanMag,
            trackingConfidence = conf,
            opticalDisplacementDetected = opticalDisplacementDetected,
            field = field,
            statusMessage = field.statusMessage,
            notes = notes
        )
    }

    fun runNoLensBaseline(
        referenceFrame: ImageFrame,
        noLensFrames: List<ImageFrame>,
        calibration: CalibrationProfile?
    ): BaselineSummary {
        val history = mutableListOf<DisplacementExperimentResult>()

        for ((index, frame) in noLensFrames.withIndex()) {
            val res = runDisplacementExperiment(
                referenceFrame = referenceFrame,
                lensFrame = frame,
                calibration = calibration,
                condition = "NO_LENS",
                lensLabel = "NO_LENS_BASELINE_RUN_${index + 1}"
            )
            history.add(res)
        }

        val mags = history.map { it.meanMagnitude }
        val meanMag = mags.average()
        val minMag = mags.minOrNull() ?: 0.0
        val maxMag = mags.maxOrNull() ?: 0.0

        var varMag = 0.0
        for (m in mags) {
            varMag += (m - meanMag) * (m - meanMag)
        }
        val stdDevMag = sqrt(varMag / max(1, mags.size))

        return BaselineSummary(
            sampleCount = history.size,
            meanDisplacementPx = meanMag,
            stdDevDisplacementPx = stdDevMag,
            maxDisplacementPx = maxMag,
            minDisplacementPx = minMag,
            history = history
        )
    }

    fun runLensRepeatability(
        referenceFrame: ImageFrame,
        sampleFrames: List<ImageFrame>,
        calibration: CalibrationProfile?,
        condition: String = "POSITIVE_SPHERICAL",
        lensLabel: String = "TEST_LENS",
        referencePrescription: ReferencePrescription? = null,
        baselineMeanPx: Double? = null
    ): RepeatabilitySummary {
        if (sampleFrames.isEmpty()) {
            return RepeatabilitySummary(
                condition = condition,
                sampleCount = 0,
                meanDx = 0.0,
                meanDy = 0.0,
                stdDevDx = 0.0,
                stdDevDy = 0.0,
                meanMagnitude = 0.0,
                signalToBaselineRatio = 0.0,
                statusMessage = "INSUFFICIENT_MEASUREMENTS"
            )
        }

        val history = mutableListOf<DisplacementExperimentResult>()

        for ((index, frame) in sampleFrames.withIndex()) {
            val exp = runDisplacementExperiment(
                referenceFrame = referenceFrame,
                lensFrame = frame,
                calibration = calibration,
                condition = condition,
                lensLabel = "${lensLabel}_RUN_${index + 1}",
                referencePrescription = referencePrescription
            )
            history.add(exp)
        }

        val dxs = history.map { it.meanDx }
        val dys = history.map { it.meanDy }
        val mags = history.map { it.meanMagnitude }

        val meanDx = dxs.average()
        val meanDy = dys.average()
        val meanMag = mags.average()

        val sortedMags = mags.sorted()
        val mid = sortedMags.size / 2
        val medianMag = if (sortedMags.size % 2 == 1) sortedMags[mid] else (sortedMags[mid - 1] + sortedMags[mid]) / 2.0

        var varDx = 0.0
        var varDy = 0.0
        var varMag = 0.0
        for (i in dxs.indices) {
            varDx += (dxs[i] - meanDx) * (dxs[i] - meanDx)
            varDy += (dys[i] - meanDy) * (dys[i] - meanDy)
            varMag += (mags[i] - meanMag) * (mags[i] - meanMag)
        }

        val stdDevDx = sqrt(varDx / max(1, dxs.size))
        val stdDevDy = sqrt(varDy / max(1, dys.size))
        val stdDevMag = sqrt(varMag / max(1, mags.size))

        val repScore = max(0.0, min(1.0, 1.0 - (stdDevDx + stdDevDy) / 2.0))
        val hasBaseline = baselineMeanPx != null && baselineMeanPx > 0.0001
        val signalToBaselineRatio = if (hasBaseline) meanMag / baselineMeanPx!! else 0.0
        val statusMessage = if (hasBaseline) "VALID" else "BASELINE_REQUIRED"

        return RepeatabilitySummary(
            condition = condition,
            sampleCount = history.size,
            meanDx = meanDx,
            meanDy = meanDy,
            stdDevDx = stdDevDx,
            stdDevDy = stdDevDy,
            meanMagnitude = meanMag,
            medianMagnitude = medianMag,
            stdDevMagnitude = stdDevMag,
            minMagnitude = sortedMags.firstOrNull() ?: 0.0,
            maxMagnitude = sortedMags.lastOrNull() ?: 0.0,
            repeatabilityScore = repScore,
            signalToBaselineRatio = signalToBaselineRatio,
            history = history,
            statusMessage = statusMessage
        )
    }

    fun runControlExperiment(
        noLensFrames: List<ImageFrame>,
        plus2LensFrames: List<ImageFrame>,
        minus2LensFrames: List<ImageFrame>,
        referenceFrame: ImageFrame,
        calibration: CalibrationProfile?,
        plus2Prescription: ReferencePrescription? = ReferencePrescription(sphere = +2.00),
        minus2Prescription: ReferencePrescription? = ReferencePrescription(sphere = -2.00)
    ): ControlExperimentResult {

        val noLensBaseline = runNoLensBaseline(
            referenceFrame = referenceFrame,
            noLensFrames = noLensFrames,
            calibration = calibration
        )

        val baselinePx = if (noLensBaseline.history.isNotEmpty() && noLensBaseline.meanDisplacementPx > 0.0) {
            noLensBaseline.meanDisplacementPx
        } else null

        val posSummary = runLensRepeatability(
            referenceFrame = referenceFrame,
            sampleFrames = plus2LensFrames,
            calibration = calibration,
            condition = "POSITIVE_SPHERICAL",
            lensLabel = "+2.00D_SPHERICAL",
            referencePrescription = plus2Prescription,
            baselineMeanPx = baselinePx
        )

        val negSummary = runLensRepeatability(
            referenceFrame = referenceFrame,
            sampleFrames = minus2LensFrames,
            calibration = calibration,
            condition = "NEGATIVE_SPHERICAL",
            lensLabel = "-2.00D_SPHERICAL",
            referencePrescription = minus2Prescription,
            baselineMeanPx = baselinePx
        )

        val hasAllHistories = noLensBaseline.history.isNotEmpty() &&
                posSummary.history.isNotEmpty() &&
                negSummary.history.isNotEmpty()

        val isContrastDetected = hasAllHistories &&
                (posSummary.signalToBaselineRatio > 1.2 || negSummary.signalToBaselineRatio > 1.2)

        val status = if (!hasAllHistories) {
            "CONTROL_EXPERIMENT_FAILED: Missing required experiment history"
        } else if (isContrastDetected) {
            "Optical displacement verified: Measurable contrast between +2.00D, No Lens baseline, and -2.00D"
        } else {
            "No reliable optical contrast detected between control lenses"
        }

        return ControlExperimentResult(
            noLensBaseline = noLensBaseline,
            positiveLensSummary = posSummary,
            negativeLensSummary = negSummary,
            signalToBaselinePositive = posSummary.signalToBaselineRatio,
            signalToBaselineNegative = negSummary.signalToBaselineRatio,
            noLensResult = noLensBaseline.history.lastOrNull(),
            plus2LensResult = posSummary.history.lastOrNull(),
            minus2LensResult = negSummary.history.lastOrNull(),
            isDisplacementPatternDetected = isContrastDetected,
            statusMessage = status
        )
    }
}
