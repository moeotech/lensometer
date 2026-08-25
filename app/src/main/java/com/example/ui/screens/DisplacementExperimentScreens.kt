package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.view.PreviewView
import com.example.models.BaselineSummary
import com.example.models.ControlExperimentResult
import com.example.models.DisplacementExperimentResult
import com.example.models.RepeatabilitySummary
import com.example.ui.theme.*
import com.example.ui.viewmodels.DisplacementExperimentViewModel
import com.example.ui.viewmodels.LiveCheckerboardState
import kotlinx.coroutines.launch

@Composable
fun DisplacementExperimentScreen(
    viewModel: DisplacementExperimentViewModel,
    onNavigateCalibration: () -> Unit,
    onNavigateVisualDebug: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraManager = remember { com.example.camera.CameraXManager(context, lifecycleOwner) }
    val coroutineScope = rememberCoroutineScope()

    val isRunning by viewModel.isRunning.collectAsState()
    val statusMsg by viewModel.statusMessage.collectAsState()
    val expResult by viewModel.experimentResult.collectAsState()
    val baselineSummary by viewModel.baselineSummary.collectAsState()
    
    val liveState by viewModel.liveState.collectAsState()
    val isVisualDebug by viewModel.isVisualDebugEnabled.collectAsState()
    val activeCalibration by viewModel.activeCalibration.collectAsState()
    val hasReference = viewModel.hasReference
    
    val isSetupValid = activeCalibration != null

    DisposableEffect(Unit) {
        cameraManager.start()
        viewModel.startLiveAnalysis(cameraManager)
        onDispose {
            viewModel.stopLiveAnalysis()
            cameraManager.stop()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = "Optical Displacement Experiment", onNavigateBack = onNavigateBack)
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // STEP 1: EXPLAIN THE MEASUREMENT PRINCIPLE
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("MEASUREMENT PRINCIPLE", color = TechBlue, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        """The system does NOT detect the physical lens as an object.
The system measures optical displacement by observing a checkerboard target through the lens.

NO LENS: Camera -> Checkerboard
WITH LENS: Camera -> Optical Lens -> Checkerboard

Then compare the checkerboard corner coordinates.""",
                        color = TechTextPrimary,
                        fontSize = 14.sp
                    )
                }
            }

            // CALIBRATION ACTIONABLE
            if (!isSetupValid) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ErrorRed.copy(alpha = 0.1f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, ErrorRed),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("CALIBRATION: REQUIRED", color = ErrorRed, fontWeight = FontWeight.Bold)
                        Text("Camera calibration is required before measurement.", color = TechTextPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onNavigateCalibration,
                            colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                        ) {
                            Text("START CAMERA CALIBRATION")
                        }
                    }
                }
            }

            // LIVE CAMERA PREVIEW WITH OVERLAY
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(Color.Black)
                    .border(2.dp, if (isSetupValid) TechBlue else ErrorRed)
            ) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FIT_CENTER
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            cameraManager.bindPreview(surfaceProvider)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                
                // VISUAL DEBUG OVERLAY
                if (isVisualDebug) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val canvasWidth = size.width
                        val canvasHeight = size.height
                        
                        // We need the preview resolution to map coordinates correctly. 
                        // Assuming 640x480 for preview ratio mapping here (simplified).
                        val frameW = 640f
                        val frameH = 480f
                        val scaleX = canvasWidth / frameW
                        val scaleY = canvasHeight / frameH
                        
                        // Draw current live reference points
                        liveState.referencePoints.forEach { pt ->
                            drawCircle(
                                color = TechBlue,
                                radius = 4f,
                                center = Offset(pt.first * scaleX, pt.second * scaleY)
                            )
                        }
                        
                        // If we have an experiment result, draw the displacement vectors
                        expResult?.field?.vectors?.forEach { vec ->
                            val start = Offset(vec.refX * scaleX, vec.refY * scaleY)
                            val end = Offset(vec.obsX * scaleX, vec.obsY * scaleY)
                            drawCircle(color = PrecisionGreen, radius = 5f, center = start)
                            drawCircle(color = ErrorRed, radius = 5f, center = end)
                            drawLine(
                                color = Color(0xFF00B0FF),
                                start = start,
                                end = end,
                                strokeWidth = 2f
                            )
                        }
                    }
                }

                // LIVE HUD
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(8.dp)
                ) {
                    Text("CAMERA: READY", color = PrecisionGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("CALIBRATION: ${if(isSetupValid) "READY" else "REQUIRED"}", color = if(isSetupValid) PrecisionGreen else ErrorRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("CHECKERBOARD: ${liveState.message}", color = if(liveState.isDetected) PrecisionGreen else ErrorRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("CORNERS: ${liveState.cornersFound} / 54", color = if(liveState.cornersFound == 54) PrecisionGreen else TechTextPrimary, fontSize = 12.sp)
                    Text("FRAME QUALITY: ${liveState.qualityStatus}", color = if(liveState.qualityStatus == "GOOD") PrecisionGreen else ErrorRed, fontSize = 12.sp)
                    
                    val isMeasurementReady = isSetupValid && liveState.cornersFound == 54 && liveState.qualityStatus == "GOOD"
                    Text("MEASUREMENT: ${if(isMeasurementReady) "READY" else "NOT READY"}", color = if(isMeasurementReady) TechBlue else TechTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { viewModel.toggleVisualDebug() },
                colors = ButtonDefaults.buttonColors(containerColor = if (isVisualDebug) Color(0xFF00B0FF) else TechSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("TOGGLE VISUAL DEBUG")
            }

            Spacer(modifier = Modifier.height(16.dp))

            // STATUS MESSAGE
            statusMsg?.let { msg ->
                Text(
                    text = "Status: $msg",
                    color = Color(0xFF00B0FF),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
            
            // STEPS
            val isMeasurementReady = isSetupValid && liveState.cornersFound == 54 && liveState.qualityStatus == "GOOD"

            // STEP 3: REFERENCE CAPTURE
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("STEP 3: REFERENCE CAPTURE", color = TechBlue, fontWeight = FontWeight.Bold)
                    Text("• Remove the lens.", color = TechTextPrimary)
                    Text("• Place the calibration checkerboard in the measurement position.", color = TechTextPrimary)
                    Text("• The checkerboard must be clearly visible.", color = TechTextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            cameraManager.latestFrame?.let { f -> viewModel.captureReferenceFrame(f) }
                        },
                        enabled = !isRunning && isMeasurementReady,
                        colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("CAPTURE REFERENCE")
                    }
                }
            }
            
            // STEP 4: BASELINE
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("STEP 4: BASELINE", color = TechBlue, fontWeight = FontWeight.Bold)
                    Text("• Keep the lens removed.", color = TechTextPrimary)
                    Text("• Keep the checkerboard fixed.", color = TechTextPrimary)
                    Text("• Capture 10 real camera frames.", color = TechTextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                val frames = mutableListOf<com.example.models.ImageFrame>()
                                var lastTs = 0L
                                for(i in 0 until 10) {
                                    val f = cameraManager.awaitNextFrame(lastTs)
                                    if(f != null) {
                                        frames.add(f)
                                        lastTs = f.timestamp
                                    } else break
                                }
                                viewModel.run10xBaseline(frames)
                            }
                        },
                        enabled = !isRunning && hasReference && isSetupValid,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("CAPTURE 10x BASELINE")
                    }
                }
            }

            // STEP 5: INSERT PHYSICAL LENS & MEASURE
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("STEP 5: INSERT PHYSICAL LENS", color = TechBlue, fontWeight = FontWeight.Bold)
                    Text("• Place the optical lens between the camera and the checkerboard.", color = TechTextPrimary)
                    Text("• Keep the checkerboard fixed.", color = TechTextPrimary)
                    Text("• Center the lens in the measurement area.", color = TechTextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text("LENS MEASUREMENT TARGET: ${if(isMeasurementReady) "READY" else "NOT READY"}", color = if(isMeasurementReady) PrecisionGreen else ErrorRed, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))

                    Button(
                        onClick = {
                            cameraManager.latestFrame?.let { f -> viewModel.runDisplacementExperiment(f) }
                        },
                        enabled = !isRunning && hasReference && isMeasurementReady,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("CAPTURE LENS MEASUREMENT")
                    }
                }
            }

            // RESULTS
            expResult?.let { res ->
                DisplacementResultsCard(
                    res = res,
                    baselineMean = baselineSummary?.meanDisplacementPx,
                    onExportCsv = {
                        val csv = viewModel.exportCsv(res)
                        Toast.makeText(context, "Exported Raw CSV: ${csv.name}", Toast.LENGTH_LONG).show()
                    }
                )
            }
        }
    }
}

