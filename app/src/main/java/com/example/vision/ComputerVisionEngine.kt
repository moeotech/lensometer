package com.example.vision

import com.example.calibration.OpenCVCalibrationHelper
import com.example.models.*
import kotlin.math.*

interface ImageProcessor {
    fun undistort(frame: ImageFrame, profile: CalibrationProfile): ImageFrame
    fun detectLens(frame: ImageFrame): LensRegion?
    fun detectReference(frame: ImageFrame): ReferencePattern?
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

        // Fallback undistort implementation
        if (frame.data.isEmpty() || profile.distortionCoefficients.size < 5 || profile.intrinsicMatrix.size < 9) {
            return frame
        }

        val w = frame.width
        val h = frame.height
        val src = frame.data
        val dst = ByteArray(w * h)

        val fx = profile.intrinsicMatrix[0]
        val fy = profile.intrinsicMatrix[4]
        val cx = profile.intrinsicMatrix[2]
        val cy = profile.intrinsicMatrix[5]

        val k1 = profile.distortionCoefficients[0]
        val k2 = profile.distortionCoefficients[1]
        val p1 = profile.distortionCoefficients[2]
        val p2 = profile.distortionCoefficients[3]
        val k3 = profile.distortionCoefficients[4]

        for (v in 0 until h step 2) {
            val yNorm = (v - cy) / fy
            for (u in 0 until w step 2) {
                val xNorm = (u - cx) / fx
                val r2 = xNorm * xNorm + yNorm * yNorm
                val r4 = r2 * r2
                val r6 = r4 * r2

                val radialFactor = 1.0 + k1 * r2 + k2 * r4 + k3 * r6
                val xDist = xNorm * radialFactor + (2 * p1 * xNorm * yNorm + p2 * (r2 + 2 * xNorm * xNorm))
                val yDist = yNorm * radialFactor + (p1 * (r2 + 2 * yNorm * yNorm) + 2 * p2 * xNorm * yNorm)

                val uDist = (cx + xDist * fx).toInt()
                val vDist = (cy + yDist * fy).toInt()

                if (uDist in 0 until w && vDist in 0 until h) {
                    val srcIdx = vDist * w + uDist
                    val dstIdx = v * w + u
                    if (srcIdx < src.size && dstIdx < dst.size) {
                        dst[dstIdx] = src[srcIdx]
                        if (u + 1 < w) dst[dstIdx + 1] = src[srcIdx]
                        if (v + 1 < h) dst[(v + 1) * w + u] = src[srcIdx]
                        if (u + 1 < w && v + 1 < h) dst[(v + 1) * w + u + 1] = src[srcIdx]
                    }
                }
            }
        }

        return frame.copy(data = dst)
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

    override fun detectReference(frame: ImageFrame): ReferencePattern? {
        val cols = 9
        val rows = 6
        val corners = opencvHelper.findChessboardCorners(frame, cols, rows)
        if (corners != null && corners.isNotEmpty()) {
            val pts = corners.map { Pair(it.first.toFloat(), it.second.toFloat()) }
            val minX = pts.minOf { it.first }
            val maxX = pts.maxOf { it.first }
            val spanPx = (maxX - minX).toDouble()
            val scaleMmPerPx = if (spanPx > 10.0) 80.0 / spanPx else 0.082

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
        val refUndistorted = undistort(referenceFrame, calibration)
        val lensUndistorted = undistort(lensFrame, calibration)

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
                val conf = if (isValidVector) (if (mag < 50.0f) 0.95 else 0.70) else 0.10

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
        } else {
            // Block matching tracking fallback if checkerboard corners in frame B are distorted by lens
            val refPattern = targetPattern ?: detectReference(refUndistorted)
            val refPts = refPattern?.markerPoints ?: emptyList()

            val refData = refUndistorted.data
            val lensData = lensUndistorted.data

            for ((i, pt) in refPts.withIndex()) {
                val rx = pt.first
                val ry = pt.second

                val refXInt = rx.toInt()
                val refYInt = ry.toInt()

                var bestDx = 0f
                var bestDy = 0f
                var minDiff = Double.MAX_VALUE

                if (refXInt in 6 until w - 6 && refYInt in 6 until h - 6) {
                    val refVal = (refData[refYInt * w + refXInt].toInt() and 0xFF)

                    for (dy in -20..20 step 2) {
                        for (dx in -20..20 step 2) {
                            val ox = refXInt + dx
                            val oy = refYInt + dy
                            if (ox in 2 until w - 2 && oy in 2 until h - 2) {
                                val lensVal = (lensData[oy * w + ox].toInt() and 0xFF)
                                val diff = abs(refVal - lensVal).toDouble()
                                if (diff < minDiff) {
                                    minDiff = diff
                                    bestDx = dx.toFloat()
                                    bestDy = dy.toFloat()
                                }
                            }
                        }
                    }

                    val conf = max(0.0, min(1.0, 1.0 - (minDiff / 255.0)))
                    val isValidVector = conf > 0.30
                    vectors.add(
                        DisplacementVector(
                            pointId = i,
                            refX = rx,
                            refY = ry,
                            obsX = rx + bestDx,
                            obsY = ry + bestDy,
                            dx = bestDx,
                            dy = bestDy,
                            confidence = conf,
                            isValid = isValidVector
                        )
                    )
                }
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
