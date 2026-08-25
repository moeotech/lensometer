package com.example.calibration

import com.example.models.*
import com.example.optical.DisplacementExperimentEngine
import com.example.vision.ComputerVisionEngine
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class DisplacementExperimentUnitTest {

    private lateinit var visionEngine: ComputerVisionEngine
    private lateinit var expEngine: DisplacementExperimentEngine

    private val validCalibration = CalibrationProfile(
        id = "CALIB_TEST_001",
        deviceModel = "Test_Camera",
        cameraId = "0",
        intrinsicMatrix = listOf(800.0, 0.0, 320.0, 0.0, 800.0, 240.0, 0.0, 0.0, 1.0),
        distortionCoefficients = listOf(0.1, -0.05, 0.0, 0.0, 0.01),
        focalLength = 800.0,
        cameraToLensMm = 150.0,
        lensToTargetMm = 250.0,
        cameraToTargetMm = 400.0,
        squareSizeMm = 10.0,
        scaleFactor = 0.082,
        errorPixels = 0.35,
        qualityScore = 0.95,
        detectedCornerCount = 54
    )

    @Before
    fun setUp() {
        visionEngine = ComputerVisionEngine()
        expEngine = DisplacementExperimentEngine()
    }

    @Test
    fun testCheckerboardNotDetected() {
        // A black frame won't have a checkerboard
        val w = 640
        val h = 480
        val blackFrame = ImageFrame(ByteArray(w * h), w, h)
        val pattern = visionEngine.detectReference(blackFrame, 10.0)
        assertNull(pattern)
    }

    @Test(expected = IllegalStateException::class)
    fun testOpticalSetupRequiredForReference() {
        val w = 640
        val h = 480
        val frame = ImageFrame(ByteArray(w * h), w, h)
        visionEngine.detectReference(frame, 0.0)
    }

    @Test
    fun testCalibrationMissing() {
        val w = 640
        val h = 480
        val refFrame = ImageFrame(ByteArray(w * h), w, h)
        val lensFrame = ImageFrame(ByteArray(w * h), w, h)
        
        val result = expEngine.runDisplacementExperiment(
            referenceFrame = refFrame,
            lensFrame = lensFrame,
            calibration = null, // Missing calibration
            lensRegion = null,
            targetPattern = null
        )
        assertEquals("OPTICAL_SETUP_REQUIRED", result.statusMessage)
    }

    @Test
    fun testRealFrameTimestamps() {
        val w = 640
        val h = 480
        val refFrame = ImageFrame(ByteArray(w * h), w, h, timestamp = 12345L)
        val lensFrame = ImageFrame(ByteArray(w * h), w, h, timestamp = 67890L)
        
        val result = expEngine.runDisplacementExperiment(
            referenceFrame = refFrame,
            lensFrame = lensFrame,
            calibration = validCalibration,
            lensRegion = null,
            targetPattern = null
        )
        // Even if it fails due to no checkerboard, the timestamp provenance should remain intact
        assertEquals(12345L, result.referenceFrameTimestamp)
        assertEquals(67890L, result.lensFrameTimestamp)
        assertEquals("REAL_CAMERAX", result.source)
    }

    @Test
    fun testInsufficientValidFeatures() {
        val w = 640
        val h = 480
        val frameA = ImageFrame(ByteArray(w * h), w, h)
        val frameB = ImageFrame(ByteArray(w * h), w, h)
        
        val field = visionEngine.computeDisplacementField(
            referenceFrame = frameA,
            lensFrame = frameB,
            calibration = validCalibration,
            lensRegion = null,
            targetPattern = null
        )
        
        // Fails because the arrays are all 0s (no corners)
        assertFalse(field.isValid)
        assertEquals("CALIBRATION_REQUIRED", field.statusMessage) 
        // Note: ComputerVisionEngine undistort throws CALIBRATION_REQUIRED when it fails OpenCV without fallback.
    }
}
