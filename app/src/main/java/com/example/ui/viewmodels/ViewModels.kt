package com.example.ui.viewmodels

import kotlinx.coroutines.isActive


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

data class LiveCheckerboardState(
    val isDetected: Boolean = false,
    val cornersFound: Int = 0,
    val message: String = "NOT DETECTED",
    val qualityStatus: String = "BAD",
    val referencePoints: List<Pair<Float, Float>> = emptyList()
)

class DisplacementExperimentViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)
    private val expEngine = DisplacementExperimentEngine()
    private val exporter = MeasurementExporter(application)
    private val visionEngine = ComputerVisionEngine()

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

    private var _referenceFrame: ImageFrame? = null
    val hasReference: Boolean get() = _referenceFrame != null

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

    private val _liveState = MutableStateFlow(LiveCheckerboardState())
    val liveState: StateFlow<LiveCheckerboardState> = _liveState.asStateFlow()

    private val _isVisualDebugEnabled = MutableStateFlow(false)
    val isVisualDebugEnabled: StateFlow<Boolean> = _isVisualDebugEnabled.asStateFlow()

    private val _opticalSetup = MutableStateFlow(OpticalSetup())
    val opticalSetup: StateFlow<OpticalSetup> = _opticalSetup.asStateFlow()

    fun updateSetup(setup: OpticalSetup) {
        _opticalSetup.value = setup
    }

    private var liveAnalysisJob: kotlinx.coroutines.Job? = null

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

    fun toggleVisualDebug() {
        _isVisualDebugEnabled.value = !_isVisualDebugEnabled.value
    }

    fun buildReferencePrescription(): ReferencePrescription {
        val s = _refSphere.value.toDoubleOrNull() ?: 0.0
        val c = _refCylinder.value.toDoubleOrNull() ?: 0.0
        val a = _refAxis.value.toDoubleOrNull() ?: 0.0
        val add = _refAdd.value.toDoubleOrNull() ?: 0.0
        return ReferencePrescription(s, c, a.toDouble(), add)
    }

    fun startLiveAnalysis(cameraManager: com.example.camera.CameraXManager) {
        if (liveAnalysisJob?.isActive == true) return
        liveAnalysisJob = viewModelScope.launch {
            while (true) {
                val frame = cameraManager.latestFrame
                if (frame != null) {
                    val pattern = try { visionEngine.detectReference(frame, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null }
                    val q = try { visionEngine.calculateQuality(frame) } catch (e: Exception) { null }
                    
                    if (pattern != null && q != null) {
                        _liveState.value = LiveCheckerboardState(
                            isDetected = true,
                            cornersFound = pattern.markerPoints.size,
                            message = "DETECTED",
                            qualityStatus = if (q.acceptable) "GOOD" else "BAD",
                            referencePoints = pattern.markerPoints
                        )
                    } else {
                        _liveState.value = LiveCheckerboardState()
                    }
                }
                kotlinx.coroutines.delay(100)
            }
        }
    }

    fun stopLiveAnalysis() {
        liveAnalysisJob?.cancel()
        liveAnalysisJob = null
    }

    fun captureReferenceFrame(frame: ImageFrame) {
        val calib = _activeCalibration.value
        if (calib == null) {
            _statusMessage.value = "CALIBRATION_REQUIRED"
            return
        }
        val pattern = try { visionEngine.detectReference(frame, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null }
        if (pattern == null) {
            _statusMessage.value = "CHECKERBOARD_NOT_DETECTED"
            return
        }
        if (pattern.markerPoints.size < 54) {
            _statusMessage.value = "INSUFFICIENT_VALID_FEATURES"
            return
        }
        _referenceFrame = frame
        _statusMessage.value = "REFERENCE_CAPTURED"
    }

    fun runDisplacementExperiment(lensFrame: ImageFrame) {
        viewModelScope.launch {
            _isRunning.value = true
            _statusMessage.value = "Analyzing Displacement..."

            val calib = repository.getActiveCalibration()
            val refFrame = _referenceFrame

            if (calib == null) {
                _statusMessage.value = "CALIBRATION_REQUIRED"
                _experimentResult.value = DisplacementExperimentResult(field = com.example.models.MeasuredOpticalField(0, 0, emptyList(), isValid = false, statusMessage = "CALIBRATION_REQUIRED"), statusMessage = "CALIBRATION_REQUIRED")
                _isRunning.value = false
                return@launch
            }

            if (refFrame == null) {
                _statusMessage.value = "REFERENCE_CAPTURE_REQUIRED"
                _isRunning.value = false
                return@launch
            }

            val pattern = try { visionEngine.detectReference(lensFrame, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null }
            if (pattern == null) {
                _statusMessage.value = "CHECKERBOARD_NOT_DETECTED"
                _experimentResult.value = DisplacementExperimentResult(field = com.example.models.MeasuredOpticalField(0, 0, emptyList(), isValid = false, statusMessage = "CHECKERBOARD_NOT_DETECTED"), statusMessage = "CHECKERBOARD_NOT_DETECTED")
                _isRunning.value = false
                return@launch
            }
            if (pattern.markerPoints.size < 54) {
                _statusMessage.value = "INSUFFICIENT_VALID_FEATURES"
                _experimentResult.value = DisplacementExperimentResult(field = com.example.models.MeasuredOpticalField(0, 0, emptyList(), isValid = false, statusMessage = "INSUFFICIENT_VALID_FEATURES"), statusMessage = "INSUFFICIENT_VALID_FEATURES")
                _isRunning.value = false
                return@launch
            }

            val refRx = buildReferencePrescription()
            val result = expEngine.runDisplacementExperiment(
                referenceFrame = refFrame,
                lensFrame = lensFrame,
                calibration = calib,
                lensRegion = null,
                targetPattern = null,
                condition = _selectedCondition.value,
                lensLabel = when (_selectedCondition.value) {
                    "NO_LENS" -> "NO_LENS_BASELINE"
                    "POSITIVE_SPHERICAL" -> "POSITIVE_LENS_${_refSphere.value}D"
                    "NEGATIVE_SPHERICAL" -> "NEGATIVE_LENS_${_refSphere.value}D"
                    else -> "TEST_LENS"
                },
                referencePrescription = refRx
            )

            val undistRef: ImageFrame? = try { visionEngine.undistort(refFrame, calib) } catch(e: Exception) { null }
            val undistLens: ImageFrame? = try { visionEngine.undistort(lensFrame, calib) } catch(e: Exception) { null }

            if (undistRef != null && undistLens != null) {
                _rawImageDebugData.value = RawImageDebugData(
                    referenceFrame = refFrame,
                    lensFrame = lensFrame,
                    undistortedReferenceFrame = undistRef,
                    undistortedLensFrame = undistLens,
                    isDeveloperModeEnabled = true
                )
            }

            _experimentResult.value = result
            _statusMessage.value = result.statusMessage
            _isRunning.value = false
        }
    }

    fun run10xBaseline(sampleFrames: List<ImageFrame>) {
        viewModelScope.launch {
            _isRunning.value = true
            _statusMessage.value = "Running 10x No-Lens Baseline Captures..."

            val calib = repository.getActiveCalibration()
            val refFrame = _referenceFrame

            if (calib == null) {
                _statusMessage.value = "CALIBRATION_REQUIRED"
                _isRunning.value = false
                return@launch
            }

            if (refFrame == null) {
                _statusMessage.value = "REFERENCE_CAPTURE_REQUIRED"
                _isRunning.value = false
                return@launch
            }
            
            if (sampleFrames.isEmpty()) {
                _statusMessage.value = "INVALID_FRAME: No baseline frames provided."
                _isRunning.value = false
                return@launch
            }

            val summary = expEngine.runNoLensBaseline(
                referenceFrame = refFrame,
                noLensFrames = sampleFrames.filter { (try { visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null }) != null && (try { visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null })!!.markerPoints.size == 54 },
                calibration = calib
            )

            _baselineSummary.value = summary
            _statusMessage.value = "10x Baseline complete. Mean noise: ${String.format(java.util.Locale.US, "%.2f", summary.meanDisplacementPx)} px"
            _isRunning.value = false
        }
    }

    fun run10xRepeatabilityExperiment(sampleFrames: List<ImageFrame>) {
        viewModelScope.launch {
            _isRunning.value = true
            _statusMessage.value = "Executing 10x Repeatability Suite..."

            val calib = repository.getActiveCalibration()
            val refFrame = _referenceFrame

            if (calib == null) {
                _statusMessage.value = "CALIBRATION_REQUIRED"
                _isRunning.value = false
                return@launch
            }

            if (refFrame == null) {
                _statusMessage.value = "REFERENCE_CAPTURE_REQUIRED"
                _isRunning.value = false
                return@launch
            }
            
            if (sampleFrames.isEmpty()) {
                _statusMessage.value = "INVALID_FRAME: No lens frames provided."
                _isRunning.value = false
                return@launch
            }

            // Reject if ANY frame lacks checkerboard
            val validFrames = sampleFrames.filter { (try { visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null }) != null && (try { visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null })!!.markerPoints.size == 54 }
            if (validFrames.size < sampleFrames.size) {
                _statusMessage.value = "CHECKERBOARD_NOT_DETECTED"
                _isRunning.value = false
                return@launch
            }

            val baseline = _baselineSummary.value
            if (baseline == null) {
                _statusMessage.value = "BASELINE_REQUIRED"
                _isRunning.value = false
                return@launch
            }
            val baselineMean = baseline.meanDisplacementPx

            val summary = expEngine.runLensRepeatability(
                referenceFrame = refFrame,
                sampleFrames = sampleFrames.filter { (try { visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null }) != null && (try { visionEngine.detectReference(it, _opticalSetup.value.squareSizeMm) } catch (e: Exception) { null })!!.markerPoints.size == 54 },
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

    fun runControlExperiment(noLensFrames: List<ImageFrame>, plus2Frames: List<ImageFrame>, minus2Frames: List<ImageFrame>) {
        viewModelScope.launch {
            _isRunning.value = true
            _statusMessage.value = "Executing 3-Condition Control Experiment (30 Captures)..."

            val calib = repository.getActiveCalibration()
            val refFrame = _referenceFrame

            if (calib == null) {
                _statusMessage.value = "CALIBRATION_REQUIRED"
                _isRunning.value = false
                return@launch
            }
            
            if (refFrame == null) {
                _statusMessage.value = "REFERENCE_CAPTURE_REQUIRED"
                _isRunning.value = false
                return@launch
            }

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
