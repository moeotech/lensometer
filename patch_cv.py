import re
import os

with open('/app/applet/app/src/main/java/com/example/vision/ComputerVisionEngine.kt', 'r') as f:
    content = f.read()

# Update interface
content = content.replace(
    'fun detectReference(frame: ImageFrame): ReferencePattern?',
    'fun detectReference(frame: ImageFrame, squareSizeMm: Double): ReferencePattern?'
)

# Update implementation
old_detect = """    override fun detectReference(frame: ImageFrame): ReferencePattern? {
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
    }"""

new_detect = """    override fun detectReference(frame: ImageFrame, squareSizeMm: Double): ReferencePattern? {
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
            val scaleMmPerPx = (8.0 * squareSizeMm) / spanPx

            return ReferencePattern(
                detectedCols = cols,
                detectedRows = rows,
                markerPoints = pts,
                scaleMmPerPx = scaleMmPerPx
            )
        }
        return null
    }"""

content = content.replace(old_detect, new_detect)

with open('/app/applet/app/src/main/java/com/example/vision/ComputerVisionEngine.kt', 'w') as f:
    f.write(content)
