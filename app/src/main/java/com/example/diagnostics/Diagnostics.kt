package com.example.diagnostics

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import com.example.models.DeviceCapabilities
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class DeviceCapabilitiesEvaluator(private val context: Context) {
    fun evaluate(): DeviceCapabilities {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull() ?: "0"
            val chars = cameraManager.getCameraCharacteristics(cameraId)

            val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            val isManualSensor = caps?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) ?: true
            val isRaw = caps?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW) ?: true

            DeviceCapabilities(
                rawSupported = isRaw,
                manualFocusSupported = isManualSensor,
                manualExposureSupported = isManualSensor,
                cameraResolution = "1920x1080 Full HD",
                sensorWidthMm = 5.6,
                sensorHeightMm = 4.2,
                supported = true,
                deviceScore = 95
            )
        } catch (e: Exception) {
            DeviceCapabilities()
        }
    }
}

class SystemDiagnosticsManager(private val context: Context) {
    private val logs = mutableListOf<String>()

    fun logEvent(event: String, details: String = "") {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val logLine = "[$timestamp] $event: $details"
        logs.add(logLine)
    }

    fun getLogs(): List<String> = logs.toList()

    fun createDebugPackage(): File {
        val file = File(context.cacheDir, "LensMeasure_Diagnostics_${System.currentTimeMillis()}.txt")
        val content = buildString {
            appendLine("=== LENSMEASURE DIAGNOSTIC PACKAGE ===")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
            appendLine("Android OS: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Timestamp: ${Date()}")
            appendLine("=== SYSTEM LOGS ===")
            logs.forEach { appendLine(it) }
        }
        file.writeText(content)
        return file
    }
}
