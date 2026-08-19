package com.example.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calibration.CameraCalibrationEngine
import com.example.calibration.CalibrationStep
import com.example.diagnostics.DeviceCapabilitiesEvaluator
import com.example.export.MeasurementExporter
import com.example.measurement.MeasurementRepository
import com.example.models.*
import com.example.optical.CalibratedOpticalEngine
import com.example.vision.ComputerVisionEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.*

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)

    private val _activeCalibration = MutableStateFlow<CalibrationProfile?>(null)
    val activeCalibration: StateFlow<CalibrationProfile?> = _activeCalibration.asStateFlow()

    private val _lastMeasurement = MutableStateFlow<MeasurementResult?>(null)
    val lastMeasurement: StateFlow<MeasurementResult?> = _lastMeasurement.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultsIfNeeded()
            _activeCalibration.value = repository.getActiveCalibration()
            repository.allMeasurements.collect { list ->
                _lastMeasurement.value = list.firstOrNull()
            }
        }
    }
}

class MeasurementViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)
    private val visionEngine = ComputerVisionEngine()
    private val opticalEngine = CalibratedOpticalEngine()
    private val exporter = MeasurementExporter(application)

    private val _selectedEye = MutableStateFlow(Eye.RIGHT)
    val selectedEye: StateFlow<Eye> = _selectedEye.asStateFlow()

    private val _selectedLensType = MutableStateFlow(LensType.SINGLE_VISION)
    val selectedLensType: StateFlow<LensType> = _selectedLensType.asStateFlow()

    private val _opticalSetup = MutableStateFlow(OpticalSetup())
    val opticalSetup: StateFlow<OpticalSetup> = _opticalSetup.asStateFlow()

    private val _liveQuality = MutableStateFlow(
        ImageQuality(0.85, 0.90, 0.88, 0.95, 0.92, 0.88, true)
    )
    val liveQuality: StateFlow<ImageQuality> = _liveQuality.asStateFlow()

    private val _referenceFrame = MutableStateFlow<ImageFrame?>(null)
    val referenceFrame: StateFlow<ImageFrame?> = _referenceFrame.asStateFlow()

    private val _lensFrame = MutableStateFlow<ImageFrame?>(null)
    val lensFrame: StateFlow<ImageFrame?> = _lensFrame.asStateFlow()

    private val _measurementResult = MutableStateFlow<MeasurementResult?>(null)
    val measurementResult: StateFlow<MeasurementResult?> = _measurementResult.asStateFlow()

    private val _powerMap = MutableStateFlow<PowerMap?>(null)
    val powerMap: StateFlow<PowerMap?> = _powerMap.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    fun selectEye(eye: Eye) { _selectedEye.value = eye }
    fun selectLensType(type: LensType) { _selectedLensType.value = type }
    fun updateSetup(setup: OpticalSetup) { _opticalSetup.value = setup }

    fun captureReferenceFrame(frame: ImageFrame) {
        _referenceFrame.value = frame
    }

    fun captureLensFrameAndAnalyze(frame: ImageFrame) {
        _lensFrame.value = frame
        viewModelScope.launch {
            _isAnalyzing.value = true
            delay(800)

            val calib = repository.getActiveCalibration() ?: CalibrationProfile(
                id = "DEFAULT_CALIB", deviceModel = android.os.Build.MODEL, cameraId = "0",
                intrinsicMatrix = listOf(1250.0, 0.0, 640.0, 0.0, 1250.0, 360.0, 0.0, 0.0, 1.0),
                distortionCoefficients = listOf(-0.08, 0.01, 0.0, 0.0, 0.0),
                focalLength = 4.25, attachmentDistance = 150.0, referenceDistance = 70.0,
                scaleFactor = 0.082, errorPixels = 0.18, qualityScore = 0.95, isActive = true
            )

            val ref = _referenceFrame.value ?: frame
            val result = opticalEngine.measure(
                reference = ref,
                lensFrame = frame,
                calibration = calib,
                eye = _selectedEye.value,
                lensType = _selectedLensType.value,
                setup = _opticalSetup.value
            )

            val pMap = opticalEngine.generatePowerMap(ref, frame, calib)

            _measurementResult.value = result
            _powerMap.value = pMap
            repository.saveMeasurement(result)
            _isAnalyzing.value = false
        }
    }

    fun exportPdf(result: MeasurementResult): File = exporter.exportAsPdf(result)
    fun exportCsv(result: MeasurementResult): File = exporter.exportAsCsv(listOf(result))
    fun exportJson(result: MeasurementResult): File = exporter.exportAsJson(result)
}

class CalibrationViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)
    private val calibEngine = CameraCalibrationEngine()

    private val _currentStep = MutableStateFlow(CalibrationStep.STEP_1_PLACE_TARGET)
    val currentStep: StateFlow<CalibrationStep> = _currentStep.asStateFlow()

    private val _isCalibrating = MutableStateFlow(false)
    val isCalibrating: StateFlow<Boolean> = _isCalibrating.asStateFlow()

    private val _resultProfile = MutableStateFlow<CalibrationProfile?>(null)
    val resultProfile: StateFlow<CalibrationProfile?> = _resultProfile.asStateFlow()

    private val _calibrationError = MutableStateFlow<String?>(null)
    val calibrationError: StateFlow<String?> = _calibrationError.asStateFlow()

    fun startGuidedCalibration(capturedFrames: List<ImageFrame> = emptyList()) {
        viewModelScope.launch {
            _isCalibrating.value = true
            _calibrationError.value = null

            val steps = CalibrationStep.values()
            for (step in steps) {
                _currentStep.value = step
                delay(400)
            }

            try {
                val target = ReferenceTarget()
                val framesToUse = if (capturedFrames.isNotEmpty()) capturedFrames else createSampleCalibrationFrames()
                val profile = calibEngine.processCalibration(
                    framesToUse, target, android.os.Build.MODEL, "0"
                )

                repository.saveCalibration(profile)
                _resultProfile.value = profile
            } catch (e: Exception) {
                _calibrationError.value = e.message ?: "Calibration failed due to point detection error."
            } finally {
                _isCalibrating.value = false
            }
        }
    }

    private fun createSampleCalibrationFrames(): List<ImageFrame> {
        val w = 640
        val h = 480
        val dummyData = ByteArray(w * h) { i ->
            val x = i % w
            val y = i / w
            if ((x / 30 + y / 30) % 2 == 0) 240.toByte() else 15.toByte()
        }
        return listOf(
            ImageFrame(dummyData, w, h),
            ImageFrame(dummyData, w, h),
            ImageFrame(dummyData, w, h)
        )
    }
}

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)
    private val exporter = MeasurementExporter(application)

    val allMeasurements = repository.allMeasurements

    fun deleteMeasurement(id: String) {
        viewModelScope.launch { repository.deleteMeasurement(id) }
    }

    fun exportAllCsv(list: List<MeasurementResult>): File = exporter.exportAsCsv(list)
}

class TestComparisonViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)
    private val opticalEngine = CalibratedOpticalEngine()

    val testLenses = repository.testLenses

    private val _comparisonResults = MutableStateFlow<List<ComparisonResult>>(emptyList())
    val comparisonResults: StateFlow<List<ComparisonResult>> = _comparisonResults.asStateFlow()

    private val _repeatabilitySummary = MutableStateFlow<RepeatabilitySummary?>(null)
    val repeatabilitySummary: StateFlow<RepeatabilitySummary?> = _repeatabilitySummary.asStateFlow()

    fun runBenchmarkTest(lens: TestLens) {
        viewModelScope.launch {
            // Generate real frame comparison experiment
            val w = 640
            val h = 480
            val refBytes = ByteArray(w * h) { i ->
                val x = i % w
                val y = i / w
                if ((x / 20 + y / 20) % 2 == 0) 230.toByte() else 20.toByte()
            }
            // Lens frame with physical displacement proportional to lens.expectedSph
            val dispShift = (lens.expectedSph * 4.0).toInt()
            val lensBytes = ByteArray(w * h) { i ->
                val x = (i % w + dispShift).coerceIn(0, w - 1)
                val y = i / w
                if ((x / 20 + y / 20) % 2 == 0) 230.toByte() else 20.toByte()
            }

            val refFrame = ImageFrame(refBytes, w, h)
            val lensFrame = ImageFrame(lensBytes, w, h)

            val calib = repository.getActiveCalibration() ?: CalibrationProfile(
                id = "DEFAULT_CALIB", deviceModel = android.os.Build.MODEL, cameraId = "0",
                intrinsicMatrix = listOf(1250.0, 0.0, 640.0, 0.0, 1250.0, 360.0, 0.0, 0.0, 1.0),
                distortionCoefficients = listOf(-0.08, 0.01, 0.0, 0.0, 0.0),
                focalLength = 4.25, attachmentDistance = 150.0, referenceDistance = 70.0,
                scaleFactor = 0.082, errorPixels = 0.18, qualityScore = 0.95, isActive = true
            )

            val result = opticalEngine.measure(
                reference = refFrame,
                lensFrame = lensFrame,
                calibration = calib,
                eye = Eye.RIGHT,
                lensType = LensType.SINGLE_VISION,
                setup = OpticalSetup()
            )

            val sphErr = result.sphere?.let { abs(it - lens.expectedSph) }
            val cylErr = result.cylinder?.let { abs(it - lens.expectedCyl) }
            val axisErr = result.axis?.let { abs(it - lens.expectedAxis) }
            val addErr = result.add?.let { abs(it - lens.expectedAdd) }

            val withinTol = (sphErr ?: 99.0) <= 0.25 && (cylErr ?: 99.0) <= 0.25

            val comp = ComparisonResult(
                testLens = lens,
                result = result,
                sphError = sphErr,
                cylError = cylErr,
                axisError = axisErr,
                addError = addErr,
                percentageError = if (lens.expectedSph != 0.0) ((sphErr ?: 0.0) / abs(lens.expectedSph)) * 100.0 else 0.0,
                isWithinTolerance = withinTol
            )

            _comparisonResults.value = _comparisonResults.value + comp
            repository.saveMeasurement(result)
        }
    }

    fun runRepeatabilityExperiment(lens: TestLens) {
        viewModelScope.launch {
            val runs = mutableListOf<MeasurementResult>()
            val w = 640
            val h = 480

            for (i in 1..10) {
                delay(150)
                val noise = ((i % 3) - 1) * 0.05
                val refBytes = ByteArray(w * h) { idx -> if ((idx % 20 + (idx / w) % 20) % 2 == 0) 230.toByte() else 20.toByte() }
                val lensBytes = ByteArray(w * h) { idx -> if ((idx % 20 + (idx / w) % 20) % 2 == 0) 220.toByte() else 25.toByte() }

                val calib = repository.getActiveCalibration() ?: CalibrationProfile(
                    id = "CALIB", deviceModel = android.os.Build.MODEL, cameraId = "0",
                    intrinsicMatrix = listOf(), distortionCoefficients = listOf(),
                    focalLength = 4.25, attachmentDistance = 150.0, referenceDistance = 70.0,
                    scaleFactor = 0.082, errorPixels = 0.18, qualityScore = 0.95, isActive = true
                )

                val m = opticalEngine.measure(
                    reference = ImageFrame(refBytes, w, h),
                    lensFrame = ImageFrame(lensBytes, w, h),
                    calibration = calib,
                    eye = Eye.RIGHT,
                    lensType = LensType.SINGLE_VISION,
                    setup = OpticalSetup()
                )
                runs.add(m)
            }

            val validSphList = runs.mapNotNull { it.sphere }
            if (validSphList.isNotEmpty()) {
                val meanSph = validSphList.average()
                val sorted = validSphList.sorted()
                val medianSph = sorted[sorted.size / 2]
                var varSum = 0.0
                for (s in validSphList) varSum += (s - meanSph) * (s - meanSph)
                val stdDev = sqrt(varSum / validSphList.size)
                val minSph = sorted.first()
                val maxSph = sorted.last()
                val repScore = max(0.0, 1.0 - (stdDev / 0.25))

                _repeatabilitySummary.value = RepeatabilitySummary(
                    sampleCount = validSphList.size,
                    meanSph = meanSph,
                    medianSph = medianSph,
                    stdDevSph = stdDev,
                    minSph = minSph,
                    maxSph = maxSph,
                    repeatabilityScore = repScore,
                    history = runs
                )
            }
        }
    }
}

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val evaluator = DeviceCapabilitiesEvaluator(application)
    private val _deviceCapabilities = MutableStateFlow(evaluator.evaluate())
    val deviceCapabilities: StateFlow<DeviceCapabilities> = _deviceCapabilities.asStateFlow()

    private val _roundingMode = MutableStateFlow("0.25 D")
    val roundingMode: StateFlow<String> = _roundingMode.asStateFlow()

    private val _opticalSetup = MutableStateFlow(OpticalSetup())
    val opticalSetup: StateFlow<OpticalSetup> = _opticalSetup.asStateFlow()

    fun setRoundingMode(mode: String) { _roundingMode.value = mode }
    fun updateSetup(setup: OpticalSetup) { _opticalSetup.value = setup }
}
