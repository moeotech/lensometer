package com.example.camera

import android.hardware.camera2.CameraCharacteristics
import com.example.models.ImageFrame

data class CameraCharacteristicsInfo(
    val modelName: String,
    val cameraId: String,
    val sensorWidthMm: Float,
    val sensorHeightMm: Float,
    val focalLengths: FloatArray,
    val isRawSupported: Boolean,
    val isManualFocusSupported: Boolean,
    val isManualExposureSupported: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as CameraCharacteristicsInfo
        if (modelName != other.modelName) return false
        if (cameraId != other.cameraId) return false
        if (!focalLengths.contentEquals(other.focalLengths)) return false
        return true
    }

    override fun hashCode(): Int {
        var result = modelName.hashCode()
        result = 31 * result + cameraId.hashCode()
        result = 31 * result + focalLengths.contentHashCode()
        return result
    }
}

interface CameraController {
    fun start()
    fun stop()
    fun captureFrame(onFrameCaptured: (ImageFrame) -> Unit)
    fun setExposure(value: Float)
    fun setFocusDistance(value: Float)
    fun lockExposure()
    fun lockFocus()
    fun unlockExposureAndFocus()
    fun getCameraCharacteristics(): CameraCharacteristicsInfo
}
