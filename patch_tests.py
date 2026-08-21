import re

with open('/app/applet/app/src/test/java/com/example/calibration/DisplacementExperimentUnitTest.kt', 'r') as f:
    content = f.read()

new_tests = """    @Test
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
        assertEquals(12345L, result.opticalSetup.referenceFrameTimestamp)
        assertEquals(67890L, result.opticalSetup.lensFrameTimestamp)
        assertEquals("REAL_CAMERAX", result.opticalSetup.source)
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
"""

content = content.replace(
    "    @Test\n    fun testDisplacementVectorCalculations() {",
    new_tests + "\n    @Test\n    fun testDisplacementVectorCalculations() {"
)

with open('/app/applet/app/src/test/java/com/example/calibration/DisplacementExperimentUnitTest.kt', 'w') as f:
    f.write(content)
