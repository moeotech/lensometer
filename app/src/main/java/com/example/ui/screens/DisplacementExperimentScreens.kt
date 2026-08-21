package com.example.ui.screens
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.models.DisplacementExperimentResult
import com.example.models.DisplacementVector
import com.example.models.OpticalSetup
import com.example.ui.theme.*
import com.example.ui.viewmodels.DisplacementExperimentViewModel
import java.util.Locale
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplacementExperimentScreen(
    viewModel: DisplacementExperimentViewModel,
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
    val controlResult by viewModel.controlResult.collectAsState()
    val repSummary by viewModel.repeatabilitySummary.collectAsState()
    val selectedCondition by viewModel.selectedCondition.collectAsState()
    val activeCalib by viewModel.activeCalibration.collectAsState()

    var isDevModeEnabled by remember { mutableStateOf(true) }
    
    // Live Camera Quality
    val imageProcessor = remember { com.example.vision.ComputerVisionEngine() }
    var liveQuality by remember { mutableStateOf(com.example.models.ImageQuality(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, false)) }
    var detectedCorners by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        cameraManager.start()
        while(true) {
            val frame = cameraManager.latestFrame
            if (frame != null) {
                liveQuality = imageProcessor.calculateQuality(frame)
                // Optionally run a quick checkerboard detection if native OpenCV is loaded to show corner count
                // But this might be too slow for every frame on the UI thread, so we'll just skip live detection here
                // or just leave it as placeholder for the UI overlay.
            }
            kotlinx.coroutines.delay(500)
        }
    }

    DisposableEffect(Unit) {
        onDispose { cameraManager.stop() }
    }

    val isSetupValid = activeCalib != null &&
            activeCalib!!.cameraToLensMm > 0.0 &&
            activeCalib!!.lensToTargetMm > 0.0 &&
            activeCalib!!.cameraToTargetMm > 0.0 &&
            activeCalib!!.squareSizeMm > 0.0

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Lens Displacement Experiment", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TechTextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateVisualDebug) {
                        Icon(Icons.Default.RemoveRedEye, contentDescription = "Visual Vector Debug", tint = TechBlue)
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
            
            // LIVE CAMERA PREVIEW
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .background(Color.Black, RoundedCornerShape(12.dp))
            ) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        androidx.camera.view.PreviewView(ctx).apply {
                            scaleType = androidx.camera.view.PreviewView.ScaleType.FIT_CENTER
                            cameraManager.bindPreview(this.surfaceProvider)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                
                // Status Overlay
                Column(modifier = Modifier.padding(8.dp).align(Alignment.TopStart)) {
                    Text("CAMERA STATUS: ${if(cameraManager.latestFrame != null) "READY" else "NOT_READY"}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(Color.Black.copy(alpha = 0.5f)).padding(2.dp))
                    Text("CALIBRATION: ${if(isSetupValid) "VALID" else "REQUIRED"}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(Color.Black.copy(alpha = 0.5f)).padding(2.dp))
                    Text("FRAME QUALITY: ${if(liveQuality.acceptable) "GOOD" else "POOR"}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.background(Color.Black.copy(alpha = 0.5f)).padding(2.dp))
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            // EXPERIMENT WORKFLOW
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("EXPERIMENT WORKFLOW", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 12.sp, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    statusMsg?.let { msg ->
                        Text(msg, fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
                    }

                    if (isRunning) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), color = TechBlue)
                    }

                    // STEP 3: CAPTURE REFERENCE
                    Button(
                        onClick = { 
                            val frame = cameraManager.latestFrame
                            if(frame != null) viewModel.captureReference(frame)
                        },
                        enabled = !isRunning && isSetupValid,
                        colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("STEP 3: PLACE NO LENS [ CAPTURE REFERENCE ]")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // STEP 4: BASELINE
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
                        enabled = !isRunning && isSetupValid,
                        colors = ButtonDefaults.buttonColors(containerColor = TechTextSecondary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("STEP 4: BASELINE [ START 10 REAL MEASUREMENTS ]")
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text("Select Lens Condition for Steps 5 & 6:", fontWeight = FontWeight.Bold, color = TechTextPrimary, fontSize = 11.sp)
                    ConditionOption("POSITIVE_SPHERICAL", selectedCondition == "POSITIVE_SPHERICAL") { viewModel.setSelectedCondition("POSITIVE_SPHERICAL") }
                    ConditionOption("NEGATIVE_SPHERICAL", selectedCondition == "NEGATIVE_SPHERICAL") { viewModel.setSelectedCondition("NEGATIVE_SPHERICAL") }

                    Spacer(modifier = Modifier.height(8.dp))

                    // STEP 5: CAPTURE LENS
                    Button(
                        onClick = { 
                            val frame = cameraManager.latestFrame
                            if(frame != null) viewModel.captureLens(frame) 
                        },
                        enabled = !isRunning && isSetupValid,
                        colors = ButtonDefaults.buttonColors(containerColor = PrecisionGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("STEP 5: INSERT PHYSICAL LENS [ CAPTURE LENS ]")
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // STEP 6: REPEATABILITY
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
                                viewModel.run10xRepeatabilityExperiment(frames)
                            }
                        },
                        enabled = !isRunning && isSetupValid,
                        colors = ButtonDefaults.buttonColors(containerColor = TechTextSecondary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("STEP 6: REPEATABILITY [ START 10 REAL MEASUREMENTS ]")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // RESULTS
            expResult?.let { res ->
                DisplacementResultsCard(
                    res = res,
                    baselineMean = baselineSummary?.meanDisplacementPx,
                    onExportCsv = {
                        val csv = viewModel.exportCsv(res)
                        Toast.makeText(context, "Exported Raw CSV: ${csv.name}", Toast.LENGTH_LONG).show()
                    },
                    onOpenVisualDebug = onNavigateVisualDebug
                )
            }
        }
    }
}

@Composable
fun ConditionOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(selectedColor = TechBlue)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            label,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) TechBlue else TechTextPrimary,
            fontSize = 12.sp
        )
    }
}

