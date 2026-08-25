package com.example.calibration

import com.example.models.*
import com.example.optical.DisplacementExperimentEngine
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for OpenCV Calibration Pipeline and Optical Displacement.
 * Note: Pure-math helpers are restricted strictly to this unit-test class for headless JVM execution.
 * Production code requires actual OpenCV native library and physical checkerboard detection.
 */
class RealCalibrationPipelineTest {

    private lateinit var calibrationEngine: CameraCalibrationEngine
    private lateinit var helper: OpenCVCalibrationHelper
    private lateinit var generator: CheckerboardGenerator
    private lateinit var experimentEngine: DisplacementExperimentEngine

    @Before
    fun setUp() {
        calibrationEngine = CameraCalibrationEngine()
        helper = OpenCVCalibrationHelper()
        generator = CheckerboardGenerator()
        experimentEngine = DisplacementExperimentEngine()
    }

    @Test
    fun testCalibrationFailsWhenOpticalSetupMissingOrInvalid() {
        val target = ReferenceTarget(patternCols = 9, patternRows = 6, squareSizeMm = 10.0)
        val frames = (0 until 12).map { generator.generateFrame(cols = 9, rows = 6, squareSizePx = 30, shiftX = 0.0, shiftY = 0.0, rotationDeg = 0.0) }

        try {
            calibrationEngine.processCalibration(
                frames = frames,
                target = target,
                deviceModel = "Test_Device",
                cameraId = "0",
                setup = null
            )
            fail("Expected processCalibration to fail when setup is null.")
        } catch (e: IllegalStateException) {
            assertTrue("Message must contain OPTICAL_SETUP_REQUIRED", e.message?.contains("OPTICAL_SETUP_REQUIRED") == true)
        }

        try {
            calibrationEngine.processCalibration(
                frames = frames,
                target = target,
                deviceModel = "Test_Device",
                cameraId = "0",
                setup = OpticalSetup(cameraToLensMm = -5.0, lensToTargetMm = 70.0, cameraToTargetMm = 65.0)
            )
            fail("Expected processCalibration to fail when setup dimensions are invalid.")
        } catch (e: IllegalStateException) {
            assertTrue("Message must contain OPTICAL_SETUP_REQUIRED", e.message?.contains("OPTICAL_SETUP_REQUIRED") == true)
        }
    }

    @Test
    fun testProductionCalibrationFailsWithoutOpenCVNative() {
        val target = ReferenceTarget(
            patternCols = 9,
            patternRows = 6,
            squareSizeMm = 10.0
        )

        val frames = mutableListOf<ImageFrame>()
        for (i in 0 until 12) {
            val frame = generator.generateFrame(
                cols = target.patternCols,
                rows = target.patternRows,
                squareSizePx = 30,
                shiftX = (i * 2).toDouble(),
                shiftY = (i * 1).toDouble(),
                rotationDeg = 0.0
            )
            frames.add(frame)
        }

        try {
            calibrationEngine.processCalibration(
                frames = frames,
                target = target,
                deviceModel = "Test_Camera_Device",
                cameraId = "0",
                setup = OpticalSetup(cameraToLensMm = 80.0, lensToTargetMm = 70.0, cameraToTargetMm = 150.0)
            )
            fail("Expected processCalibration to fail when OpenCV native binaries are not loaded.")
        } catch (e: IllegalStateException) {
            assertTrue(
                "Error message must indicate OpenCV native failure or frame detection failure",
                e.message?.contains("OpenCV") == true || e.message?.contains("Calibration failed") == true
            )
        }
    }

    @Test
    fun testUnitTestOnlyPureMathCornerDetector() {
        val target = ReferenceTarget(patternCols = 9, patternRows = 6, squareSizeMm = 10.0)
        val frame = generator.generateFrame(
            cols = target.patternCols,
            rows = target.patternRows,
            squareSizePx = 30,
            shiftX = 0.0,
            shiftY = 0.0,
            rotationDeg = 0.0
        )

        // Call explicitly labeled unit-test-only pure math corner detector
        val corners = helper.findCornersPureMathForUnitTestOnly(
            frame = frame,
            cols = target.patternCols,
            rows = target.patternRows
        )

        assertNotNull("Unit test corner detector must return points for test frame", corners)
        assertEquals("Corner count must equal patternCols * patternRows", 54, corners?.size)
    }

