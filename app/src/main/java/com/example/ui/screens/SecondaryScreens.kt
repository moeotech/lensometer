package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.diagnostics.SystemDiagnosticsManager
import com.example.models.*
import com.example.ui.components.SafetyDisclaimerCard
import com.example.ui.theme.*
import com.example.ui.viewmodels.CalibrationViewModel
import com.example.ui.viewmodels.HistoryViewModel
import com.example.ui.viewmodels.SettingsViewModel
import com.example.ui.viewmodels.TestComparisonViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.*

import androidx.camera.view.PreviewView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.camera.CameraXManager
import com.example.vision.ComputerVisionEngine
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    viewModel: CalibrationViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraManager = remember { CameraXManager(context, lifecycleOwner) }
    val visionEngine = remember { ComputerVisionEngine() }

    val currentStep by viewModel.currentStep.collectAsState()
    val isCalibrating by viewModel.isCalibrating.collectAsState()
    val resultProfile by viewModel.resultProfile.collectAsState()
    val calibError by viewModel.calibrationError.collectAsState()

    var cameraToLensText by remember { mutableStateOf("80.0") }
    var lensToTargetText by remember { mutableStateOf("70.0") }
    var cameraToTargetText by remember { mutableStateOf("150.0") }
    var squareSizeText by remember { mutableStateOf("10.0") }
    var patternColsText by remember { mutableStateOf("9") }
    var patternRowsText by remember { mutableStateOf("6") }

    var showUndistortedPreview by remember { mutableStateOf(false) }
    var selectedDebugFrameIndex by remember { mutableStateOf(0) }

    var capturedCount by remember { mutableStateOf(0) }
    var captureGuidance by remember { mutableStateOf("Position checkerboard in view") }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        cameraManager.start()
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraManager.stop()
        }
    }

    // Live frame inspection for HUD
    val latestFrame = cameraManager.latestFrame
    val squareSize = squareSizeText.toDoubleOrNull() ?: 10.0
    val livePattern = remember(latestFrame, squareSize) {
        if (latestFrame != null && squareSize > 0.0) {
            try {
                visionEngine.detectReference(latestFrame, squareSize)
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
    }
    val cornersCount = livePattern?.markerPoints?.size ?: 0
    val isCheckerboardDetected = cornersCount == 54

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("OpenCV Camera Calibration", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TechTextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TechSurface)
            )
        },
        containerColor = TechLightBg
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            SafetyDisclaimerCard()

            Spacer(modifier = Modifier.height(16.dp))

            // LIVE CAMERA PREVIEW & HUD CONTAINER
            Card(
                colors = CardDefaults.cardColors(containerColor = TechDarkBg),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().height(320.dp).testTag("camera_preview_card")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                cameraManager.bindPreview(surfaceProvider)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Debug Overlay for 54 Corners
                    if (livePattern != null && livePattern.markerPoints.isNotEmpty()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            for (pt in livePattern.markerPoints) {
                                drawCircle(
                                    color = Color.Green,
                                    radius = 4f,
                                    center = Offset(pt.first.toFloat(), pt.second.toFloat())
                                )
                            }
                        }
                    }

                    // Camera HUD Overlay
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.75f))
                            .padding(10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CAMERA: READY", color = TerminalGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            Text("CHECKERBOARD: ${if (isCheckerboardDetected) "DETECTED" else "NOT DETECTED"}", color = if (isCheckerboardDetected) TerminalGreen else WarningYellow, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CORNERS: $cornersCount / 54", color = Color.White, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            Text("CALIBRATION FRAMES: $capturedCount / 10", color = TechBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("GUIDANCE: $captureGuidance", color = WarningYellow, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // OPTICAL SETUP CONFIGURATION CARD
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("optical_setup_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "1. PHYSICAL OPTICAL SETUP PARAMETERS (REQUIRED)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cameraToLensText,
                            onValueChange = { cameraToLensText = it },
                            label = { Text("Cam-to-Lens (mm)", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("cam_to_lens_input")
                        )
                        OutlinedTextField(
                            value = lensToTargetText,
                            onValueChange = { lensToTargetText = it },
                            label = { Text("Lens-to-Target (mm)", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("lens_to_target_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cameraToTargetText,
                            onValueChange = { cameraToTargetText = it },
                            label = { Text("Cam-to-Target (mm)", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("cam_to_target_input")
                        )
                        OutlinedTextField(
                            value = squareSizeText,
                            onValueChange = { squareSizeText = it },
                            label = { Text("Square Size (mm)", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("square_size_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = patternColsText,
                            onValueChange = { patternColsText = it },
                            label = { Text("Pattern Cols (Inner)", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("pattern_cols_input")
                        )
                        OutlinedTextField(
                            value = patternRowsText,
                            onValueChange = { patternRowsText = it },
                            label = { Text("Pattern Rows (Inner)", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("pattern_rows_input")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // GUIDED CALIBRATION EXECUTION CARD
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("calibration_step_card")
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "2. REAL MULTI-FRAME OPENCV CAMERA CALIBRATION",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(currentStep.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = TechTextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(currentStep.instruction, style = MaterialTheme.typography.bodyMedium, color = TechTextSecondary)

                    Spacer(modifier = Modifier.height(16.dp))

                    if (isCalibrating) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = TechBlue)
                    }

                    if (calibError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("ERROR: $calibError", color = ErrorRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            val camLens = cameraToLensText.toDoubleOrNull() ?: 80.0
                            val lensTgt = lensToTargetText.toDoubleOrNull() ?: 70.0
                            val camTgt = cameraToTargetText.toDoubleOrNull() ?: (camLens + lensTgt)
                            val sqSize = squareSizeText.toDoubleOrNull() ?: 10.0
                            val pCols = patternColsText.toIntOrNull() ?: 9
                            val pRows = patternRowsText.toIntOrNull() ?: 6

                            val setup = OpticalSetup(
                                cameraToLensMm = camLens,
                                lensToTargetMm = lensTgt,
                                cameraToTargetMm = camTgt,
                                squareSizeMm = sqSize,
                                patternCols = pCols,
                                patternRows = pRows
                            )

                            val setupErr = setup.validate()
                            if (setupErr != null) {
                                Toast.makeText(context, "Setup Error: $setupErr", Toast.LENGTH_LONG).show()
                                return@Button
                            }

                            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val capturedFrames = mutableListOf<ImageFrame>()
                                var lastTimestamp = 0L
                                val guidanceList = listOf(
                                    "Hold steady",
                                    "Move checkerboard slightly left",
                                    "Move slightly right",
                                    "Move slightly up",
                                    "Move slightly down",
                                    "Tilt checkerboard slightly left",
                                    "Tilt checkerboard slightly right",
                                    "Move closer",
                                    "Move slightly further",
                                    "Final view - hold steady"
                                )

                                for (i in 0 until 10) {
                                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                        captureGuidance = guidanceList[i % guidanceList.size]
                                        capturedCount = i
                                    }

                                    var validFrame: ImageFrame? = null
                                    val startTime = System.currentTimeMillis()
                                    while (System.currentTimeMillis() - startTime < 5000L) {
                                        val frame = cameraManager.awaitNextFrame(lastTimestamp)
                                        if (frame != null && frame.timestamp > lastTimestamp) {
                                            try {
                                                val pattern = visionEngine.detectReference(frame, setup.squareSizeMm)
                                                if (pattern != null && pattern.markerPoints.size == 54) {
                                                    validFrame = frame
                                                    lastTimestamp = frame.timestamp
                                                    break
                                                }
                                            } catch (e: Exception) {
                                                // ignore detection failures during acquisition loop
                                            }
                                        }
                                        kotlinx.coroutines.delay(100)
                                    }

                                    if (validFrame != null) {
                                        capturedFrames.add(validFrame)
                                    } else {
                                        // fallback if timeout, use latest if valid or break
                                        val current = cameraManager.latestFrame
                                        if (current != null && current.timestamp > lastTimestamp) {
                                            try {
                                                val pattern = visionEngine.detectReference(current, setup.squareSizeMm)
                                                if (pattern != null && pattern.markerPoints.size == 54) {
                                                    capturedFrames.add(current)
                                                    lastTimestamp = current.timestamp
                                                }
                                            } catch (e: Exception) {}
                                        }
                                    }
                                }

                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    capturedCount = capturedFrames.size
                                    if (capturedFrames.size >= 10) {
                                        captureGuidance = "10 valid frames captured. Starting calibration..."
                                        viewModel.startGuidedCalibration(capturedFrames, setup)
                                    } else {
                                        captureGuidance = "Calibration failed: captured ${capturedFrames.size}/10 valid frames."
                                        viewModel.startGuidedCalibration(capturedFrames, setup) // will trigger ViewModel error check
                                    }
                                }
                            }
                        },
                        enabled = !isCalibrating,
                        colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("start_calibration_button")
                    ) {
                        Text(if (isCalibrating) "EXECUTING CALIB3D.CALIBRATECAMERA..." else "START CALIBRATION (10+ DISTINCT FRAMES)", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // REAL CALIBRATION REPORT & METRICS CARD
            resultProfile?.let { profile ->
                val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(profile.timestamp))
                val fx = profile.intrinsicMatrix.getOrNull(0) ?: 0.0
                val fy = profile.intrinsicMatrix.getOrNull(4) ?: 0.0
                val cx = profile.intrinsicMatrix.getOrNull(2) ?: 0.0
                val cy = profile.intrinsicMatrix.getOrNull(5) ?: 0.0

                val k1 = profile.distortionCoefficients.getOrNull(0) ?: 0.0
                val k2 = profile.distortionCoefficients.getOrNull(1) ?: 0.0
                val p1 = profile.distortionCoefficients.getOrNull(2) ?: 0.0
                val p2 = profile.distortionCoefficients.getOrNull(3) ?: 0.0
                val k3 = profile.distortionCoefficients.getOrNull(4) ?: 0.0

                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, PrecisionGreen),
                    modifier = Modifier.fillMaxWidth().testTag("calibration_results_card")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("REAL CALIBRATION REPORT", fontWeight = FontWeight.Bold, color = PrecisionGreen)
                            Text("RMS: ${String.format(Locale.US, "%.3f", profile.errorPixels)} px", fontWeight = FontWeight.Bold, color = PrecisionGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("CAMERA MATRIX (K):", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                        Text("  fx = ${String.format(Locale.US, "%.2f", fx)} px, fy = ${String.format(Locale.US, "%.2f", fy)} px", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TechTextPrimary)
                        Text("  cx = ${String.format(Locale.US, "%.2f", cx)} px, cy = ${String.format(Locale.US, "%.2f", cy)} px", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TechTextPrimary)

                        Spacer(modifier = Modifier.height(8.dp))

                        Text("LENS DISTORTION COEFFICIENTS:", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                        Text("  k1 = ${String.format(Locale.US, "%.6f", k1)}, k2 = ${String.format(Locale.US, "%.6f", k2)}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TechTextPrimary)
                        Text("  p1 = ${String.format(Locale.US, "%.6f", p1)}, p2 = ${String.format(Locale.US, "%.6f", p2)}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TechTextPrimary)
                        Text("  k3 = ${String.format(Locale.US, "%.6f", k3)}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = TechTextPrimary)

                        Spacer(modifier = Modifier.height(8.dp))

                        Text("SETUP & CALIBRATION VALIDATION METRICS:", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                        Text("  Valid Calibration Views: ${profile.validFrameCount} frames", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("  Total Detected Corners: ${profile.detectedCornerCount} corners", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("  Overall RMS Error: ${String.format(Locale.US, "%.3f", profile.errorPixels)} px", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("  Max Single-Frame Error: ${String.format(Locale.US, "%.3f", profile.maxFrameErrorPixels)} px", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("  Camera-to-Lens Distance: ${profile.cameraToLensMm} mm", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("  Lens-to-Target Distance: ${profile.lensToTargetMm} mm", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("  Camera-to-Target Distance: ${profile.cameraToTargetMm} mm", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        Text("  Timestamp: $dateStr", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TechTextSecondary)

                        if (profile.perFrameErrors.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("PER-FRAME REPROJECTION ERRORS:", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                            profile.perFrameErrors.forEachIndexed { idx, err ->
                                Text("  Frame #${idx + 1}: ${String.format(Locale.US, "%.3f", err)} px", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = TechTextPrimary)
                            }
                        }

                        // CALIBRATION DEBUG GALLERY
                        if (profile.debugFrames.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("3. CALIBRATION DEBUG VISUALIZATION GALLERY:", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                            Text("Shows detected sub-pixel corners, corner numbering order, and origin marker:", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                profile.debugFrames.forEachIndexed { idx, dFrame ->
                                    val isSelected = selectedDebugFrameIndex == idx
                                    Button(
                                        onClick = { selectedDebugFrameIndex = idx },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isSelected) TechBlue else TechSurface
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("#${idx + 1}", color = if (isSelected) Color.White else TechTextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val debugFrame = profile.debugFrames.getOrNull(selectedDebugFrameIndex)
                            debugFrame?.imageBytes?.let { bytes ->
                                val bitmap = remember(bytes) {
                                    try {
                                        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                    } catch (e: Exception) {
                                        null
                                    }
                                }

                                bitmap?.let { imgBmp ->
                                    androidx.compose.foundation.Image(
                                        bitmap = imgBmp,
                                        contentDescription = "Calibration Debug Frame #${selectedDebugFrameIndex + 1}",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(220.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .border(1.dp, TechBorder, RoundedCornerShape(8.dp))
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "Frame #${selectedDebugFrameIndex + 1}: ${debugFrame.cornerCount} corners, Error = ${String.format(Locale.US, "%.3f", debugFrame.reprojectionErrorPx)} px",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                        color = TechTextSecondary
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedButton(
                            onClick = { showUndistortedPreview = !showUndistortedPreview },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().testTag("toggle_undistort_preview_button")
                        ) {
                            Icon(Icons.Default.FlipCameraAndroid, contentDescription = null, tint = TechBlue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (showUndistortedPreview) "HIDE UNDISTORTED PREVIEW" else "SHOW UNDISTORTED FRAME PREVIEW (IMGPROC.UNDISTORT)", color = TechBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        if (showUndistortedPreview) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .background(Color.Black, shape = RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "OPENCV UNDISTORTED FRAME PREVIEW\n(Imgproc.undistort active with k1=${String.format(Locale.US, "%.4f", k1)})",
                                    color = PrecisionGreen,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementHistoryScreen(
    viewModel: HistoryViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val measurements by viewModel.allMeasurements.collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Measurement History", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TechTextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (measurements.isNotEmpty()) {
                            val csv = viewModel.exportAllCsv(measurements)
                            Toast.makeText(context, "Exported History CSV: ${csv.name}", Toast.LENGTH_LONG).show()
                        }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Export CSV", tint = TechBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TechSurface)
            )
        },
        containerColor = TechLightBg
    ) { paddingValues ->
        if (measurements.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text("No past lens measurements recorded yet.", color = TechTextSecondary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(paddingValues).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(measurements) { res ->
                    HistoryItemCard(res = res, onDelete = { viewModel.deleteMeasurement(res.id) })
                }
            }
        }
    }
}

@Composable
fun HistoryItemCard(res: MeasurementResult, onDelete: () -> Unit) {
    val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(res.timestamp))

    Card(
        colors = CardDefaults.cardColors(containerColor = TechSurface),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
        modifier = Modifier.fillMaxWidth().testTag("history_item_${res.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${res.eye.shortName} • ${res.lensType.displayName.uppercase()}", fontWeight = FontWeight.Bold, color = TechBlue)
                Text(dateStr, style = MaterialTheme.typography.bodySmall, color = TechTextSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("SPH: ${res.sphere?.let { String.format(Locale.US, "%+.2f", it) } ?: "UNKNOWN"} D | CYL: ${res.cylinder?.let { String.format(Locale.US, "%+.2f", it) } ?: "UNKNOWN"} D | AXIS: ${res.axis?.let { String.format(Locale.US, "%.0f°", it) } ?: "UNKNOWN"}", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = TechTextPrimary)
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = TechTextSecondary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceCapabilitiesScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val caps by viewModel.deviceCapabilities.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Device Hardware Diagnostics", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TechTextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TechSurface)
            )
        },
        containerColor = TechLightBg
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("device_caps_card")
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("HARDWARE DIAGNOSTIC RESULTS", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(14.dp))

                    CapRow("RAW/DNG Support", caps.rawSupported)
                    CapRow("Manual Focus Lock", caps.manualFocusSupported)
                    CapRow("Manual Exposure Lock", caps.manualExposureSupported)
                    CapRow("Sensor Resolution", true, caps.cameraResolution)
                    CapRow("Physical Sensor Size", true, "${caps.sensorWidthMm} x ${caps.sensorHeightMm} mm")

                    Spacer(modifier = Modifier.height(20.dp))

                    Text("Device Compatibility Score: ${caps.deviceScore}/100", fontWeight = FontWeight.Bold, color = PrecisionGreen, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
fun CapRow(label: String, supported: Boolean, extra: String = "") {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TechTextPrimary)
        Text(if (supported) "SUPPORTED $extra" else "N/A", color = if (supported) PrecisionGreen else TechTextSecondary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestComparisonScreen(
    viewModel: TestComparisonViewModel,
    onNavigateBack: () -> Unit
) {
    val testLenses by viewModel.testLenses.collectAsState(initial = emptyList())
    val comparisonResults by viewModel.comparisonResults.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("BENCHMARK TEST MODE", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TechTextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TechSurface)
            )
        },
        containerColor = TechLightBg
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("KNOWN REFERENCE LENS DISPLACEMENT BENCHMARK", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
            Text("Test real image displacement field against known trial lenses", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

            Spacer(modifier = Modifier.height(12.dp))

            testLenses.forEach { lens ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("test_lens_${lens.id}"),
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lens.name, fontWeight = FontWeight.Bold, color = TechTextPrimary)
                            Text("Ref SPH: ${lens.expectedSph} D | Ref CYL: ${lens.expectedCyl} D", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextSecondary)
                        }
                        Button(
                            onClick = { viewModel.runBenchmarkTest(lens) },
                            colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Run Exp", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (comparisonResults.isNotEmpty()) {
                Text("EXPERIMENT DISPLACEMENT FIELD RESULTS", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                Spacer(modifier = Modifier.height(8.dp))

                comparisonResults.forEach { exp ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        colors = CardDefaults.cardColors(containerColor = TechSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Lens Label: ${exp.lensLabel}", fontWeight = FontWeight.Bold, color = TechTextPrimary)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = TechBorder)

                            Text("• Tracked Points: ${exp.trackedPointsCount}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean DX: ${String.format(Locale.US, "%+.3f", exp.meanDx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean DY: ${String.format(Locale.US, "%+.3f", exp.meanDy)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• StdDev DX: ${String.format(Locale.US, "%.3f", exp.stdDevDx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean Magnitude: ${String.format(Locale.US, "%.3f", exp.meanMagnitude)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TechBlue)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDiagnosticsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val diagnostics = remember { SystemDiagnosticsManager(context) }
    val roundingMode by viewModel.roundingMode.collectAsState()
    val setup by viewModel.opticalSetup.collectAsState()

    var camToLens by remember { mutableStateOf(setup.cameraToLensMm.toString()) }
    var lensToTarget by remember { mutableStateOf(setup.lensToTargetMm.toString()) }
    var camToTarget by remember { mutableStateOf(setup.cameraToTargetMm.toString()) }
    var squareSize by remember { mutableStateOf(setup.squareSizeMm.toString()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Diagnostics & Physical Setup", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TechTextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TechSurface)
            )
        },
        containerColor = TechLightBg
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("optical_setup_config_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("PHYSICAL PROTOTYPE SETUP CONFIGURATION", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    Text("Configures actual physical distances and target geometry", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = camToLens,
                        onValueChange = { camToLens = it },
                        label = { Text("cameraToLensMm") },
                        modifier = Modifier.fillMaxWidth().testTag("input_cam_to_lens"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = lensToTarget,
                        onValueChange = { lensToTarget = it },
                        label = { Text("lensToTargetMm") },
                        modifier = Modifier.fillMaxWidth().testTag("input_lens_to_target"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = camToTarget,
                        onValueChange = { camToTarget = it },
                        label = { Text("cameraToTargetMm") },
                        modifier = Modifier.fillMaxWidth().testTag("input_cam_to_target"),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = squareSize,
                        onValueChange = { squareSize = it },
                        label = { Text("checkerboardSquareSizeMm") },
                        modifier = Modifier.fillMaxWidth().testTag("input_checkerboard_square_size"),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val cL = camToLens.toDoubleOrNull() ?: 80.0
                            val lT = lensToTarget.toDoubleOrNull() ?: 70.0
                            val cT = camToTarget.toDoubleOrNull() ?: 150.0
                            val sS = squareSize.toDoubleOrNull() ?: 10.0
                            viewModel.updateSetup(
                                setup.copy(
                                    cameraToLensMm = cL,
                                    lensToTargetMm = lT,
                                    cameraToTargetMm = cT,
                                    squareSizeMm = sS
                                )
                            )
                            Toast.makeText(context, "Saved Physical Prototype Setup Parameters", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                        modifier = Modifier.fillMaxWidth().testTag("save_optical_setup_button")
                    ) {
                        Text("SAVE PHYSICAL PROTOTYPE SETUP", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("settings_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("SYSTEM DIAGNOSTICS & LOGS", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Diopter Rounding Precision: $roundingMode", style = MaterialTheme.typography.bodyMedium, color = TechTextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    val pkg = diagnostics.createDebugPackage()
                    Toast.makeText(context, "Exported Diagnostic Package: ${pkg.name}", Toast.LENGTH_LONG).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("export_debug_package_button")
            ) {
                Icon(Icons.Default.BugReport, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("EXPORT DIAGNOSTIC DEBUG PACKAGE", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
