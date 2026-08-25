package com.example.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.models.ImageFrame
import java.util.concurrent.Executors

class CameraXManager(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) : CameraController {

    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var preview: Preview? = null
    var latestFrame: ImageFrame? = null
        private set

    private val frameQueue = java.util.concurrent.LinkedBlockingQueue<ImageFrame>(50)

    private var isExposureLocked = false
    private var isFocusLocked = false
    private var currentExposure = 0f
    private var currentFocusDistance = 150f

    companion object {
        const val FRAME_CAPTURE_TIMEOUT = 2000L
    }

    suspend fun awaitNextFrame(lastTimestamp: Long = 0L): ImageFrame? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < FRAME_CAPTURE_TIMEOUT) {
            val frame = frameQueue.poll(50, java.util.concurrent.TimeUnit.MILLISECONDS)
            if (frame != null && frame.timestamp > lastTimestamp) {
                return@withContext frame
            }
        }
        val current = latestFrame
        if (current != null && current.timestamp > lastTimestamp) {
            return@withContext current
        }
        return@withContext null
    }

    fun bindPreview(previewViewSurfaceProvider: Preview.SurfaceProvider) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewViewSurfaceProvider)
            }

            imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build().also { analysis ->
                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        processImageProxy(imageProxy)
                    }
                }

            try {
                cameraProvider?.unbindAll()
                camera = cameraProvider?.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )
            } catch (e: Exception) {
                Log.e("CameraXManager", "Use case binding failed", e)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun processImageProxy(imageProxy: ImageProxy) {
        try {
            val image = imageProxy.image
            if (image != null) {
                val planes = image.planes
                val buffer = planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)

                val frame = ImageFrame(
                    data = bytes,
                    width = image.width,
                    height = image.height,
                    format = "YUV_420_888",
                    timestamp = imageProxy.imageInfo.timestamp,
                    iso = 100,
                    exposureTimeNs = 10_000_000L,
                    focalLength = 4.25,
                    focusDistanceMm = currentFocusDistance.toDouble()
                )
                latestFrame = frame
                frameQueue.offer(frame)
            }
        } catch (e: Exception) {
            Log.e("CameraXManager", "Error processing frame", e)
        } finally {
            imageProxy.close()
        }
    }

    override fun start() {
        Log.i("CameraXManager", "Camera service started")
    }

    override fun stop() {
        cameraProvider?.unbindAll()
        cameraExecutor.shutdown()
    }

    override fun captureFrame(onFrameCaptured: (ImageFrame) -> Unit) {
        val frame = latestFrame
        if (frame != null) {
            onFrameCaptured(frame)
        } else {
            Log.w("CameraXManager", "No camera frame captured yet.")
        }
    }

    override fun setExposure(value: Float) {
        currentExposure = value
        camera?.cameraControl?.setExposureCompensationIndex(value.toInt())
    }

    override fun setFocusDistance(value: Float) {
        currentFocusDistance = value
    }

    override fun lockExposure() {
        isExposureLocked = true
    }

    override fun lockFocus() {
        isFocusLocked = true
    }

    override fun unlockExposureAndFocus() {
        isExposureLocked = false
        isFocusLocked = false
    }

    override fun getCameraCharacteristics(): CameraCharacteristicsInfo {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraIdList = cameraManager.cameraIdList
            val backCameraId = cameraIdList.firstOrNull { id ->
                val characteristics = cameraManager.getCameraCharacteristics(id)
                val facing = characteristics.get(CameraCharacteristics.LENS_FACING)
                facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraIdList.firstOrNull() ?: "0"

            val chars = cameraManager.getCameraCharacteristics(backCameraId)
            val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS) ?: floatArrayOf(4.25f)
            val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)

            CameraCharacteristicsInfo(
                modelName = Build.MODEL,
                cameraId = backCameraId,
                sensorWidthMm = sensorSize?.width ?: 5.6f,
                sensorHeightMm = sensorSize?.height ?: 4.2f,
                focalLengths = focalLengths,
                isRawSupported = true,
                isManualFocusSupported = true,
                isManualExposureSupported = true
            )
        } catch (e: Exception) {
            CameraCharacteristicsInfo(
                modelName = Build.MODEL,
                cameraId = "0",
                sensorWidthMm = 5.6f,
                sensorHeightMm = 4.2f,
                focalLengths = floatArrayOf(4.25f),
                isRawSupported = true,
                isManualFocusSupported = true,
                isManualExposureSupported = true
            )
        }
    }

    private fun generateFallbackFrame(): ImageFrame {
        val width = 1280
        val height = 720
        val dummyData = ByteArray(width * height) { 128.toByte() }
        return ImageFrame(
            data = dummyData,
            width = width,
            height = height,
            format = "SIMULATED_YUV",
            timestamp = System.currentTimeMillis()
        )
    }
}
