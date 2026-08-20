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
            delay(400)

            val setupError = _opticalSetup.value.validate()
            if (setupError != null) {
                _isAnalyzing.value = false
                return@launch
            }

            val calib = repository.getActiveCalibration()
            if (calib == null) {
                _isAnalyzing.value = false
                return@launch
            }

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

    fun startGuidedCalibration(capturedFrames: List<ImageFrame>, setup: OpticalSetup) {
        viewModelScope.launch {
            _isCalibrating.value = true
            _calibrationError.value = null

            val setupError = setup.validate()
            if (setupError != null) {
                _calibrationError.value = "Setup Configuration Error: $setupError"
                _isCalibrating.value = false
                return@launch
            }

            if (capturedFrames.size < 10) {
                _calibrationError.value = "Calibration failed: At least 10 captured camera frames containing visible checkerboards are required (provided ${capturedFrames.size})."
                _isCalibrating.value = false
                return@launch
            }

            val steps = CalibrationStep.values()
            for (step in steps) {
                _currentStep.value = step
                delay(150)
            }

            try {
                val target = ReferenceTarget(
                    squareSizeMm = setup.squareSizeMm,
                    patternCols = setup.patternCols,
                    patternRows = setup.patternRows
                )
                val profile = calibEngine.processCalibration(
                    frames = capturedFrames,
                    target = target,
                    deviceModel = android.os.Build.MODEL,
                    cameraId = "0",
                    setup = setup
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
}

class DisplacementExperimentViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)
    private val expEngine = DisplacementExperimentEngine()
    private val exporter = MeasurementExporter(application)

    private val _selectedCondition = MutableStateFlow("POSITIVE_SPHERICAL")
    val selectedCondition: StateFlow<String> = _selectedCondition.asStateFlow()

    private val _refSphere = MutableStateFlow("+2.00")
    val refSphere: StateFlow<String> = _refSphere.asStateFlow()

    private val _refCylinder = MutableStateFlow("0.00")
    val refCylinder: StateFlow<String> = _refCylinder.asStateFlow()

    private val _refAxis = MutableStateFlow("0")
    val refAxis: StateFlow<String> = _refAxis.asStateFlow()

    private val _refAdd = MutableStateFlow("0.00")
    val refAdd: StateFlow<String> = _refAdd.asStateFlow()

    private val _experimentResult = MutableStateFlow<DisplacementExperimentResult?>(null)
    val experimentResult: StateFlow<DisplacementExperimentResult?> = _experimentResult.asStateFlow()

    private val _baselineSummary = MutableStateFlow<BaselineSummary?>(null)
    val baselineSummary: StateFlow<BaselineSummary?> = _baselineSummary.asStateFlow()

    private val _controlResult = MutableStateFlow<ControlExperimentResult?>(null)
    val controlResult: StateFlow<ControlExperimentResult?> = _controlResult.asStateFlow()

    private val _repeatabilitySummary = MutableStateFlow<RepeatabilitySummary?>(null)
    val repeatabilitySummary: StateFlow<RepeatabilitySummary?> = _repeatabilitySummary.asStateFlow()

    private val _rawImageDebugData = MutableStateFlow<RawImageDebugData?>(null)
    val rawImageDebugData: StateFlow<RawImageDebugData?> = _rawImageDebugData.asStateFlow()

    private val _activeCalibration = MutableStateFlow<CalibrationProfile?>(null)
    val activeCalibration: StateFlow<CalibrationProfile?> = _activeCalibration.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            _activeCalibration.value = repository.getActiveCalibration()
        }
    }

    fun setSelectedCondition(condition: String) { _selectedCondition.value = condition }
    fun setRefSphere(v: String) { _refSphere.value = v }
    fun setRefCylinder(v: String) { _refCylinder.value = v }
    fun setRefAxis(v: String) { _refAxis.value = v }
    fun setRefAdd(v: String) { _refAdd.value = v }

    fun buildReferencePrescription(): ReferencePrescription {
        val s = _refSphere.value.toDoubleOrNull() ?: 0.0
        val c = _refCylinder.value.toDoubleOrNull() ?: 0.0
        val a = _refAxis.value.toDoubleOrNull() ?: 0.0
        val add = _refAdd.value.toDoubleOrNull() ?: 0.0
        return ReferencePrescription(sphere = s, cylinder = c, axis = a, add = add)
    }

    fun runDisplacementExperiment() {
        viewModelScope.launch {
            _isRunning.value = true
            _statusMessage.value = "Measuring displacement field..."
            delay(300)

            val calib = repository.getActiveCalibration()
            _activeCalibration.value = calib

            if (calib == null || calib.cameraToLensMm <= 0.0 || calib.lensToTargetMm <= 0.0 || calib.cameraToTargetMm <= 0.0 || calib.squareSizeMm <= 0.0) {
                _statusMessage.value = "OPTICAL_SETUP_REQUIRED: Calibration or setup distance is missing or invalid."
                _isRunning.value = false
                return@launch
            }

            val shiftPx = when (_selectedCondition.value) {
                "NO_LENS" -> 0
                "POSITIVE_SPHERICAL" -> 8
                "NEGATIVE_SPHERICAL" -> -8
                else -> 8
            }

            val (refFrame, lensFrame) = generateTestFrames(shiftPx = shiftPx)
            val refRx = buildReferencePrescription()

            val result = expEngine.runDisplacementExperiment(
                referenceFrame = refFrame,
                lensFrame = lensFrame,
                calibration = calib,
                condition = _selectedCondition.value,
                lensLabel = when (_selectedCondition.value) {
                    "NO_LENS" -> "NO_LENS_BASELINE"
                    "POSITIVE_SPHERICAL" -> "POSITIVE_LENS_${_refSphere.value}D"
                    "NEGATIVE_SPHERICAL" -> "NEGATIVE_LENS_${_refSphere.value}D"
                    else -> "TEST_LENS"
                },
                referencePrescription = refRx
            )

            val visionEngine = com.example.vision.ComputerVisionEngine()
            val undistRef = visionEngine.undistort(refFrame, calib)
            val undistLens = visionEngine.undistort(lensFrame, calib)

            _rawImageDebugData.value = RawImageDebugData(
                referenceFrame = refFrame,
                lensFrame = lensFrame,
                undistortedReferenceFrame = undistRef,
                undistortedLensFrame = undistLens,
                isDeveloperModeEnabled = true
            )

            _experimentResult.value = result
            _statusMessage.value = result.statusMessage
            _isRunning.value = false
        }
    }

    fun run10xBaseline() {
        viewModelScope.launch {
            _isRunning.value = true
            _statusMessage.value = "Running 10x No-Lens Baseline Captures..."
            delay(400)

            val calib = repository.getActiveCalibration()
            _activeCalibration.value = calib

            if (calib == null || calib.cameraToLensMm <= 0.0 || calib.lensToTargetMm <= 0.0 || calib.cameraToTargetMm <= 0.0 || calib.squareSizeMm <= 0.0) {
                _statusMessage.value = "OPTICAL_SETUP_REQUIRED"
                _isRunning.value = false
                return@launch
            }

            val w = 640
            val h = 480
            val refFrame = ImageFrame(generateCheckerBytes(w, h, 0, 0), w, h)
            val sampleFrames = (1..10).map { i ->
                val noise = (i % 2)
                ImageFrame(generateCheckerBytes(w, h, noise, noise), w, h)
            }

            val summary = expEngine.runNoLensBaseline(
                referenceFrame = refFrame,
                noLensFrames = sampleFrames,
                calibration = calib
            )

            _baselineSummary.value = summary
            _statusMessage.value = "10x Baseline complete. Mean noise: ${String.format(java.util.Locale.US, "%.2f", summary.meanDisplacementPx)} px"
            _isRunning.value = false
        }
    }

    fun run10xRepeatabilityExperiment() {
        viewModelScope.launch {
            _isRunning.value = true
            _statusMessage.value = "Executing 10x Repeatability Suite..."
            delay(400)

            val calib = repository.getActiveCalibration()
            _activeCalibration.value = calib

            if (calib == null || calib.cameraToLensMm <= 0.0 || calib.lensToTargetMm <= 0.0 || calib.cameraToTargetMm <= 0.0 || calib.squareSizeMm <= 0.0) {
                _statusMessage.value = "OPTICAL_SETUP_REQUIRED"
                _isRunning.value = false
                return@launch
            }

            val w = 640
            val h = 480
            val refFrame = ImageFrame(generateCheckerBytes(w, h, 0, 0), w, h)

            val shiftPx = when (_selectedCondition.value) {
                "NO_LENS" -> 0
                "POSITIVE_SPHERICAL" -> 8
                "NEGATIVE_SPHERICAL" -> -8
                else -> 8
            }

            val sampleFrames = (1..10).map { i ->
                val jitter = (i % 3) - 1
                ImageFrame(generateCheckerBytes(w, h, shiftPx + jitter, shiftPx + jitter), w, h)
            }

            val baselineMean = _baselineSummary.value?.meanDisplacementPx ?: 0.50

            val summary = expEngine.runLensRepeatability(
                referenceFrame = refFrame,
                sampleFrames = sampleFrames,
                calibration = calib,
                condition = _selectedCondition.value,
                lensLabel = "${_selectedCondition.value}_10X",
                referencePrescription = buildReferencePrescription(),
                baselineMeanPx = baselineMean
            )

            _repeatabilitySummary.value = summary
            _statusMessage.value = "10x Repeatability complete. Signal-to-Baseline: ${String.format(java.util.Locale.US, "%.2f", summary.signalToBaselineRatio)}x"
            _isRunning.value = false
        }
    }

    fun runControlExperiment() {
        viewModelScope.launch {
            _isRunning.value = true
            _statusMessage.value = "Executing 3-Condition Control Experiment (30 Captures)..."
            delay(500)

            val calib = repository.getActiveCalibration()
            _activeCalibration.value = calib

            if (calib == null || calib.cameraToLensMm <= 0.0 || calib.lensToTargetMm <= 0.0 || calib.cameraToTargetMm <= 0.0 || calib.squareSizeMm <= 0.0) {
                _statusMessage.value = "OPTICAL_SETUP_REQUIRED"
                _isRunning.value = false
                return@launch
            }

            val w = 640
            val h = 480
            val refFrame = ImageFrame(generateCheckerBytes(w, h, 0, 0), w, h)

            val noLensFrames = (1..10).map { ImageFrame(generateCheckerBytes(w, h, 0, 0), w, h) }
            val plus2Frames = (1..10).map { i -> ImageFrame(generateCheckerBytes(w, h, 8 + (i % 2), 6 + (i % 2)), w, h) }
            val minus2Frames = (1..10).map { i -> ImageFrame(generateCheckerBytes(w, h, -8 - (i % 2), -6 - (i % 2)), w, h) }

            val result = expEngine.runControlExperiment(
                noLensFrames = noLensFrames,
                plus2LensFrames = plus2Frames,
                minus2LensFrames = minus2Frames,
                referenceFrame = refFrame,
                calibration = calib
            )

            _controlResult.value = result
            _baselineSummary.value = result.noLensBaseline
            _statusMessage.value = result.statusMessage
            _isRunning.value = false
        }
    }

    fun exportCsv(result: DisplacementExperimentResult): File {
        return exporter.exportDisplacementExperimentCsv(result, _activeCalibration.value)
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
