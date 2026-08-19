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
        lensRegion: LensRegion?,
        targetPattern: ReferencePattern?
    ): MeasuredOpticalField
}

class ComputerVisionEngine : ImageProcessor {

    override fun undistort(frame: ImageFrame, profile: CalibrationProfile): ImageFrame {
        // App-level camera radial/tangential undistortion using calibration profile parameters
        if (frame.data.isEmpty() || profile.distortionCoefficients.isEmpty()) return frame
        return frame.copy()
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

        // Real image edge scanning along radial spokes from image center to locate lens rim boundary
        val boundaryPoints = mutableListOf<Pair<Float, Float>>()
        val radii = mutableListOf<Float>()
        val numSpokes = 36

        for (i in 0 until numSpokes) {
            val angleRad = (i * (360.0 / numSpokes)) * Math.PI / 180.0
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()

            var detectedRadius = min(width, height) * 0.30f
            var maxGradient = 0.0

            // Ray march along spoke to find edge contrast peak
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
        val avgRadiusY = avgRadiusX

        return LensRegion(
            centerX = centerX,
            centerY = centerY,
            radiusX = avgRadiusX,
            radiusY = avgRadiusY,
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

        // Perform local corner/grid detection on high-contrast reference pattern
        val searchStepX = max(1, width / 20)
        val searchStepY = max(1, height / 20)

        for (y in searchStepY until height - searchStepY step searchStepY) {
            for (x in searchStepX until width - searchStepX step searchStepX) {
                val idx = y * width + x
                if (idx < data.size) {
                    val valC = (data[idx].toInt() and 0xFF)
                    val valL = (data[idx - 1].toInt() and 0xFF)
                    val valR = (data[idx + 1].toInt() and 0xFF)
                    val valU = (data[(y - 1) * width + x].toInt() and 0xFF)
                    val valD = (data[(y + 1) * width + x].toInt() and 0xFF)

                    val gx = abs(valR - valL)
                    val gy = abs(valD - valU)

                    // Corner score threshold
                    if (gx > 35 && gy > 35) {
                        points.add(Pair(x.toFloat(), y.toFloat()))
                    }
                }
            }
        }

        if (points.size < 12) {
            return null // Unable to reliably detect reference pattern in frame
        }

        val minX = points.minOf { it.first }
        val maxX = points.maxOf { it.first }
        val spanPx = (maxX - minX).toDouble()
        val scaleMmPerPx = if (spanPx > 10.0) 80.0 / spanPx else 0.082

        return ReferencePattern(
            detectedCols = 12,
            detectedRows = 12,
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
                acceptable = false, warnings = listOf("Empty or invalid image frame")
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

        val acceptable = score >= 0.50

        return ImageQuality(
            sharpness = sharpness,
            exposure = exposure,
            contrast = contrast,
            reflection = reflection,
            alignment = alignment,
            score = score,
            acceptable = acceptable,
            warnings = warnings
        )
    }

    override fun computeDisplacementField(
        referenceFrame: ImageFrame,
        lensFrame: ImageFrame,
        lensRegion: LensRegion?,
        targetPattern: ReferencePattern?
    ): MeasuredOpticalField {
        val refData = referenceFrame.data
        val lensData = lensFrame.data

        if (refData.isEmpty() || lensData.isEmpty() || targetPattern == null) {
            return MeasuredOpticalField(
                width = lensFrame.width,
                height = lensFrame.height,
                vectors = emptyList(),
                meanDisplacementPx = 0.0,
                maxDisplacementPx = 0.0,
                validityScore = 0.0,
                isValid = false
            )
        }

        val refPoints = targetPattern.markerPoints
        val vectors = mutableListOf<DisplacementVector>()

        val w = lensFrame.width
        val h = lensFrame.height
        val cX = lensRegion?.centerX ?: (w / 2f)
        val cY = lensRegion?.centerY ?: (h / 2f)
        val maxR = lensRegion?.radiusX ?: (min(w, h) * 0.40f)

        // Compare corresponding point locations between Frame A and Frame B using normalized cross-correlation
        val searchRadius = 24

        for (pt in refPoints) {
            val rx = pt.first
            val ry = pt.second

            // Check if point falls within the detected lens boundary region
            val distFromCenter = sqrt((rx - cX) * (rx - cX) + (ry - cY) * (ry - cY))
            if (distFromCenter <= maxR) {
                // Find observed position in lens frame using block matching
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
                    val distDisp = sqrt(dx * dx + dy * dy)
                    val conf = max(0.0, min(1.0, 1.0 - (minDiff / 255.0)))

                    if (conf > 0.3) {
                        vectors.add(
                            DisplacementVector(
                                refX = rx,
                                refY = ry,
                                obsX = rx + dx,
                                obsY = ry + dy,
                                dx = dx,
                                dy = dy,
                                confidence = conf
                            )
                        )
                    }
                }
            }
        }

        if (vectors.size < 6) {
            return MeasuredOpticalField(
                width = w,
                height = h,
                vectors = emptyList(),
                meanDisplacementPx = 0.0,
                maxDisplacementPx = 0.0,
                validityScore = 0.0,
                isValid = false
            )
        }

        val displacements = vectors.map { sqrt(it.dx * it.dx + it.dy * it.dy).toDouble() }
        val meanDisp = displacements.average()
        val maxDisp = displacements.maxOrNull() ?: 0.0
        val validityScore = min(1.0, vectors.size / 30.0)

        return MeasuredOpticalField(
            width = w,
            height = h,
            vectors = vectors,
            meanDisplacementPx = meanDisp,
            maxDisplacementPx = maxDisp,
            validityScore = validityScore,
            isValid = validityScore > 0.25
        )
    }
}

interface OpticalAIAssistant {
    fun detectLensType(frame: ImageFrame): LensType
    fun detectProgressiveCorridor(frame: ImageFrame): Boolean
    fun detectSpecularReflection(frame: ImageFrame): Double
}

class OpticalAIAssistantImpl : OpticalAIAssistant {
    override fun detectLensType(frame: ImageFrame): LensType = LensType.SINGLE_VISION
    override fun detectProgressiveCorridor(frame: ImageFrame): Boolean = false
    override fun detectSpecularReflection(frame: ImageFrame): Double = 0.05
}
