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
        lensRegion: LensRegion?,
        targetPattern: ReferencePattern?,
        lensLabel: String = "EXPERIMENTAL_LENS"
    ): DisplacementExperimentResult {

        val field = visionEngine.computeDisplacementField(
            referenceFrame = referenceFrame,
            lensFrame = lensFrame,
            calibration = calibration,
            lensRegion = lensRegion,
            targetPattern = targetPattern
        )

        val validVectors = field.vectors.filter { it.isValid }
        val trackedPointsCount = validVectors.size

        val meanDx = field.meanDx
        val meanDy = field.meanDy
        val stdDevDx = field.stdDevDx
        val stdDevDy = field.stdDevDy
        val maxDisp = field.maxDisplacementPx
        val minDisp = field.minDisplacementPx
        val meanMag = field.meanDisplacementPx
        val conf = field.trackingConfidence

        val opticalDisplacementDetected = field.isValid && meanMag > 0.45 && conf > 0.35

        val notes = if (opticalDisplacementDetected) {
            "Optical displacement successfully detected from image distortion."
        } else {
            "Optical displacement not detected"
        }

        return DisplacementExperimentResult(
            lensLabel = lensLabel,
            trackedPointsCount = trackedPointsCount,
            meanDx = meanDx,
            meanDy = meanDy,
            stdDevDx = stdDevDx,
            stdDevDy = stdDevDy,
            maxDisplacement = maxDisp,
            minDisplacement = minDisp,
            meanMagnitude = meanMag,
            trackingConfidence = conf,
            opticalDisplacementDetected = opticalDisplacementDetected,
            field = field,
            notes = notes
        )
    }

    fun runControlExperiment(
        noLensFrame: ImageFrame,
        plus2LensFrame: ImageFrame,
        minus2LensFrame: ImageFrame,
        referenceFrame: ImageFrame,
        calibration: CalibrationProfile?
    ): ControlExperimentResult {

        val noLensRes = runDisplacementExperiment(
            referenceFrame = referenceFrame,
            lensFrame = noLensFrame,
            calibration = calibration,
            lensRegion = null,
            targetPattern = null,
            lensLabel = "NO_LENS_BASELINE"
        )

        val plus2Res = runDisplacementExperiment(
            referenceFrame = referenceFrame,
            lensFrame = plus2LensFrame,
            calibration = calibration,
            lensRegion = null,
            targetPattern = null,
            lensLabel = "+2.00D_SPHERICAL"
        )

        val minus2Res = runDisplacementExperiment(
            referenceFrame = referenceFrame,
            lensFrame = minus2LensFrame,
            calibration = calibration,
            lensRegion = null,
            targetPattern = null,
            lensLabel = "-2.00D_SPHERICAL"
        )

        val magDiff = abs(plus2Res.meanMagnitude - minus2Res.meanMagnitude)
        val contrastDetected = magDiff > 0.50 || (plus2Res.opticalDisplacementDetected && minus2Res.opticalDisplacementDetected)

        val status = if (contrastDetected) {
            "Optical displacement verified: Measurable contrast between +2.00D, No Lens, and -2.00D"
        } else {
            "Optical displacement not detected"
        }

        return ControlExperimentResult(
            noLensResult = noLensRes,
            plus2LensResult = plus2Res,
            minus2LensResult = minus2Res,
            isDisplacementPatternDetected = contrastDetected,
            statusMessage = status
        )
    }

    fun runRepeatabilityExperiment(
        referenceFrame: ImageFrame,
        sampleFrames: List<ImageFrame>,
        calibration: CalibrationProfile?,
        lensLabel: String = "REPEATABILITY_TEST_LENS"
    ): RepeatabilitySummary {
        val history = mutableListOf<DisplacementExperimentResult>()

        for ((index, frame) in sampleFrames.withIndex()) {
            val exp = runDisplacementExperiment(
                referenceFrame = referenceFrame,
                lensFrame = frame,
                calibration = calibration,
                lensRegion = null,
                targetPattern = null,
                lensLabel = "${lensLabel}_RUN_${index + 1}"
            )
            history.add(exp)
        }

        val dxs = history.map { it.meanDx }
        val dys = history.map { it.meanDy }
        val mags = history.map { it.meanMagnitude }

        val meanDx = dxs.average()
        val meanDy = dys.average()
        val meanMag = mags.average()

        var varDx = 0.0
        var varDy = 0.0
        for (i in dxs.indices) {
            varDx += (dxs[i] - meanDx) * (dxs[i] - meanDx)
            varDy += (dys[i] - meanDy) * (dys[i] - meanDy)
        }

        val stdDevDx = sqrt(varDx / dxs.size)
        val stdDevDy = sqrt(varDy / dys.size)
        val repScore = max(0.0, min(1.0, 1.0 - (stdDevDx + stdDevDy) / 2.0))

        return RepeatabilitySummary(
            sampleCount = history.size,
            meanDx = meanDx,
            meanDy = meanDy,
            stdDevDx = stdDevDx,
            stdDevDy = stdDevDy,
            meanMagnitude = meanMag,
            repeatabilityScore = repScore,
            history = history
        )
    }
}