@Composable
fun DisplacementResultsCard(
    res: DisplacementExperimentResult,
    baselineMean: Double? = null,
    onExportCsv: () -> Unit,
    onOpenVisualDebug: () -> Unit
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
                Text(res.lensLabel, fontWeight = FontWeight.Bold, color = TechBlue)
                Text(
                    text = res.statusMessage,
                    color = if (res.field.isValid) PrecisionGreen else ErrorRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            MetricRow("Tracked Points Count", "${res.trackedPointsCount} points")
            MetricRow("Rejected Points Count", "${res.rejectedPointsCount} points")
            MetricRow("Mean DX", "${String.format(Locale.US, "%+.3f", res.meanDx)} px")
            MetricRow("Mean DY", "${String.format(Locale.US, "%+.3f", res.meanDy)} px")
            MetricRow("StdDev DX (σ)", "${String.format(Locale.US, "%.3f", res.stdDevDx)} px")
            MetricRow("StdDev DY (σ)", "${String.format(Locale.US, "%.3f", res.stdDevDy)} px")
            MetricRow("Mean Displacement Magnitude", "${String.format(Locale.US, "%.3f", res.meanMagnitude)} px")
            MetricRow("Median Displacement", "${String.format(Locale.US, "%.3f", res.medianDisplacementPx)} px")
            MetricRow("StdDev Displacement (σ)", "${String.format(Locale.US, "%.3f", res.stdDevDisplacementPx)} px")
            MetricRow("Max Displacement", "${String.format(Locale.US, "%.2f", res.maxDisplacement)} px")
            MetricRow("Min Displacement", "${String.format(Locale.US, "%.2f", res.minDisplacement)} px")
            MetricRow("Tracking Confidence", "${(res.trackingConfidence * 100).toInt()}%")
            MetricRow("Signal-to-Baseline Ratio", "${String.format(Locale.US, "%.2f", signalToBaseline)}x")

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onExportCsv,
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("export_csv_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export Raw CSV", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onOpenVisualDebug,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("visual_debug_button")
                ) {
                    Icon(Icons.Default.RemoveRedEye, contentDescription = null, tint = TechBlue)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Visual Debug", fontSize = 11.sp, color = TechBlue)
                }
            }
        }
    }
}

@Composable
fun ExpRowSummary(label: String, res: DisplacementExperimentResult?) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = TechTextPrimary)
            if (res != null) {
                Text("Mean Mag: ${String.format(Locale.US, "%.2f", res.meanMagnitude)} px", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TechBlue)
            } else {
                Text("Mean Mag: N/A", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ErrorRed)
            }
        }
        if (res != null) {
            Text("DX: ${String.format(Locale.US, "%+.2f", res.meanDx)} px | DY: ${String.format(Locale.US, "%+.2f", res.meanDy)} px | Points: ${res.trackedPointsCount}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextSecondary)
        } else {
            Text("No measurement data recorded", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextSecondary)
        }
    }
}

