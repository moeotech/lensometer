package com.example.calibration

import com.example.models.ImageFrame
import kotlin.math.cos
import kotlin.math.sin

class CheckerboardGenerator {

    /**
     * Generates a synthetic grayscale checkerboard ImageFrame for testing calibration and displacement pipelines.
     */
    fun generateFrame(
        cols: Int = 9,
        rows: Int = 6,
        squareSizePx: Int = 30,
        width: Int = 640,
        height: Int = 480,
        shiftX: Double = 0.0,
        shiftY: Double = 0.0,
        rotationDeg: Double = 0.0
    ): ImageFrame {
        val bytes = ByteArray(width * height) { 200.toByte() } // default light gray background

        val startX = (width - (cols + 1) * squareSizePx) / 2.0 + shiftX
        val startY = (height - (rows + 1) * squareSizePx) / 2.0 + shiftY

        val rad = Math.toRadians(rotationDeg)
        val cosA = cos(rad)
        val sinA = sin(rad)

        val gridW = (cols + 1) * squareSizePx
        val gridH = (rows + 1) * squareSizePx

        for (py in 0 until height) {
            for (px in 0 until width) {
                // Apply reverse translation & rotation to find point relative to unshifted grid
                val dx = px - (startX + gridW / 2.0)
                val dy = py - (startY + gridH / 2.0)

                val rx = dx * cosA + dy * sinA + gridW / 2.0
                val ry = -dx * sinA + dy * cosA + gridH / 2.0

                if (rx >= 0 && rx < gridW && ry >= 0 && ry < gridH) {
                    val tileX = (rx / squareSizePx).toInt()
                    val tileY = (ry / squareSizePx).toInt()
                    val isBlack = (tileX + tileY) % 2 == 0
                    bytes[py * width + px] = if (isBlack) 20.toByte() else 235.toByte()
                }
            }
        }

        return ImageFrame(
            data = bytes,
            width = width,
            height = height,
            id = java.util.UUID.randomUUID().toString()
        )
    }
}
