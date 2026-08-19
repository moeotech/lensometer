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
        val refPattern = visionEngine.detectReference(reference)
        val quality = visionEngine.calculateQuality(lensFrame)

        // Step 2: Compute actual image-based displacement field (Frame A vs Frame B)
        val opticalField = visionEngine.computeDisplacementField(
            referenceFrame = reference,
            lensFrame = lensFrame,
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

        // Step 5: ADD Measurement (UNKNOWN / null unless reliable bifocal segment detected)
        val addDiopters: Double? = null // UNKNOWN - fake fixed 1.50 ADD removed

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
            sphereConfidence = sphConf,
            cylinderConfidence = cylConf,
            axisConfidence = axisConf,
            prismConfidence = prismConf,
            centerConfidence = centerConf
        )

        val status = when {
            !opticalField.isValid || !sphereResult.isValid -> MeasurementStatus.REJECTED
            overallConfidence >= 0.70 -> MeasurementStatus.COMPLETED
            else -> MeasurementStatus.UNCERTAIN
        }

        val rawData = MeasurementRawData(
            id = UUID.randomUUID().toString(),
            calibrationId = calibration.id,
            cameraModel = calibration.deviceModel,
            frameWidth = lensFrame.width,
            frameHeight = lensFrame.height,
            referencePointsCount = refPattern?.markerPoints?.size ?: 0,
            lensPointsCount = lensRegion?.boundaryPoints?.size ?: 0,
            displacementVectorsCount = opticalField.vectors.size,
            meridianMeasurements = cylAxisResult.meridianData,
            meanResidualError = sphereResult.uncertainty,
            processingVersion = "EXPERIMENTAL_V2_REAL"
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
        val lensRegion = visionEngine.detectLens(lensFrame)
        val refPattern = visionEngine.detectReference(reference)

        val field = visionEngine.computeDisplacementField(
            referenceFrame = reference,
            lensFrame = lensFrame,
            lensRegion = lensRegion,
            targetPattern = refPattern
        )

        if (!field.isValid || field.vectors.size < 10) {
            return PowerMap(width = 0, height = 0, values = arrayOf(), isAvailable = false)
        }

        val gridSize = 10
        val grid = Array(gridSize) { DoubleArray(gridSize) }
        val counts = Array(gridSize) { IntArray(gridSize) }

        val setup = OpticalSetup()
        val dTLMeters = setup.targetToLensMm / 1000.0
        val w = field.width.toDouble()
        val h = field.height.toDouble()

        for (v in field.vectors) {
            val c = ((v.refX / w) * gridSize).toInt().coerceIn(0, gridSize - 1)
            val r = ((v.refY / h) * gridSize).toInt().coerceIn(0, gridSize - 1)

            val rx = v.refX - (w / 2.0)
            val ry = v.refY - (h / 2.0)
            val rPx = sqrt(rx * rx + ry * ry)

            if (rPx > 15.0) {
                val rUnitX = rx / rPx
                val rUnitY = ry / rPx
                val deltaRadPx = (v.dx * rUnitX + v.dy * rUnitY)
                val p = deltaRadPx / (rPx * dTLMeters)
                if (p.isFinite() && abs(p) < 25.0) {
                    grid[r][c] += p
                    counts[r][c]++
                }
            }
        }

        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                grid[r][c] = if (counts[r][c] > 0) grid[r][c] / counts[r][c] else 0.0
            }
        }

        return PowerMap(width = gridSize, height = gridSize, values = grid, isAvailable = true)
    }
}
