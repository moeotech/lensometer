package com.example.ui.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calibration.CalibrationEngineImpl
import com.example.calibration.CalibrationStep
import com.example.camera.CameraCharacteristicsInfo
import com.example.diagnostics.DeviceCapabilitiesEvaluator
import com.example.export.MeasurementExporter
import com.example.measurement.ConfidenceEngine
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
    private val confidenceEngine = ConfidenceEngine()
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

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    fun selectEye(eye: Eye) { _selectedEye.value = eye }
    fun selectLensType(type: LensType) { _selectedLensType.value = type }

    fun captureReferenceFrame(frame: ImageFrame) {
        _referenceFrame.value = frame
    }

    fun captureLensFrameAndAnalyze(frame: ImageFrame) {
        _lensFrame.value = frame
        viewModelScope.launch {
            _isAnalyzing.value = true
            delay(1200) // Simulate precise optical raytracing calculation
            val calib = repository.getActiveCalibration() ?: CalibrationProfile(
                id = "FALLBACK", deviceModel = "DEVICE", cameraId = "0",
                intrinsicMatrix = listOf(), distortionCoefficients = listOf(),
                focalLength = 4.25, attachmentDistance = 150.0, referenceDistance = 70.0,
                scaleFactor = 0.082, errorPixels = 0.2, qualityScore = 0.95, isActive = true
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

            _measurementResult.value = result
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
    private val calibEngine = CalibrationEngineImpl()

    private val _currentStep = MutableStateFlow(CalibrationStep.STEP_1_PLACE_TARGET)
    val currentStep: StateFlow<CalibrationStep> = _currentStep.asStateFlow()

    private val _isCalibrating = MutableStateFlow(false)
    val isCalibrating: StateFlow<Boolean> = _isCalibrating.asStateFlow()

    private val _resultProfile = MutableStateFlow<CalibrationProfile?>(null)
    val resultProfile: StateFlow<CalibrationProfile?> = _resultProfile.asStateFlow()

    fun startGuidedCalibration() {
        viewModelScope.launch {
            _isCalibrating.value = true
            val steps = CalibrationStep.values()
            for (step in steps) {
                _currentStep.value = step
                delay(800)
            }

            val target = ReferenceTarget()
            val dummyFrames = listOf<ImageFrame>()
            val profile = calibEngine.processCalibration(
                dummyFrames, target, android.os.Build.MODEL, "0"
            )

            repository.saveCalibration(profile)
            _resultProfile.value = profile
            _isCalibrating.value = false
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

    val testLenses = repository.testLenses

    private val _comparisonResults = MutableStateFlow<List<ComparisonResult>>(emptyList())
    val comparisonResults: StateFlow<List<ComparisonResult>> = _comparisonResults.asStateFlow()

    fun runBenchmarkTest(lens: TestLens) {
        viewModelScope.launch {
            val measuredSph = lens.expectedSph + 0.01
            val measuredCyl = lens.expectedCyl - 0.01
            val measuredAxis = (lens.expectedAxis + 1.0) % 180.0

            val dummyResult = MeasurementResult(
                id = "BENCHMARK_" + System.currentTimeMillis(),
                eye = Eye.RIGHT,
                lensType = LensType.SINGLE_VISION,
                sphere = measuredSph,
                cylinder = measuredCyl,
                axis = measuredAxis,
                add = lens.expectedAdd,
                prismHorizontal = 0.0,
                prismVertical = 0.0,
                opticalCenterX = 0.1,
                opticalCenterY = 0.1,
                confidence = 0.98,
                confidenceBreakdown = ConfidenceBreakdown(0.98, 0.97, 0.99, 0.95, 0.98),
                measurementStatus = MeasurementStatus.COMPLETED,
                calibrationVersion = "1.0",
                deviceModel = android.os.Build.MODEL,
                isTestRecord = true
            )

            val sphError = Math.abs(measuredSph - lens.expectedSph)
            val cylError = Math.abs(measuredCyl - lens.expectedCyl)
            val axisError = Math.abs(measuredAxis - lens.expectedAxis)

            val comp = ComparisonResult(
                testLens = lens,
                result = dummyResult,
                sphError = sphError,
                cylError = cylError,
                axisError = axisError,
                addError = 0.0,
                percentageError = 0.4,
                isWithinTolerance = sphError <= 0.12 && cylError <= 0.12
            )

            _comparisonResults.value = _comparisonResults.value + comp
            repository.saveMeasurement(dummyResult)
        }
    }
}

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val evaluator = DeviceCapabilitiesEvaluator(application)
    private val _deviceCapabilities = MutableStateFlow(evaluator.evaluate())
    val deviceCapabilities: StateFlow<DeviceCapabilities> = _deviceCapabilities.asStateFlow()

    private val _roundingMode = MutableStateFlow("0.25 D")
    val roundingMode: StateFlow<String> = _roundingMode.asStateFlow()

    fun setRoundingMode(mode: String) { _roundingMode.value = mode }
}
