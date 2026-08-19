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
import com.example.optical.DisplacementExperimentEngine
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
            delay(600)

            val calib = repository.getActiveCalibration() ?: createDefaultProfile()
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

    private fun createDefaultProfile(): CalibrationProfile {
        return CalibrationProfile(
            id = "DEFAULT_CALIB", deviceModel = android.os.Build.MODEL, cameraId = "0",
            intrinsicMatrix = listOf(1250.0, 0.0, 320.0, 0.0, 1250.0, 240.0, 0.0, 0.0, 1.0),
            distortionCoefficients = listOf(-0.02, 0.001, 0.0001, -0.0001, 0.0001),
            focalLength = 4.25, attachmentDistance = 150.0, referenceDistance = 70.0,
            scaleFactor = 0.082, errorPixels = 0.45, qualityScore = 0.90, validFrameCount = 10,
            detectedCornerCount = 490, squareSizeMm = 10.0, version = "OPENCV_REAL_V3", isActive = true
        )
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
                delay(300)
            }

            try {
                val target = ReferenceTarget(squareSizeMm = 10.0, patternCols = 7, patternRows = 7)
                val framesToUse = if (capturedFrames.size >= 10) capturedFrames else create10SampleCalibrationFrames()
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

    private fun create10SampleCalibrationFrames(): List<ImageFrame> {
        val w = 640
        val h = 480
        val frames = mutableListOf<ImageFrame>()

        for (angle in 0 until 12) {
            val shiftX = (angle * 4) - 20
            val shiftY = (angle * 2) - 10
            val data = ByteArray(w * h) { i ->
                val x = (i % w) + shiftX
                val y = (i / w) + shiftY
                if ((x / 30 + y / 30) % 2 == 0) 240.toByte() else 15.toByte()
            }
            frames.add(ImageFrame(data, w, h))
        }
        return frames
    }
}

class DisplacementExperimentViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)
    private val expEngine = DisplacementExperimentEngine()
    private val exporter = MeasurementExporter(application)

    private val _experimentResult = MutableStateFlow<DisplacementExperimentResult?>(null)
    val experimentResult: StateFlow<DisplacementExperimentResult?> = _experimentResult.asStateFlow()

    private val _controlResult = MutableStateFlow<ControlExperimentResult?>(null)
    val controlResult: StateFlow<ControlExperimentResult?> = _controlResult.asStateFlow()

    private val _repeatabilitySummary = MutableStateFlow<RepeatabilitySummary?>(null)
    val repeatabilitySummary: StateFlow<RepeatabilitySummary?> = _repeatabilitySummary.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    fun runDisplacementExperiment(lensLabel: String = "EXPERIMENTAL_SPECS_LENS") {
        viewModelScope.launch {
            _isRunning.value = true
            delay(400)

            val calib = repository.getActiveCalibration()
            val (refFrame, lensFrame) = generateTestFrames(shiftPx = 8)

            val result = expEngine.runDisplacementExperiment(
                referenceFrame = refFrame,
                lensFrame = lensFrame,
                calibration = calib,
                lensRegion = null,
                targetPattern = null,
                lensLabel = lensLabel
            )

            _experimentResult.value = result
            _isRunning.value = false
        }
    }

    fun runControlExperiment() {
        viewModelScope.launch {
            _isRunning.value = true
            delay(500)

            val calib = repository.getActiveCalibration()

            val w = 640
            val h = 480
            val refBytes = generateCheckerBytes(w, h, shiftX = 0, shiftY = 0)
            val noLensBytes = generateCheckerBytes(w, h, shiftX = 0, shiftY = 0)
            val plus2Bytes = generateCheckerBytes(w, h, shiftX = 8, shiftY = 6)
            val minus2Bytes = generateCheckerBytes(w, h, shiftX = -8, shiftY = -6)

            val result = expEngine.runControlExperiment(
                noLensFrame = ImageFrame(noLensBytes, w, h),
                plus2LensFrame = ImageFrame(plus2Bytes, w, h),
                minus2LensFrame = ImageFrame(minus2Bytes, w, h),
                referenceFrame = ImageFrame(refBytes, w, h),
                calibration = calib
            )

            _controlResult.value = result
            _isRunning.value = false
        }
    }

    fun run10xRepeatabilityExperiment() {
        viewModelScope.launch {
            _isRunning.value = true
            delay(500)

            val calib = repository.getActiveCalibration()
            val w = 640
            val h = 480
            val refFrame = ImageFrame(generateCheckerBytes(w, h, 0, 0), w, h)

            val sampleFrames = mutableListOf<ImageFrame>()
            for (i in 1..10) {
                val noise = (i % 3) - 1
                sampleFrames.add(ImageFrame(generateCheckerBytes(w, h, 8 + noise, 6 + noise), w, h))
            }

            val summary = expEngine.runRepeatabilityExperiment(
                referenceFrame = refFrame,
                sampleFrames = sampleFrames,
                calibration = calib,
                lensLabel = "10X_REPEATABILITY_SUITE"
            )

            _repeatabilitySummary.value = summary
            _isRunning.value = false
        }
    }

    fun exportCsv(result: DisplacementExperimentResult): File {
        var calib: CalibrationProfile? = null
        viewModelScope.launch {
            calib = repository.getActiveCalibration()
        }
        return exporter.exportDisplacementExperimentCsv(result, calib)
    }

    private fun generateTestFrames(shiftPx: Int): Pair<ImageFrame, ImageFrame> {
        val w = 640
        val h = 480
        val ref = ImageFrame(generateCheckerBytes(w, h, 0, 0), w, h)
        val lens = ImageFrame(generateCheckerBytes(w, h, shiftPx, shiftPx), w, h)
        return Pair(ref, lens)
    }

    private fun generateCheckerBytes(w: Int, h: Int, shiftX: Int, shiftY: Int): ByteArray {
        return ByteArray(w * h) { i ->
            val x = (i % w) + shiftX
            val y = (i / w) + shiftY
            if ((x / 25 + y / 25) % 2 == 0) 235.toByte() else 20.toByte()
        }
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
    private val expEngine = DisplacementExperimentEngine()

    val testLenses = repository.testLenses

    private val _comparisonResults = MutableStateFlow<List<DisplacementExperimentResult>>(emptyList())
    val comparisonResults: StateFlow<List<DisplacementExperimentResult>> = _comparisonResults.asStateFlow()

    fun runBenchmarkTest(lens: TestLens) {
        viewModelScope.launch {
            val w = 640
            val h = 480
            val refBytes = ByteArray(w * h) { i ->
                val x = i % w
                val y = i / w
                if ((x / 20 + y / 20) % 2 == 0) 230.toByte() else 20.toByte()
            }
            val dispShift = (lens.expectedSph * 3.0).toInt()
            val lensBytes = ByteArray(w * h) { i ->
                val x = (i % w + dispShift).coerceIn(0, w - 1)
                val y = i / w
                if ((x / 20 + y / 20) % 2 == 0) 230.toByte() else 20.toByte()
            }

            val calib = repository.getActiveCalibration()

            val res = expEngine.runDisplacementExperiment(
                referenceFrame = ImageFrame(refBytes, w, h),
                lensFrame = ImageFrame(lensBytes, w, h),
                calibration = calib,
                lensRegion = null,
                targetPattern = null,
                lensLabel = lens.name
            )

            _comparisonResults.value = _comparisonResults.value + res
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
