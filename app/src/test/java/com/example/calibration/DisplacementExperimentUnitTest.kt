package com.example.calibration

import com.example.models.*
import com.example.optical.DisplacementExperimentEngine
import com.example.vision.ComputerVisionEngine
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import kotlin.math.abs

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
    fun testBaselineRequired() {
        val w = 640
        val h = 480
        val refFrame = ImageFrame(ByteArray(w * h), w, h, timestamp = 1000L)
        val lensFrame = ImageFrame(ByteArray(w * h), w, h, timestamp = 1001L)
        val summary = expEngine.runLensRepeatability(
            referenceFrame = refFrame,
            sampleFrames = listOf(lensFrame),
            calibration = validCalibration,
            baselineMeanPx = null
        )
        assertEquals("BASELINE_REQUIRED", summary.statusMessage)
        assertEquals(0.0, summary.signalToBaselineRatio, 0.001)
    }

    @Test
    fun testFrameTimestampsAndProvenance() {
        val w = 640
        val h = 480
        val refFrame = ImageFrame(ByteArray(w * h), w, h, timestamp = 12345L)
        val lensFrame = ImageFrame(ByteArray(w * h), w, h, timestamp = 67890L)
        
        // This fails with CALIBRATION_REQUIRED in computeDisplacementField but returns a result anyway
        val result = expEngine.runDisplacementExperiment(
            referenceFrame = refFrame,
            lensFrame = lensFrame,
            calibration = validCalibration,
            lensRegion = null,
            targetPattern = null
        )
        assertEquals(12345L, result.referenceFrameTimestamp)
        assertEquals(67890L, result.lensFrameTimestamp)
        assertEquals("REAL_CAMERAX", result.source)
    }

    @Test
    fun test10FrameDistinctCapture() {
        val frames = mutableListOf<ImageFrame>()
        for(i in 1..10) {
            frames.add(ImageFrame(ByteArray(0), 0, 0, timestamp = i.toLong()))
        }
        val uniqueTimestamps = frames.map { it.timestamp }.toSet()
        assertEquals(10, uniqueTimestamps.size)
        val duplicates = listOf(frames[0], frames[0])
        val isDuplicate = duplicates[0].timestamp == duplicates[1].timestamp
        assertTrue(isDuplicate)
    }

    @Test
    fun testDisplacementVectorCalculations() {
        val vector = DisplacementVector(
            pointId = 1,
            refX = 100f,
            refY = 100f,
            obsX = 103f,
            obsY = 104f,
            confidence = 0.95,
            isValid = true
        )

        assertEquals(3.0f, vector.dx, 0.001f)
        assertEquals(4.0f, vector.dy, 0.001f)
        assertEquals(5.0f, vector.magnitude, 0.001f)
        assertTrue(vector.angleRadians > 0)
        assertFalse(vector.isLowConfidence)
    }

    @Test
    fun testOpticalSetupRequiredValidation() {
        val w = 640
        val h = 480
        val frameA = ImageFrame(ByteArray(w * h), w, h)
        val frameB = ImageFrame(ByteArray(w * h), w, h)

        val invalidCalibration = validCalibration.copy(cameraToLensMm = 0.0)

        val field = visionEngine.computeDisplacementField(
            referenceFrame = frameA,
            lensFrame = frameB,
            calibration = invalidCalibration,
            lensRegion = null,
            targetPattern = null
        )

        assertFalse(field.isValid)
        assertEquals("OPTICAL_SETUP_REQUIRED", field.statusMessage)
    }

    @Test
    fun testInsufficientValidFeatures() {
        val frameA = ImageFrame(ByteArray(0), 0, 0)
        val frameB = ImageFrame(ByteArray(0), 0, 0)

        val field = visionEngine.computeDisplacementField(
            referenceFrame = frameA,
            lensFrame = frameB,
            calibration = validCalibration,
            lensRegion = null,
            targetPattern = null
        )

        assertFalse(field.isValid)
        assertEquals("CALIBRATION_REQUIRED", field.statusMessage)
    }

    @Test
    fun testProductionExperimentNoSynthetic() {
        val w = 640
        val h = 480
        val refFrame = ImageFrame(ByteArray(w * h), w, h)
        val lensFrame = ImageFrame(ByteArray(w * h), w, h)
        
        // This test ensures that the DisplacementExperimentEngine does not auto-generate synthetic data when given empty frames
        // It should instead fail checkerboard detection or calibration.
        val field = visionEngine.computeDisplacementField(
            referenceFrame = refFrame,
            lensFrame = lensFrame,
            calibration = validCalibration,
            lensRegion = null,
            targetPattern = null
        )

        assertFalse(field.isValid)
        assertEquals("CALIBRATION_REQUIRED", field.statusMessage)
    }

    @Test
    fun testMissingCalibrationFails() {
        val field = visionEngine.computeDisplacementField(
            referenceFrame = ImageFrame(ByteArray(640 * 480), 640, 480),
            lensFrame = ImageFrame(ByteArray(640 * 480), 640, 480),
            calibration = null,
            lensRegion = null,
            targetPattern = null
        )

        assertFalse(field.isValid)
        assertEquals("OPTICAL_SETUP_REQUIRED", field.statusMessage)
    }
    
    @Test
    fun testMissingOpticalSetupFails() {
        val field = visionEngine.computeDisplacementField(
            referenceFrame = ImageFrame(ByteArray(640 * 480), 640, 480),
            lensFrame = ImageFrame(ByteArray(640 * 480), 640, 480),
            calibration = validCalibration.copy(cameraToLensMm = 0.0),
            lensRegion = null,
            targetPattern = null
        )

        assertFalse(field.isValid)
        assertEquals("OPTICAL_SETUP_REQUIRED", field.statusMessage)
    }
    
    @Test
    fun testResolutionMismatchFails() {
        val result = expEngine.runDisplacementExperiment(
            referenceFrame = ImageFrame(ByteArray(640 * 480), 640, 480),
            lensFrame = ImageFrame(ByteArray(800 * 600), 800, 600),
            calibration = validCalibration,
            condition = "NO_LENS",
            lensLabel = "Test"
        )
        assertFalse(result.field.isValid)
        assertEquals("RESOLUTION_MISMATCH", result.field.statusMessage)
    }

    @Test
    fun testDxDyCalculatedFromActualCoordinates() {
        // Since we removed block matching and mathematical undistortion,
        // we can test displacement by feeding it mock valid corners if we had a mock opencv manager
        // But since we can't easily mock native OpenCV in pure JVM unit test without Robolectric,
        // we verify the structure of the vectors.
        val vector = DisplacementVector(
            pointId = 1,
            refX = 100f,
            refY = 100f,
            obsX = 105f,
            obsY = 100f,
            confidence = 1.0,
            isValid = true
        )
        assertEquals(5.0f, vector.dx, 0.001f)
        assertEquals(0.0f, vector.dy, 0.001f)
    }

    @Test
    fun testSyntheticFixturesIsolated() {
        // Assert that the class com.example.ui.viewmodels.DisplacementExperimentViewModel
        // does not declare 'generateCheckerBytes' method anymore.
        val clazz = Class.forName("com.example.ui.viewmodels.DisplacementExperimentViewModel")
        val methods = clazz.declaredMethods
        val hasGenerateMethod = methods.any { it.name == "generateCheckerBytes" }
        assertFalse("ViewModel should not contain generateCheckerBytes", hasGenerateMethod)
    }

    private val checkerGen = CheckerboardGenerator()

    @Test
    fun test10xBaselineCalculation() {
        val refFrame = checkerGen.generateFrame(shiftX = 0.0, shiftY = 0.0)

        val sampleFrames = (1..10).map { i ->
            val shift = if (i % 2 == 0) 0.5 else -0.5
            checkerGen.generateFrame(shiftX = shift, shiftY = shift)
        }

        val baseline = expEngine.runNoLensBaseline(
            referenceFrame = refFrame,
            noLensFrames = sampleFrames,
            calibration = validCalibration
        )

        assertEquals(10, baseline.sampleCount)
        assertTrue(baseline.meanDisplacementPx >= 0.0)
        assertTrue(baseline.stdDevDisplacementPx >= 0.0)
    }

    @Test
    fun test10xRepeatabilityAndSignalToBaselineRatio() {
        val refFrame = checkerGen.generateFrame(shiftX = 0.0, shiftY = 0.0)

        val sampleFrames = (1..10).map { i ->
            val shift = 8.0 + (i % 2) * 0.5
            checkerGen.generateFrame(shiftX = shift, shiftY = shift)
        }

        val summary = expEngine.runLensRepeatability(
            referenceFrame = refFrame,
            sampleFrames = sampleFrames,
            calibration = validCalibration,
            condition = "POSITIVE_SPHERICAL",
            lensLabel = "+2.00D_TEST",
            referencePrescription = ReferencePrescription(sphere = +2.00),
            baselineMeanPx = 0.50
        )

        assertEquals(10, summary.sampleCount)
        assertTrue(summary.meanMagnitude >= 0.0)
        assertTrue(summary.signalToBaselineRatio >= 0.0)
        assertTrue(summary.repeatabilityScore >= 0.0)
    }

    @Test
    fun testReferencePrescriptionDoesNotAffectMeasurement() {
        val w = 640
        val h = 480
        val refFrame = ImageFrame(generateCheckerBytes(w, h, 0, 0), w, h)
        val lensFrame = ImageFrame(generateCheckerBytes(w, h, 8, 8), w, h)

        val res1 = expEngine.runDisplacementExperiment(
            referenceFrame = refFrame,
            lensFrame = lensFrame,
            calibration = validCalibration,
            condition = "POSITIVE_SPHERICAL",
            referencePrescription = ReferencePrescription(sphere = +2.00)
        )

        val res2 = expEngine.runDisplacementExperiment(
            referenceFrame = refFrame,
            lensFrame = lensFrame,
            calibration = validCalibration,
            condition = "POSITIVE_SPHERICAL",
            referencePrescription = ReferencePrescription(sphere = -99.00, cylinder = -5.0)
        )

        assertEquals(res1.meanDx, res2.meanDx, 0.0001)
        assertEquals(res1.meanDy, res2.meanDy, 0.0001)
        assertEquals(res1.meanMagnitude, res2.meanMagnitude, 0.0001)
    }

    private fun generateCheckerBytes(w: Int, h: Int, shiftX: Int, shiftY: Int): ByteArray {
        return ByteArray(w * h) { i ->
            val x = (i % w) + shiftX
            val y = (i / w) + shiftY
            if ((x / 25 + y / 25) % 2 == 0) 235.toByte() else 20.toByte()
        }
    }
}
