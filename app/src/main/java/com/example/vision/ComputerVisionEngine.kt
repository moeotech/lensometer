package com.example.vision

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

    override fun undistort(frame: ImageFrame, profile: CalibrationProfile): ImageFrame {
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

        // Map undistorted pixel coordinates (u, v) to distorted source pixel coordinates (u_d, v_d)
        for (v in 0 until h step 2) { // Step 2 optimization for mobile performance
            val xNorm = (v - cy) / fy
            for (u in 0 until w step 2) {
                val yNorm = (u - cx) / fx
                val r2 = xNorm * xNorm + yNorm * yNorm
                val r4 = r2 * r2
                val r6 = r4 * r2

                val radialFactor = 1.0 + k1 * r2 + k2 * r4 + k3 * r6
                val xDist = xNorm * radialFactor + (2 * p1 * xNorm * yNorm + p2 * (r2 + 2 * xNorm * xNorm))
                val yDist = yNorm * radialFactor + (p1 * (r2 + 2 * yNorm * yNorm) + 2 * p2 * xNorm * yNorm)

                val uDist = (cx + yDist * fx).toInt()
                val vDist = (cy + xDist * fy).toInt()

                if (uDist in 0 until w && vDist in 0 until h) {
                    val srcIdx = vDist * w + uDist
                    val dstIdx = v * w + u
                    if (srcIdx < src.size && dstIdx < dst.size) {
                        dst[dstIdx] = src[srcIdx]
                        if (u + 1 < w) dst[dstIdx + 1] = src[srcIdx]
                        if (v + 1 < h) dst[(v + 1) * w + u] = src[srcIdx]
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

            var detectedRadius = min(width, height) * 0.32f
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
        val width = frame.width
        val height = frame.height
        if (width <= 0 || height <= 0 || frame.data.isEmpty()) return null

        val data = frame.data
        val points = mutableListOf<Pair<Float, Float>>()

        val cols = 7
        val rows = 7
        val stepX = width / (cols + 1)
        val stepY = height / (rows + 1)

        for (r in 1..rows) {
            for (c in 1..cols) {
                val approxX = c * stepX
                val approxY = r * stepY

                var bestX = approxX.toFloat()
                var bestY = approxY.toFloat()
                var maxGrad = 0.0

                for (dy in -4..4) {
                    for (dx in -4..4) {
                        val px = approxX + dx
                        val py = approxY + dy

                        if (px in 2 until width - 2 && py in 2 until height - 2) {
                            val idx = py * width + px
                            val valL = (data[idx - 1].toInt() and 0xFF)
                            val valR = (data[idx + 1].toInt() and 0xFF)
                            val valU = (data[(py - 1) * width + px].toInt() and 0xFF)
                            val valD = (data[(py + 1) * width + px].toInt() and 0xFF)

                            val gx = abs(valR - valL)
                            val gy = abs(valD - valU)
                            val grad = (gx + gy).toDouble()

                            if (grad > maxGrad) {
                                maxGrad = grad
                                bestX = px.toFloat()
                                bestY = py.toFloat()
                            }
                        }
                    }
                }
                points.add(Pair(bestX, bestY))
            }
        }

        if (points.size < 12) return null

        val minX = points.minOf { it.first }
        val maxX = points.maxOf { it.first }
        val spanPx = (maxX - minX).toDouble()
        val scaleMmPerPx = if (spanPx > 10.0) 80.0 / spanPx else 0.082

        return ReferencePattern(
            detectedCols = cols,
            detectedRows = rows,
            markerPoints = points,
            scaleMmPerPx = scaleMmPerPx
        )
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
        // Undistort measurement frames if calibration profile exists
        val refUndistorted = calibration?.let { undistort(referenceFrame, it) } ?: referenceFrame
        val lensUndistorted = calibration?.let { undistort(lensFrame, it) } ?: lensFrame

        val refData = refUndistorted.data
        val lensData = lensUndistorted.data

        val w = lensFrame.width
        val h = lensFrame.height

        if (refData.isEmpty() || lensData.isEmpty()) {
            return MeasuredOpticalField(
                width = w, height = h, vectors = emptyList(),
                meanDx = 0.0, meanDy = 0.0, stdDevDx = 0.0, stdDevDy = 0.0,
                meanDisplacementPx = 0.0, maxDisplacementPx = 0.0, minDisplacementPx = 0.0,
                trackingConfidence = 0.0, validityScore = 0.0, isValid = false
            )
        }

        val pattern = targetPattern ?: detectReference(refUndistorted)
        val refPoints = pattern?.markerPoints ?: emptyList()

        if (refPoints.isEmpty()) {
            return MeasuredOpticalField(
                width = w, height = h, vectors = emptyList(),
                meanDx = 0.0, meanDy = 0.0, stdDevDx = 0.0, stdDevDy = 0.0,
                meanDisplacementPx = 0.0, maxDisplacementPx = 0.0, minDisplacementPx = 0.0,
                trackingConfidence = 0.0, validityScore = 0.0, isValid = false
            )
        }

        val cX = lensRegion?.centerX ?: (w / 2f)
        val cY = lensRegion?.centerY ?: (h / 2f)
        val maxR = lensRegion?.radiusX ?: (min(w, h) * 0.40f)

        val vectors = mutableListOf<DisplacementVector>()
        val searchRadius = 24

        for (pt in refPoints) {
            val rx = pt.first
            val ry = pt.second

            val distFromCenter = sqrt((rx - cX) * (rx - cX) + (ry - cY) * (ry - cY))
            val isInsideLens = distFromCenter <= maxR

            var bestDx = 0f
            var bestDy = 0f
            var minDiff = Double.MAX_VALUE

            val refXInt = rx.toInt()
            val refYInt = ry.toInt()

            if (refXInt in 5 until w - 5 && refYInt in 5 until h - 5) {
                val refVal = (refData[refYInt * w + refXInt].toInt() and 0xFF)

                for (dy in -searchRadius..searchRadius step 2) {
                    for (dx in -searchRadius..searchRadius step 2) {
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

                val dx = bestDx
                val dy = bestDy
                val conf = max(0.0, min(1.0, 1.0 - (minDiff / 255.0)))

                vectors.add(
                    DisplacementVector(
                        refX = rx,
                        refY = ry,
                        obsX = rx + dx,
                        obsY = ry + dy,
                        dx = dx,
                        dy = dy,
                        confidence = conf,
                        isValid = isInsideLens && conf > 0.35
                    )
                )
            }
        }

        val validVectors = vectors.filter { it.isValid }

        if (validVectors.isEmpty()) {
            return MeasuredOpticalField(
                width = w, height = h, vectors = vectors,
                meanDx = 0.0, meanDy = 0.0, stdDevDx = 0.0, stdDevDy = 0.0,
                meanDisplacementPx = 0.0, maxDisplacementPx = 0.0, minDisplacementPx = 0.0,
                trackingConfidence = 0.0, validityScore = 0.0, isValid = false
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
        val maxDisp = magList.maxOrNull() ?: 0.0
        val minDisp = magList.minOrNull() ?: 0.0

        val meanConf = validVectors.map { it.confidence }.average()
        val validityScore = (validVectors.size.toDouble() / refPoints.size.toDouble()).coerceIn(0.0, 1.0)

        return MeasuredOpticalField(
            width = w,
            height = h,
            vectors = vectors,
            meanDx = meanDx,
            meanDy = meanDy,
            stdDevDx = stdDevDx,
            stdDevDy = stdDevDy,
            meanDisplacementPx = meanDisp,
            maxDisplacementPx = maxDisp,
            minDisplacementPx = minDisp,
            trackingConfidence = meanConf,
            validityScore = validityScore,
            isValid = validityScore >= 0.20 && validVectors.size >= 8
        )
    }
}