@Composable
fun MetricRow(label: String, valStr: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TechTextSecondary, fontSize = 12.sp)
        Text(valStr, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = TechTextPrimary, fontSize = 12.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisualDebugScreen(
    viewModel: DisplacementExperimentViewModel,
    onNavigateBack: () -> Unit
) {
    val expResult by viewModel.experimentResult.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Visual Vector Debug Canvas", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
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
            Text("INTERACTIVE VECTOR DISPLACEMENT MAP", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
            Text("Yellow = Reference Point | Green = Valid Tracked Point | Orange = Low Confidence | Red = Rejected | Line = Vector", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

            Spacer(modifier = Modifier.height(16.dp))

            val vectors = expResult?.field?.vectors ?: createSampleDebugVectors()

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF101216)),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().height(340.dp).testTag("visual_debug_canvas_card")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    val centerX = w / 2f
                    val centerY = h / 2f
                    val lensRadius = min(w, h) * 0.38f

                    // Outer lens boundary
                    drawCircle(
                        color = Color(0xFF1E88E5),
                        radius = lensRadius,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = 2f)
                    )

                    for (v in vectors) {
                        val normRefX = (v.refX / 640f) * w
                        val normRefY = (v.refY / 480f) * h

                        val normObsX = (v.obsX / 640f) * w
                        val normObsY = (v.obsY / 480f) * h

                        val pointColor = when {
                            !v.isValid -> Color(0xFFFF1744) // Red
                            v.isLowConfidence -> Color(0xFFFF9100) // Orange
                            else -> Color(0xFF00E676) // Green
                        }

                        // Reference Point (Yellow)
                        drawCircle(
                            color = Color(0xFFFFEA00),
                            radius = 3.5f,
                            center = Offset(normRefX, normRefY)
                        )

                        // Observed Point
                        drawCircle(
                            color = pointColor,
                            radius = 4.5f,
                            center = Offset(normObsX, normObsY)
                        )

                        // Displacement Vector Line (Amplified 2.5x for clarity)
                        val ampObsX = normRefX + (normObsX - normRefX) * 2.5f
                        val ampObsY = normRefY + (normObsY - normRefY) * 2.5f

                        drawLine(
                            color = pointColor,
                            start = Offset(normRefX, normRefY),
                            end = Offset(ampObsX, ampObsY),
                            strokeWidth = 2.5f
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Interactive Legend and Summary Stats
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("CANVAS LEGEND & STATISTICAL SUMMARY", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LegendBadge("Reference", Color(0xFFFFEA00))
                        LegendBadge("Tracked", Color(0xFF00E676))
                        LegendBadge("Low Conf", Color(0xFFFF9100))
                        LegendBadge("Rejected", Color(0xFFFF1744))
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    expResult?.let { res ->
                        MetricRow("Tracked Points Count", "${res.trackedPointsCount} points")
                        MetricRow("Rejected Points Count", "${res.rejectedPointsCount} points")
                        MetricRow("Mean Displacement Magnitude", "${String.format(Locale.US, "%.3f", res.meanMagnitude)} px")
                        MetricRow("Median Displacement", "${String.format(Locale.US, "%.3f", res.medianDisplacementPx)} px")
                        MetricRow("StdDev Displacement (σ)", "${String.format(Locale.US, "%.3f", res.stdDevDisplacementPx)} px")
                        MetricRow("Max Displacement", "${String.format(Locale.US, "%.2f", res.maxDisplacement)} px")
                    }
                }
            }
        }
    }
}

@Composable
fun LegendBadge(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, shape = RoundedCornerShape(50))
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, fontSize = 10.sp, color = TechTextSecondary)
    }
}

private fun createSampleDebugVectors(): List<DisplacementVector> {
    val list = mutableListOf<DisplacementVector>()
    val cols = 7
    val rows = 7
    val stepX = 640 / (cols + 1)
    val stepY = 480 / (rows + 1)

    var id = 0
    for (r in 1..rows) {
        for (c in 1..cols) {
            val rx = (c * stepX).toFloat()
            val ry = (r * stepY).toFloat()

            val dx = (c - 4) * 2.5f
            val dy = (r - 4) * 2.5f

            list.add(
                DisplacementVector(
                    pointId = id++,
                    refX = rx,
                    refY = ry,
                    obsX = rx + dx,
                    obsY = ry + dy,
                    dx = dx,
                    dy = dy,
                    confidence = 0.95,
                    isValid = true
                )
            )
        }
    }
    return list
}
