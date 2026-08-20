package com.example.calibration

import com.example.models.CalibrationProfile
import com.example.models.ImageFrame
import com.example.models.OpticalSetup
import com.example.models.ReferenceTarget

enum class CalibrationStep(val title: String, val instruction: String) {
    STEP_1_PLACE_TARGET("Place Calibration Target", "Position the physical checkerboard target (e.g. 9x6 inner corners, 10.0 mm square size)."),
    STEP_2_MULTI_ANGLE_CAP("Capture 10+ Views", "Capture at least 10 (prefer 15-20) target frames moved and tilted at varying angles."),
    STEP_3_CORNER_SUBPIX("OpenCV Corner Extraction", "Calling Calib3d.findChessboardCorners and Imgproc.cornerSubPix..."),
    STEP_4_HOMOGRAPHY_CALC("Estimate Homographies", "Computing planar projection homography matrices H_k for each view..."),
    STEP_5_INTRINSIC_SOLVE("Calib3d.calibrateCamera", "Solving camera matrix (fx, fy, cx, cy) & distortion coefficients (k1, k2, p1, p2, k3)..."),
    STEP_6_DISTORTION_SOLVE("Solve Radial & Tangential Distortion", "Fitting non-linear lens distortion model [k1, k2, p1, p2, k3]..."),
    STEP_7_RMS_VERIFY("Verify RMS Reprojection Error", "Verifying RMS reprojection error across all 3D-2D physical point correspondences...")
}

interface CalibrationEngine {
    fun processCalibration(
        frames: List<ImageFrame>,
        target: ReferenceTarget,
        deviceModel: String,
        cameraId: String,
        setup: OpticalSetup? = null
    ): CalibrationProfile
}

class CameraCalibrationEngine : CalibrationEngine {

    private val opencvHelper = OpenCVCalibrationHelper()

    override fun processCalibration(
        frames: List<ImageFrame>,
        target: ReferenceTarget,
        deviceModel: String,
        cameraId: String,
        setup: OpticalSetup?
    ): CalibrationProfile {
        if (setup == null) {
            throw IllegalStateException("Calibration failed: OPTICAL_SETUP_REQUIRED - Optical setup parameters must be explicitly provided.")
        }

        val setupValidation = setup.validate()
        if (setupValidation != null) {
            throw IllegalStateException("Calibration failed: OPTICAL_SETUP_REQUIRED - $setupValidation")
        }

        if (setup.cameraToLensMm <= 0.0 || setup.lensToTargetMm <= 0.0 || setup.cameraToTargetMm <= 0.0 || setup.squareSizeMm <= 0.0) {
            throw IllegalStateException("Calibration failed: OPTICAL_SETUP_REQUIRED - Dimensions cameraToLensMm, lensToTargetMm, cameraToTargetMm, and squareSizeMm must be explicitly configured and > 0.")
        }

        if (!OpenCVManager.isNativeLoaded()) {
            throw IllegalStateException("Calibration failed: OpenCV native library is not loaded or available on this device.")
        }

        if (frames.size < 10) {
            throw IllegalStateException("Calibration failed: At least 10 calibration frames are required (provided ${frames.size}). Please capture additional frames at varying angles.")
        }

        val squareSizeMm = target.squareSizeMm
        val cols = target.patternCols
        val rows = target.patternRows
        val numExpectedCorners = cols * rows

        // 1. Extract 2D Image Points across all frames via OpenCV findChessboardCorners & cornerSubPix
        val validFramePoints = mutableListOf<List<Pair<Double, Double>>>()
        val validFramesList = mutableListOf<ImageFrame>()
        var totalCornersDetected = 0
        var imageWidth = 640
        var imageHeight = 480

        for (frame in frames) {
            imageWidth = frame.width
            imageHeight = frame.height

            val corners = opencvHelper.findChessboardCorners(frame, cols, rows)
            if (corners != null && corners.size == numExpectedCorners) {
                validFramePoints.add(corners)
                validFramesList.add(frame)
                totalCornersDetected += corners.size
            }
        }

        if (validFramePoints.size < 10) {
            throw IllegalStateException("Calibration failed: Only ${validFramePoints.size} out of ${frames.size} frames had valid $cols x $rows checkerboard detections. At least 10 valid frames are required.")
        }

        // Verify angular/positional motion variation between views
        var minCenterX = Double.MAX_VALUE
        var maxCenterX = Double.MIN_VALUE
        for (pts in validFramePoints) {
            val avgX = pts.map { it.first }.average()
            if (avgX < minCenterX) minCenterX = avgX
            if (avgX > maxCenterX) maxCenterX = avgX
        }
        if ((maxCenterX - minCenterX) < 5.0) {
            throw IllegalStateException("Calibration failed: Insufficient view variation between frames (${String.format("%.1f", maxCenterX - minCenterX)} px shift). Please move and tilt the checkerboard between captures.")
        }

        // 2. Run Calib3d.calibrateCamera via OpenCV JNI
        val opencvResult = opencvHelper.calibrateCameraOpenCV(
            validFramesCorners = validFramePoints,
            rawFrames = validFramesList,
            patternCols = cols,
            patternRows = rows,
            squareSizeMm = squareSizeMm,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            deviceModel = deviceModel,
            cameraId = cameraId,
            setup = setup
        ) ?: throw IllegalStateException("Calibration failed: OpenCV Calib3d.calibrateCamera failed to solve intrinsic camera matrix and distortion parameters.")

        if (opencvResult.errorPixels > 2.50) {
            throw IllegalStateException("Calibration failed: RMS reprojection error (${String.format("%.2f", opencvResult.errorPixels)} px) exceeds maximum tolerance threshold (2.50 px). Check target lighting, focus, and flatness.")
        }

        if (opencvResult.maxFrameErrorPixels > 3.50) {
            throw IllegalStateException("Calibration failed: Maximum single-frame reprojection error (${String.format("%.2f", opencvResult.maxFrameErrorPixels)} px) exceeds maximum tolerance threshold (3.50 px). Re-capture outlier frames.")
        }

        return opencvResult
    }
}
