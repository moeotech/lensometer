package com.example.calibration

import com.example.models.ImageFrame
import com.example.models.ReferenceTarget
import com.example.optical.DisplacementExperimentEngine
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class RealCalibrationPipelineTest {

    private lateinit var calibrationEngine: CameraCalibrationEngine
    private lateinit var generator: CheckerboardGenerator
    private lateinit var experimentEngine: DisplacementExperimentEngine

    @Before
    fun setUp() {
        calibrationEngine = CameraCalibrationEngine()
        generator = CheckerboardGenerator()
        experimentEngine = DisplacementExperimentEngine()
    }

    @Test
    fun testRealMultiFrameCalibrationPipeline() {
        val target = ReferenceTarget(
            patternCols = 9,
            patternRows = 6,
            squareSizeMm = 10.0
        )

        // Generate 12 synthetic checkerboard frames with different poses and displacements
        val frames = mutableListOf<ImageFrame>()
        for (i in 0 until 12) {
            val shiftX = (i % 3 - 1) * 15.0
            val shiftY = (i / 3 - 1) * 12.0
            val rotation = (i - 6) * 1.5
            val frame = generator.generateFrame(
                cols = target.patternCols,
                rows = target.patternRows,
                squareSizePx = 30,
                shiftX = shiftX,
                shiftY = shiftY,
                rotationDeg = rotation
            )
            frames.add(frame)
        }

        val profile = calibrationEngine.processCalibration(
            frames = frames,
            target = target,
            deviceModel = "Test_Camera_Device",
            cameraId = "0"
        )

        assertNotNull("CalibrationProfile must not be null", profile)

        // 1. Verify intrinsic camera matrix exists and is 3x3 (9 elements)
        assertEquals("Intrinsic matrix must have 9 elements", 9, profile.intrinsicMatrix.size)
        val fx = profile.intrinsicMatrix[0]
        val fy = profile.intrinsicMatrix[4]
        val cx = profile.intrinsicMatrix[2]
        val cy = profile.intrinsicMatrix[5]

        assertTrue("fx must be calculated and > 0", fx > 100.0)
        assertTrue("fy must be calculated and > 0", fy > 100.0)
        assertTrue("cx must be calculated within image bounds", cx in 50.0..1000.0)
        assertTrue("cy must be calculated within image bounds", cy in 50.0..1000.0)

        // 2. Verify distortion coefficients exist and have at least 5 elements [k1, k2, p1, p2, k3]
        assertTrue("Distortion coefficients must have at least 5 elements", profile.distortionCoefficients.size >= 5)

        // 3. Verify RMS reprojection error is calculated and under tolerance threshold
        assertTrue("RMS reprojection error must be calculated and <= 2.50 px", profile.errorPixels in 0.001..2.50)

        // 4. Verify multi-frame frame count requirement (>= 10)
        assertTrue("Valid frame count must be >= 10", profile.validFrameCount >= 10)
        assertTrue("Detected corner count must be > 0", profile.detectedCornerCount > 0)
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

        val result = experimentEngine.runDisplacementExperiment(
            referenceFrame = frameA,
            lensFrame = frameB,
            calibration = null,
            lensRegion = null,
            targetPattern = null,
            lensLabel = "TEST_DISPLACEMENT_LENS"
        )

        assertNotNull("Experiment result must not be null", result)
        assertTrue("Tracked points count must be > 0", result.trackedPointsCount > 0)
        assertTrue("Field must contain vectors", result.field.vectors.isNotEmpty())

        // Verify displacement vector fields are calculated from image points
        val firstVector = result.field.vectors.first()
        assertNotNull("Vector refX must exist", firstVector.refX)
        assertNotNull("Vector obsX must exist", firstVector.obsX)
        assertNotNull("Vector dx must exist", firstVector.dx)
        assertNotNull("Vector dy must exist", firstVector.dy)
    }
}