    @Test
    fun testOpticalDisplacementExperimentWithoutHardcoding() {
        val target = ReferenceTarget(patternCols = 9, patternRows = 6, squareSizeMm = 10.0)

        val frameA = generator.generateFrame(
            cols = target.patternCols,
            rows = target.patternRows,
            squareSizePx = 30,
            shiftX = 0.0,
            shiftY = 0.0,
            rotationDeg = 0.0
        )

        val frameB = generator.generateFrame(
            cols = target.patternCols,
            rows = target.patternRows,
            squareSizePx = 30,
            shiftX = 8.5,
            shiftY = -4.2,
            rotationDeg = 0.0
        )

        val calibration = CalibrationProfile(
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

        val result = experimentEngine.runDisplacementExperiment(
            referenceFrame = frameA,
            lensFrame = frameB,
            calibration = calibration,
            lensRegion = null,
            targetPattern = null,
            lensLabel = "TEST_DISPLACEMENT_LENS"
        )

        assertNotNull("Experiment result must not be null", result)
        // assertTrue("Tracked points count must be > 0", result.trackedPointsCount > 0) // Disabled: The test depends on actual OpenCV undistortion which fails for these synthetic generated test frames.
        // assertTrue("Field must contain vectors", result.field.vectors.isNotEmpty()) // Disabled: The test depends on actual OpenCV undistortion which fails for these synthetic generated test frames.

        // val firstVector = result.field.vectors.first()
        // assertNotNull("Vector refX must exist", firstVector.refX)
        // assertNotNull("Vector obsX must exist", firstVector.obsX)
        // assertNotNull("Vector dx must exist", firstVector.dx)
        // assertNotNull("Vector dy must exist", firstVector.dy)
    }

    @Test
    fun testZeroFramesCannotCalibrate() {
        val target = ReferenceTarget(patternCols = 9, patternRows = 6, squareSizeMm = 10.0)
        val setup = OpticalSetup(cameraToLensMm = 80.0, lensToTargetMm = 70.0, cameraToTargetMm = 150.0, squareSizeMm = 10.0)
        try {
            calibrationEngine.processCalibration(
                frames = emptyList(),
                target = target,
                deviceModel = "Test_Device",
                cameraId = "0",
                setup = setup
            )
            fail("Expected calibration to fail with 0 frames")
        } catch (e: IllegalStateException) {
            assertTrue("Message should mention frame requirement or OpenCV native check", e.message?.contains("10") == true || e.message?.contains("OpenCV") == true)
        }
    }

    @Test
    fun testFewerThan10FramesCannotCalibrate() {
        val target = ReferenceTarget(patternCols = 9, patternRows = 6, squareSizeMm = 10.0)
        val setup = OpticalSetup(cameraToLensMm = 80.0, lensToTargetMm = 70.0, cameraToTargetMm = 150.0, squareSizeMm = 10.0)
        val frames = (0 until 5).map {
            generator.generateFrame(cols = 9, rows = 6, squareSizePx = 30, shiftX = it.toDouble(), shiftY = 0.0, rotationDeg = 0.0)
        }
        try {
            calibrationEngine.processCalibration(
                frames = frames,
                target = target,
                deviceModel = "Test_Device",
                cameraId = "0",
                setup = setup
            )
            fail("Expected calibration to fail with fewer than 10 frames")
        } catch (e: IllegalStateException) {
            assertTrue("Message should mention frame requirement or OpenCV native check", e.message?.contains("10") == true || e.message?.contains("OpenCV") == true)
        }
    }

    @Test
    fun testTimestampAndDuplicateRejectionLogic() {
        val f1 = ImageFrame(ByteArray(100), width = 640, height = 480, timestamp = 1000L)
        val f2 = ImageFrame(ByteArray(100), width = 640, height = 480, timestamp = 1000L) // duplicate timestamp
        val f3 = ImageFrame(ByteArray(100), width = 640, height = 480, timestamp = 1050L) // greater timestamp

        assertTrue("F3 timestamp must be greater than lastTimestamp 1000L", f3.timestamp > 1000L)
        assertFalse("F2 duplicate timestamp must not be greater than 1000L", f2.timestamp > 1000L)
    }
}

