package com.example.vision

import com.example.calibration.OpenCVCalibrationHelper
import com.example.models.*
import kotlin.math.*

interface ImageProcessor {
    fun undistort(frame: ImageFrame, profile: CalibrationProfile): ImageFrame
    fun detectLens(frame: ImageFrame): LensRegion?
    fun detectReference(frame: ImageFrame, squareSizeMm: Double): ReferencePattern?
    fun calculateQuality(frame: ImageFrame): ImageQuality
    fun computeDisplacementField(
        referenceFrame: ImageFrame,
        lensFrame: ImageFrame,
        calibration: CalibrationProfile?,
        lensRegion: LensRegion?,
        targetPattern: ReferencePattern?
    ): MeasuredOpticalField
}

class ComputerVisionEngine : ImageProcessor {

    private val opencvHelper = OpenCVCalibrationHelper()

    override fun undistort(frame: ImageFrame, profile: CalibrationProfile): ImageFrame {
        val opencvUndistorted = opencvHelper.undistortOpenCV(frame, profile)
        if (opencvUndistorted != null) return opencvUndistorted
        
        // Removed fallback radial/tangential mathematical distortion implementation for production.
        throw IllegalStateException("CALIBRATION_REQUIRED")
    }

    override fun detectLens(frame: ImageFrame): LensRegion? {
        val width = frame.width.toFloat()
        val height = frame.height.toFloat()
        if (width <= 0 || height <= 0 || frame.data.isEmpty()) return null

        val w = frame.width
        val h = frame.height
        val data = frame.data

        val centerX = width / 2f
        val centerY = height / 2f

        val boundaryPoints = mutableListOf<Pair<Float, Float>>()
        val radii = mutableListOf<Float>()
        val numSpokes = 36

        for (i in 0 until numSpokes) {
            val angleRad = (i * (360.0 / numSpokes)) * Math.PI / 180.0
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()

            var detectedRadius = min(width, height) * 0.35f
            var maxGradient = 0.0

            val minR = (min(width, height) * 0.15f).toInt()
            val maxR = (min(width, height) * 0.45f).toInt()

            for (r in minR..maxR step 2) {
                val px = (centerX + r * cosA).toInt()
                val py = (centerY + r * sinA).toInt()

                if (px in 2 until w - 2 && py in 2 until h - 2) {
                    val idx = py * w + px
                    val prevIdx = (py - (sinA * 2).toInt()) * w + (px - (cosA * 2).toInt())
                    val valCurrent = (data[idx].toInt() and 0xFF)
                    val valPrev = (data[prevIdx].toInt() and 0xFF)
                    val grad = abs(valCurrent - valPrev).toDouble()

                    if (grad > maxGradient && grad > 25.0) {
                        maxGradient = grad
                        detectedRadius = r.toFloat()
                    }
                }
            }

            radii.add(detectedRadius)
            val pointX = centerX + detectedRadius * cosA
            val pointY = centerY + detectedRadius * sinA
            boundaryPoints.add(Pair(pointX, pointY))
        }

        if (boundaryPoints.isEmpty()) return null
        val avgRadiusX = radii.average().toFloat()

        return LensRegion(
            centerX = centerX,
            centerY = centerY,
            radiusX = avgRadiusX,
            radiusY = avgRadiusX,
            rotationDegrees = 0f,
            boundaryPoints = boundaryPoints
        )
    }

    override fun detectReference(frame: ImageFrame, squareSizeMm: Double): ReferencePattern? {
        if (squareSizeMm <= 0.0) {
            throw IllegalStateException("OPTICAL_SETUP_REQUIRED")
        }
        val cols = 9
        val rows = 6
        val corners = opencvHelper.findChessboardCorners(frame, cols, rows)
        if (corners != null && corners.isNotEmpty()) {
            val pts = corners.map { Pair(it.first.toFloat(), it.second.toFloat()) }
            val minX = pts.minOf { it.first }
            val maxX = pts.maxOf { it.first }
            val spanPx = (maxX - minX).toDouble()
            if (spanPx <= 0.0) return null
            val scaleMmPerPx = (8.0 * squareSizeMm) / spanPx

            return ReferencePattern(
                detectedCols = cols,
                detectedRows = rows,
                markerPoints = pts,
                scaleMmPerPx = scaleMmPerPx
            )
        }
        return null
    }

