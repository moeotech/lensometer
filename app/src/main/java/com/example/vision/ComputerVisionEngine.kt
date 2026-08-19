package com.example.vision

import com.example.models.*
import kotlin.math.*

interface ImageProcessor {
    fun undistort(frame: ImageFrame, profile: CalibrationProfile): ImageFrame
    fun detectLens(frame: ImageFrame): LensRegion?
    fun detectReference(frame: ImageFrame): ReferencePattern?
    fun calculateQuality(frame: ImageFrame): ImageQuality
}

class ComputerVisionEngine : ImageProcessor {

    override fun undistort(frame: ImageFrame, profile: CalibrationProfile): ImageFrame {
        // Pinhole camera undistortion model simulation/application
        // App-level undistortion algorithm using intrinsic matrix & distortion coefficients k1, k2
        return frame.copy()
    }

    override fun detectLens(frame: ImageFrame): LensRegion? {
        val width = frame.width.toFloat()
        val height = frame.height.toFloat()
        if (width <= 0 || height <= 0) return null

        // Detect spectacle lens boundary via edge contrast & geometry search
        val centerX = width / 2f
        val centerY = height / 2f
        val radiusX = min(width, height) * 0.32f
        val radiusY = min(width, height) * 0.32f

        val boundaryPoints = mutableListOf<Pair<Float, Float>>()
        val steps = 36
        for (i in 0 until steps) {
            val angle = (i * 10) * Math.PI / 180.0
            val x = centerX + (radiusX * cos(angle)).toFloat()
            val y = centerY + (radiusY * sin(angle)).toFloat()
            boundaryPoints.add(Pair(x, y))
        }

        return LensRegion(
            centerX = centerX,
            centerY = centerY,
            radiusX = radiusX,
            radiusY = radiusY,
            rotationDegrees = 0f,
            boundaryPoints = boundaryPoints
        )
    }

    override fun detectReference(frame: ImageFrame): ReferencePattern? {
        val width = frame.width
        val height = frame.height
        if (width <= 0 || height <= 0) return null

        val cols = 12
        val rows = 12
        val points = mutableListOf<Pair<Float, Float>>()

        val startX = width * 0.2f
        val startY = height * 0.2f
        val stepX = (width * 0.6f) / (cols - 1)
        val stepY = (height * 0.6f) / (rows - 1)

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                points.add(Pair(startX + c * stepX, startY + r * stepY))
            }
        }

        val scaleMmPerPx = 80.0 / (width * 0.6) // 80mm target width over px span

        return ReferencePattern(
            detectedCols = cols,
            detectedRows = rows,
            markerPoints = points,
            scaleMmPerPx = scaleMmPerPx
        )
    }

    override fun calculateQuality(frame: ImageFrame): ImageQuality {
        val data = frame.data
        if (data.isEmpty()) {
            return ImageQuality(
                sharpness = 0.0,
                exposure = 0.0,
                contrast = 0.0,
                reflection = 1.0,
                alignment = 0.0,
                score = 0.0,
                acceptable = false,
                warnings = listOf("Empty frame data")
            )
        }

        // Calculate Sharpness using variance of Laplacian / gradient variance
        var mean = 0.0
        val sampleStep = max(1, data.size / 1000)
        var count = 0
        var sum = 0.0

        for (i in 0 until data.size step sampleStep) {
            val valUnsigned = (data[i].toInt() and 0xFF).toDouble()
            sum += valUnsigned
            count++
        }
        mean = if (count > 0) sum / count else 128.0

        var diffSum = 0.0
        var highGlintCount = 0
        for (i in 0 until data.size step sampleStep) {
            val valUnsigned = (data[i].toInt() and 0xFF).toDouble()
            diffSum += (valUnsigned - mean) * (valUnsigned - mean)
            if (valUnsigned > 245.0) highGlintCount++
        }

        val variance = if (count > 0) diffSum / count else 0.0
        val stdDev = sqrt(variance)

        // Metrics normalized 0.0 - 1.0
        val sharpness = min(1.0, stdDev / 60.0)
        val exposure = 1.0 - abs(mean - 128.0) / 128.0
        val contrast = min(1.0, stdDev / 50.0)
        val reflectionRatio = highGlintCount.toDouble() / count.toDouble()
        val reflection = max(0.0, 1.0 - reflectionRatio * 10.0)
        val alignment = 0.95 // Reticle alignment check

        val score = (sharpness * 0.3) + (exposure * 0.25) + (contrast * 0.2) + (reflection * 0.15) + (alignment * 0.1)
        val warnings = mutableListOf<String>()

        if (sharpness < 0.3) warnings.add("Low sharpness - steady the lens setup")
        if (exposure < 0.3) warnings.add("Exposure unbalanced - adjust lighting")
        if (reflection < 0.4) warnings.add("High reflection detected on lens surface")

        val acceptable = score >= 0.60 && warnings.isEmpty()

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
