package com.example.models

data class ImageFrame(
    val data: ByteArray,
    val width: Int,
    val height: Int,
    val id: String = java.util.UUID.randomUUID().toString(),
    val format: String = "YUV_420_888",
    val timestamp: Long = System.currentTimeMillis(),
    val iso: Int = 100,
    val exposureTimeNs: Long = 10_000_000L,
    val focalLength: Double = 4.25,
    val focusDistanceMm: Double = 150.0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as ImageFrame
        if (!data.contentEquals(other.data)) return false
        if (width != other.width) return false
        if (height != other.height) return false
        if (timestamp != other.timestamp) return false
        return true
    }

    override fun hashCode(): Int {
        var result = data.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + timestamp.hashCode()
        return result
    }
}

data class ImageQuality(
    val sharpness: Double,
    val exposure: Double,
    val contrast: Double,
    val reflection: Double,
    val alignment: Double,
    val score: Double,
    val acceptable: Boolean,
    val warnings: List<String> = emptyList()
)

data class LensRegion(
    val centerX: Float,
    val centerY: Float,
    val radiusX: Float,
    val radiusY: Float,
    val rotationDegrees: Float = 0f,
    val boundaryPoints: List<Pair<Float, Float>> = emptyList()
)

data class ReferencePattern(
    val detectedCols: Int,
    val detectedRows: Int,
    val markerPoints: List<Pair<Float, Float>>,
    val scaleMmPerPx: Double
)