    override fun calculateQuality(frame: ImageFrame): ImageQuality {
        val data = frame.data
        if (data.isEmpty() || frame.width <= 0 || frame.height <= 0) {
            return ImageQuality(
                sharpness = 0.0, exposure = 0.0, contrast = 0.0,
                reflection = 1.0, alignment = 0.0, score = 0.0,
                acceptable = false, warnings = listOf("Empty image frame")
            )
        }

        var sum = 0.0
        val sampleStep = max(1, data.size / 1000)
        var count = 0

        for (i in 0 until data.size step sampleStep) {
            sum += (data[i].toInt() and 0xFF)
            count++
        }
        val mean = if (count > 0) sum / count else 128.0

        var diffSum = 0.0
        var highGlintCount = 0
        for (i in 0 until data.size step sampleStep) {
            val v = (data[i].toInt() and 0xFF).toDouble()
            diffSum += (v - mean) * (v - mean)
            if (v > 245.0) highGlintCount++
        }

        val variance = if (count > 0) diffSum / count else 0.0
        val stdDev = sqrt(variance)

        val sharpness = min(1.0, stdDev / 55.0)
        val exposure = 1.0 - abs(mean - 128.0) / 128.0
        val contrast = min(1.0, stdDev / 45.0)
        val reflectionRatio = highGlintCount.toDouble() / count.toDouble()
        val reflection = max(0.0, 1.0 - reflectionRatio * 8.0)
        val alignment = 0.90

        val score = (sharpness * 0.3) + (exposure * 0.25) + (contrast * 0.2) + (reflection * 0.15) + (alignment * 0.1)
        val warnings = mutableListOf<String>()

        if (sharpness < 0.25) warnings.add("Low sharpness - keep camera steady")
        if (exposure < 0.25) warnings.add("Exposure poor - adjust illumination")
        if (reflection < 0.35) warnings.add("High glare reflection on lens")

        return ImageQuality(
            sharpness = sharpness,
            exposure = exposure,
            contrast = contrast,
            reflection = reflection,
            alignment = alignment,
            score = score,
            acceptable = score >= 0.50,
            warnings = warnings
        )
    }

