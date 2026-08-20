package com.example.calibration

import com.example.models.ImageFrame
import kotlin.math.cos
import kotlin.math.sin

object CheckerboardGenerator {

    /**
     * Generates a synthetic grayscale image frame containing a checkerboard pattern
     * with specified inner corner count (cols x rows) and physical transformation.
     */
    fun generateCheckerboardFrame(
        width: Int = 640,
        height: Int = 480,
        cols: Int = 9,
        rows: Int = 6,
        squareSizePx: Double = 35.0,
        shiftX: Double = 0.0,
        shiftY: Double = 0.0,
        scale: Double = 1.0,
        rotationDeg: Double = 0.0
    ): ImageFrame {
        val data = ByteArray(width * height)
        val rad = Math.toRadians(rotationDeg)
        val cosA = cos(rad)
        val sinA = sin(rad)

        val centerX = width / 2.0 + shiftX
        val centerY = height / 2.0 + shiftY

        val effectiveSquareSize = squareSizePx * scale

        // Total squares = (cols + 1) x (rows + 1)
        val totalCols = cols + 1
        val totalRows = rows + 1

        val startX = centerX - (totalCols * effectiveSquareSize) / 2.0
        val startY = centerY - (totalRows * effectiveSquareSize) / 2.0

        for (y in 0 until height) {
            for (x in 0 until width) {
                // Transform point back to canonical board space
                val dx = x - centerX
                val dy = y - centerY

                val rotX = dx * cosA + dy * sinA
                val rotY = -dx * sinA + dy * cosA

                val boardX = rotX + (totalCols * effectiveSquareSize) / 2.0
                val boardY = rotY + (totalRows * effectiveSquareSize) / 2.0

                val colIdx = (boardX / effectiveSquareSize).toInt()
                val rowIdx = (boardY / effectiveSquareSize).toInt()

                val isBlack = if (boardX >= 0 && boardX < totalCols * effectiveSquareSize &&
                    boardY >= 0 && boardY < totalRows * effectiveSquareSize) {
                    (colIdx + rowIdx) % 2 == 0
                } else {
                    false // white background outside board
                }

                data[y * width + x] = if (isBlack) 10.toByte() else 240.toByte()
            }
        }

        return ImageFrame(
            data = data,
            width = width,
            height = height,
            timestamp = System.currentTimeMillis()
        )
    }

    /**
     * Generates a suite of 10-15 synthetic calibration frames with different shifts, rotations, and scales.
     */
    fun generateCalibrationFrameSuite(
        count: Int = 12,
        width: Int = 640,
        height: Int = 480,
        cols: Int = 9,
        rows: Int = 6
    ): List<ImageFrame> {
        val frames = mutableListOf<ImageFrame>()
        val shiftsX = doubleArrayOf(0.0, -25.0, 30.0, -15.0, 20.0, -35.0, 40.0, -10.0, 25.0, -20.0, 15.0, -30.0, 35.0, -5.0, 10.0)
        val shiftsY = doubleArrayOf(0.0, 20.0, -25.0, 35.0, -15.0, 30.0, -20.0, 25.0, -35.0, 10.0, -30.0, 15.0, -10.0, 20.0, -5.0)
        val scales = doubleArrayOf(1.0, 0.95, 1.05, 0.90, 1.10, 0.88, 1.08, 0.92, 1.02, 0.96, 1.04, 0.89, 1.06, 0.98, 1.02)
        val rotations = doubleArrayOf(0.0, 3.0, -4.0, 6.0, -5.0, 8.0, -7.0, 2.0, -3.0, 5.0, -6.0, 4.0, -2.0, 7.0, -8.0)

        for (i in 0 until count.coerceAtMost(shiftsX.size)) {
            frames.add(
                generateCheckerboardFrame(
                    width = width,
                    height = height,
                    cols = cols,
                    rows = rows,
                    squareSizePx = 35.0,
                    shiftX = shiftsX[i],
                    shiftY = shiftsY[i],
                    scale = scales[i],
                    rotationDeg = rotations[i]
                )
            )
        }
        return frames
    }
}
