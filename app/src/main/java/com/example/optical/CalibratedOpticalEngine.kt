package com.example.optical

import com.example.models.*
import com.example.vision.ComputerVisionEngine
import java.util.UUID
import kotlin.math.*

interface OpticalMeasurementEngine {
    fun measure(
        reference: ImageFrame,
        lensFrame: ImageFrame,
        calibration: CalibrationProfile,
        eye: Eye,
        lensType: LensType,
        setup: OpticalSetup
    ): MeasurementResult

    fun generatePowerMap(
        reference: ImageFrame,
        lensFrame: ImageFrame,
        calibration: CalibrationProfile
    ): PowerMap
}

class CalibratedOpticalEngine : OpticalMeasurementEngine {

    private val visionEngine = ComputerVisionEngine()
    private val sphereEngine = ExperimentalSphereMeasurementEngine()
    private val cylAxisEngine = ExperimentalCylinderAxisEngine()
    private val prismCalc = PrismCalculator()
    private val centerCalc = OpticalCenterCalculator()

    override fun measure(
        reference: ImageFrame,
        lensFrame: ImageFrame,
        calibration: CalibrationProfile,
        eye: Eye,
        lensType: LensType,
        setup: OpticalSetup
    ): MeasurementResult {
        // Step 1: Detect lens boundary & reference pattern
        val lensRegion = visionEngine.detectLens(lensFrame)
        val refPattern = try { visionEngine.detectReference(reference, setup.squareSizeMm) } catch(e: Exception) { null }

        // Step 2: Compute actual image-based displacement field (Frame A vs Frame B)
        val opticalField = visionEngine.computeDisplacementField(
            referenceFrame = reference,
            lensFrame = lensFrame,
            calibration = calibration,
            lensRegion = lensRegion,
            targetPattern = refPattern
        )

        // Step 3: Experimental Sphere Measurement
        val sphereResult = sphereEngine.calculateSpherePower(
            field = opticalField,
            lensRegion = lensRegion,
            setup = setup,
            calibration = calibration
        )

        // Step 4: Experimental Cylinder & Axis Measurement
        val cylAxisResult = cylAxisEngine.calculateCylinderAndAxis(
            field = opticalField,
            lensRegion = lensRegion,
            setup = setup
        )

        val addDiopters: Double? = null

        // Step 6: Optical Center & Decentration from zero-deviation point in measured field
        var zeroDevX = lensRegion?.centerX ?: (lensFrame.width / 2f)
        var zeroDevY = lensRegion?.centerY ?: (lensFrame.height / 2f)

        if (opticalField.isValid && opticalField.vectors.isNotEmpty()) {
            val minDispVector = opticalField.vectors.minByOrNull { sqrt(it.dx * it.dx + it.dy * it.dy) }
            if (minDispVector != null) {
                zeroDevX = minDispVector.refX
                zeroDevY = minDispVector.refY
            }
        }

        val centerRes = centerCalc.calculateCenter(
            lensCenterX = lensRegion?.centerX ?: (lensFrame.width / 2f),
            lensCenterY = lensRegion?.centerY ?: (lensFrame.height / 2f),
            zeroDeflectionX = zeroDevX,
            zeroDeflectionY = zeroDevY,
            scaleMmPerPx = calibration.scaleFactor
        )

        // Step 7: Horizontal & Vertical Prism via Prentice's Rule
        val measuredSphereVal = sphereResult.measuredSphere ?: 0.0
        val prismRes = prismCalc.calculatePrism(
            decentrationXMm = centerRes.xMm,
            decentrationYMm = centerRes.yMm,
            spherePower = measuredSphereVal,
            isRightEye = eye == Eye.RIGHT
        )

        // Step 8: Calculate REAL confidence scores from feature tracking quality & residual error
        val trackingRatio = if (opticalField.vectors.isNotEmpty()) min(1.0, opticalField.vectors.size / 30.0) else 0.0
        val sphConf = if (sphereResult.isValid) min(1.0, trackingRatio * sphereResult.confidence) else 0.0
        val cylConf = if (cylAxisResult.isValid) min(1.0, trackingRatio * cylAxisResult.fitR2) else 0.0
        val axisConf = if (cylAxisResult.isValid && (cylAxisResult.measuredCylinder ?: 0.0) != 0.0) min(1.0, cylAxisResult.fitR2) else 0.0
        val prismConf = if (sphereResult.isValid) min(1.0, centerRes.confidenceScore * trackingRatio) else 0.0
        val centerConf = if (opticalField.isValid) min(1.0, centerRes.confidenceScore) else 0.0

        val overallConfidence = if (sphereResult.isValid) {
            (sphConf + cylConf + axisConf + prismConf + centerConf) / 5.0
        } else {
            0.0
        }

        val confidenceBreakdown = ConfidenceBreakdown(
            alignment = centerConf,
            lighting = 0.90,
            patternClarity = trackingRatio,
            distortionFitR2 = cylAxisResult.fitR2,
            overall = overallConfidence
        )

        val status = when {
            !opticalField.isValid || !sphereResult.isValid -> MeasurementStatus.REJECTED
            overallConfidence >= 0.70 -> MeasurementStatus.COMPLETED
            else -> MeasurementStatus.UNCERTAIN
        }

        val rawData = MeasurementRawData(
            meridianData = cylAxisResult.meridianData,
            confidence = overallConfidence,
            uncertainty = sphereResult.uncertainty
        )

        return MeasurementResult(
            id = UUID.randomUUID().toString(),
            eye = eye,
            lensType = lensType,
            sphere = sphereResult.measuredSphere,
            cylinder = cylAxisResult.measuredCylinder,
            axis = cylAxisResult.measuredAxis,
            add = addDiopters,
            prismHorizontal = if (sphereResult.isValid) prismRes.horizontalPrism else null,
            prismVertical = if (sphereResult.isValid) prismRes.verticalPrism else null,
            opticalCenterX = if (sphereResult.isValid) centerRes.xMm else null,
            opticalCenterY = if (sphereResult.isValid) centerRes.yMm else null,
            confidence = overallConfidence,
            confidenceBreakdown = confidenceBreakdown,
            measurementStatus = status,
            calibrationVersion = calibration.version,
            deviceModel = calibration.deviceModel,
            rawData = rawData,
            timestamp = System.currentTimeMillis()
        )
    }

    override fun generatePowerMap(
        reference: ImageFrame,
        lensFrame: ImageFrame,
        calibration: CalibrationProfile
    ): PowerMap {
        val opticalField = visionEngine.computeDisplacementField(
            referenceFrame = reference,
            lensFrame = lensFrame,
            calibration = calibration,
            lensRegion = null,
            targetPattern = null
        )

        val gridDim = 10
        val powerValues = DoubleArray(gridDim * gridDim)

        if (opticalField.vectors.isNotEmpty()) {
            val stepX = opticalField.width / gridDim
            val stepY = opticalField.height / gridDim

            for (r in 0 until gridDim) {
                for (c in 0 until gridDim) {
                    val px = c * stepX + stepX / 2
                    val py = r * stepY + stepY / 2

                    val nearest = opticalField.vectors.minByOrNull {
                        val dx = it.refX - px
                        val dy = it.refY - py
                        dx * dx + dy * dy
                    }

                    if (nearest != null) {
                        val magPx = nearest.magnitude
                        val powerD = magPx * calibration.scaleFactor * 0.25
                        powerValues[r * gridDim + c] = powerD.toDouble()
                    }
                }
            }
        }

        return PowerMap(
            width = gridDim,
            height = gridDim,
            values = powerValues
        )
    }
}