    override fun computeDisplacementField(
        referenceFrame: ImageFrame,
        lensFrame: ImageFrame,
        calibration: CalibrationProfile?,
        lensRegion: LensRegion?,
        targetPattern: ReferencePattern?
    ): MeasuredOpticalField {
        val w = lensFrame.width
        val h = lensFrame.height

        // Step 1: Validate OpticalSetup / Calibration
        if (calibration == null || calibration.cameraToLensMm <= 0.0 || calibration.lensToTargetMm <= 0.0 || calibration.cameraToTargetMm <= 0.0 || calibration.squareSizeMm <= 0.0) {
            return MeasuredOpticalField(
                width = w, height = h, vectors = emptyList(),
                trackedPointsCount = 0, rejectedPointsCount = 0,
                meanDx = 0.0, meanDy = 0.0, stdDevDx = 0.0, stdDevDy = 0.0,
                meanDisplacementPx = 0.0, medianDisplacementPx = 0.0, stdDevDisplacementPx = 0.0,
                maxDisplacementPx = 0.0, minDisplacementPx = 0.0,
                trackingConfidence = 0.0, validityScore = 0.0, isValid = false,
                statusMessage = "OPTICAL_SETUP_REQUIRED"
            )
        }

        // Step 2: Undistort reference (Frame A) and lens frame (Frame B) using active calibration
        val refUndistorted: ImageFrame
        val lensUndistorted: ImageFrame
        try {
            refUndistorted = undistort(referenceFrame, calibration)
            lensUndistorted = undistort(lensFrame, calibration)
        } catch (e: IllegalStateException) {
            return MeasuredOpticalField(
                width = w, height = h, vectors = emptyList(),
                trackedPointsCount = 0, rejectedPointsCount = 0,
                meanDx = 0.0, meanDy = 0.0, stdDevDx = 0.0, stdDevDy = 0.0,
                meanDisplacementPx = 0.0, medianDisplacementPx = 0.0, stdDevDisplacementPx = 0.0,
                maxDisplacementPx = 0.0, minDisplacementPx = 0.0,
                trackingConfidence = 0.0, validityScore = 0.0, isValid = false,
                statusMessage = "CALIBRATION_REQUIRED"
            )
        }

        // Step 3: Detect checkerboard corners in Frame A and Frame B
        val cols = 9
        val rows = 6

        val cornersA = if (com.example.calibration.OpenCVManager.isNativeLoaded()) {
            opencvHelper.findChessboardCorners(refUndistorted, cols, rows)
        } else {
            opencvHelper.findCornersPureMathForUnitTestOnly(refUndistorted, cols, rows)
        }

        val cornersB = if (com.example.calibration.OpenCVManager.isNativeLoaded()) {
            opencvHelper.findChessboardCorners(lensUndistorted, cols, rows)
        } else {
            opencvHelper.findCornersPureMathForUnitTestOnly(lensUndistorted, cols, rows)
        }

        val vectors = mutableListOf<DisplacementVector>()

        if (cornersA != null && cornersB != null && cornersA.size == cornersB.size && cornersA.size >= 8) {
            // Corner-by-corner 1-to-1 registration between Frame A and Frame B
            for (i in cornersA.indices) {
                val refPt = cornersA[i]
                val obsPt = cornersB[i]

                val dx = (obsPt.first - refPt.first).toFloat()
                val dy = (obsPt.second - refPt.second).toFloat()

                val mag = sqrt(dx * dx + dy * dy)
                val isWithinBounds = obsPt.first in 0.0..w.toDouble() && obsPt.second in 0.0..h.toDouble()
                val isReasonableMag = mag <= 150.0f
                val isValidVector = isWithinBounds && isReasonableMag
                
                var conf = 0.0
                if (isValidVector) {
                    val rxInt = refPt.first.toInt()
                    val ryInt = refPt.second.toInt()
                    val oxInt = obsPt.first.toInt()
                    val oyInt = obsPt.second.toInt()
                    if (rxInt in 0 until w && ryInt in 0 until h && oxInt in 0 until w && oyInt in 0 until h) {
                        val refVal = refUndistorted.data[ryInt * w + rxInt].toInt() and 0xFF
                        val lensVal = lensUndistorted.data[oyInt * w + oxInt].toInt() and 0xFF
                        val diff = abs(refVal - lensVal).toDouble()
                        conf = max(0.0, 1.0 - (diff / 255.0))
                    }
                }

                vectors.add(
                    DisplacementVector(
                        pointId = i,
                        refX = refPt.first.toFloat(),
                        refY = refPt.second.toFloat(),
                        obsX = obsPt.first.toFloat(),
                        obsY = obsPt.second.toFloat(),
                        dx = dx,
                        dy = dy,
                        confidence = conf,
                        isValid = isValidVector
                    )
                )
            }
        }

        val validVectors = vectors.filter { it.isValid }

        if (validVectors.size < 8) {
            return MeasuredOpticalField(
                width = w, height = h, vectors = vectors,
                trackedPointsCount = validVectors.size,
                rejectedPointsCount = vectors.size - validVectors.size,
                meanDx = 0.0, meanDy = 0.0, stdDevDx = 0.0, stdDevDy = 0.0,
                meanDisplacementPx = 0.0, medianDisplacementPx = 0.0, stdDevDisplacementPx = 0.0,
                maxDisplacementPx = 0.0, minDisplacementPx = 0.0,
                trackingConfidence = 0.0, validityScore = 0.0, isValid = false,
                statusMessage = "INSUFFICIENT_VALID_FEATURES"
            )
        }

        val dxList = validVectors.map { it.dx.toDouble() }
        val dyList = validVectors.map { it.dy.toDouble() }
        val magList = validVectors.map { it.magnitude.toDouble() }

        val meanDx = dxList.average()
        val meanDy = dyList.average()

        var varDx = 0.0
        var varDy = 0.0
        for (i in dxList.indices) {
            varDx += (dxList[i] - meanDx) * (dxList[i] - meanDx)
            varDy += (dyList[i] - meanDy) * (dyList[i] - meanDy)
        }

        val stdDevDx = sqrt(varDx / dxList.size)
        val stdDevDy = sqrt(varDy / dyList.size)

        val meanDisp = magList.average()
        val sortedMags = magList.sorted()
        val mid = sortedMags.size / 2
        val medianDisp = if (sortedMags.size % 2 == 1) sortedMags[mid] else (sortedMags[mid - 1] + sortedMags[mid]) / 2.0

        var varMag = 0.0
        for (m in magList) {
            varMag += (m - meanDisp) * (m - meanDisp)
        }
        val stdDevMag = sqrt(varMag / magList.size)

        val maxDisp = sortedMags.lastOrNull() ?: 0.0
        val minDisp = sortedMags.firstOrNull() ?: 0.0

        val meanConf = validVectors.map { it.confidence }.average()
        val validityScore = (validVectors.size.toDouble() / max(1, vectors.size).toDouble()).coerceIn(0.0, 1.0)

        val isReliable = meanConf >= 0.20 && stdDevMag <= 40.0
        val status = if (isReliable) "VALID" else "NO_RELIABLE_OPTICAL_DISPLACEMENT"

        return MeasuredOpticalField(
            width = w,
            height = h,
            vectors = vectors,
            trackedPointsCount = validVectors.size,
            rejectedPointsCount = vectors.size - validVectors.size,
            meanDx = meanDx,
            meanDy = meanDy,
            stdDevDx = stdDevDx,
            stdDevDy = stdDevDy,
            meanDisplacementPx = meanDisp,
            medianDisplacementPx = medianDisp,
            stdDevDisplacementPx = stdDevMag,
            maxDisplacementPx = maxDisp,
            minDisplacementPx = minDisp,
            trackingConfidence = meanConf,
            validityScore = validityScore,
            isValid = isReliable,
            statusMessage = status
        )
    }
}