@Composable
fun TopAppBar(title: String, onNavigateBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(TechSurface)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "← Back",
            color = Color(0xFF00B0FF),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable { onNavigateBack() }.padding(end = 16.dp)
        )
        Text(text = title, color = TechTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DisplacementResultsCard(
    res: DisplacementExperimentResult,
    baselineMean: Double? = null,
    onExportCsv: () -> Unit
) {
    val signalToBaseline = if (baselineMean != null && baselineMean > 0.001) res.meanMagnitude / baselineMean else 0.0

    Card(
        colors = CardDefaults.cardColors(containerColor = TechSurface),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (res.opticalDisplacementDetected) PrecisionGreen else ErrorRed),
        modifier = Modifier.fillMaxWidth().testTag("displacement_results_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("LENS MEASUREMENT RESULT", fontWeight = FontWeight.Bold, color = TechBlue)
                Text(
                    text = res.statusMessage,
                    color = if (res.field.isValid) PrecisionGreen else ErrorRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (!res.opticalDisplacementDetected && res.field.isValid) {
                Text("NO RELIABLE OPTICAL DISPLACEMENT", color = ErrorRed, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text("Tracked Features: ${res.trackedPointsCount} / 54", color = TechTextPrimary)
            Text("Mean Displacement (px): ${String.format(java.util.Locale.US, "%.2f", res.meanMagnitude)}", color = TechTextPrimary)
            Text("Max Displacement (px): ${String.format(java.util.Locale.US, "%.2f", res.maxDisplacement)}", color = TechTextPrimary)
            Text("Tracking Confidence: ${String.format(java.util.Locale.US, "%.2f", res.trackingConfidence * 100)}%", color = TechTextPrimary)
            
            if (baselineMean != null) {
                Text("Signal-to-Baseline Ratio: ${String.format(java.util.Locale.US, "%.2f", signalToBaseline)}x", color = if (signalToBaseline > 1.2) PrecisionGreen else ErrorRed)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onExportCsv,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00B0FF)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("EXPORT CSV LOG")
            }
        }
    }
}

@Composable
fun VisualDebugScreen(
    viewModel: DisplacementExperimentViewModel,
    onNavigateBack: () -> Unit
) {
    val expResult by viewModel.experimentResult.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = "Visual Debug (54 Corners & Vectors)", onNavigateBack = onNavigateBack)
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("VISUAL DEBUG SPECIFICATION", color = TechBlue, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("• 54 reference corners (blue)", color = TechTextPrimary)
                    Text("• 54 observed corners (green)", color = TechTextPrimary)
                    Text("• DX / DY displacement vectors", color = TechTextPrimary)
                    Text("• Reference -> Observed arrows", color = TechTextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val vectors = expResult?.field?.vectors ?: emptyList()
            Text("Vectors Available: ${vectors.size} / 54", fontWeight = FontWeight.Bold, color = TechTextPrimary)
            Spacer(modifier = Modifier.height(8.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val canvasWidth = size.width
                        val canvasHeight = size.height

                        if (vectors.isNotEmpty()) {
                            val minX = vectors.minOf { minOf(it.refX, it.obsX) }
                            val maxX = vectors.maxOf { maxOf(it.refX, it.obsX) }
                            val minY = vectors.minOf { minOf(it.refY, it.obsY) }
                            val maxY = vectors.maxOf { maxOf(it.refY, it.obsY) }

                            val rangeX = (maxX - minX).coerceAtLeast(1f)
                            val rangeY = (maxY - minY).coerceAtLeast(1f)

                            val scaleX = (canvasWidth - 64f) / rangeX
                            val scaleY = (canvasHeight - 64f) / rangeY
                            val scale = minOf(scaleX, scaleY)

                            val offsetX = 32f - minX * scale + (canvasWidth - 64f - rangeX * scale) / 2f
                            val offsetY = 32f - minY * scale + (canvasHeight - 64f - rangeY * scale) / 2f

                            for (v in vectors) {
                                val rx = v.refX * scale + offsetX
                                val ry = v.refY * scale + offsetY
                                val ox = v.obsX * scale + offsetX
                                val oy = v.obsY * scale + offsetY

                                drawCircle(Color.Blue, radius = 5f, center = Offset(rx, ry))
                                drawCircle(Color.Green, radius = 5f, center = Offset(ox, oy))
                                drawLine(
                                    color = Color(0xFFFF9800),
                                    start = Offset(rx, ry),
                                    end = Offset(ox, oy),
                                    strokeWidth = 2.5f
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text("Legend:", fontWeight = FontWeight.Bold, color = TechTextPrimary)
            Text("• Blue Dots: Reference Checkerboard Corners (54 max)", color = TechTextPrimary, fontSize = 12.sp)
            Text("• Green Dots: Observed Lens/Deformed Corners (54 max)", color = TechTextPrimary, fontSize = 12.sp)
            Text("• Orange Vectors: DX/DY Displacement Vectors & Arrows", color = TechTextPrimary, fontSize = 12.sp)
        }
    }
}
