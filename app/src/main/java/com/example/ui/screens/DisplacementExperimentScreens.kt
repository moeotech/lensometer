package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.DisplacementExperimentResult
import com.example.models.DisplacementVector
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
    val isRunning by viewModel.isRunning.collectAsState()
    val expResult by viewModel.experimentResult.collectAsState()
    val controlResult by viewModel.controlResult.collectAsState()
    val repSummary by viewModel.repeatabilitySummary.collectAsState()

    var activeTab by remember { mutableStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Displacement Field Experiment", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TechTextPrimary)
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateVisualDebug) {
                        Icon(Icons.Default.RemoveRedEye, contentDescription = "Visual Debug Mode", tint = TechBlue)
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
            // Mode Tabs
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = TechSurface,
                contentColor = TechBlue
            ) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }) {
                    Text("1. Single Lens", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }) {
                    Text("2. Control Exp", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }) {
                    Text("3. 10x Repeat", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (activeTab == 0) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                    modifier = Modifier.fillMaxWidth().testTag("single_displacement_exp_card")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("REAL IMAGE DISPLACEMENT MEASUREMENT", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                        Text("Measures pixel displacement field without prescription conversion", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = { viewModel.runDisplacementExperiment() },
                            enabled = !isRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("run_single_exp_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isRunning) "MEASURING VECTOR FIELD..." else "RUN DISPLACEMENT MEASUREMENT", fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        if (isRunning) {
                            Spacer(modifier = Modifier.height(12.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = TechBlue)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                expResult?.let { res ->
                    DisplacementResultsCard(
                        res = res,
                        onExportCsv = {
                            val csv = viewModel.exportCsv(res)
                            Toast.makeText(context, "Exported Raw CSV: ${csv.name}", Toast.LENGTH_LONG).show()
                        },
                        onOpenVisualDebug = onNavigateVisualDebug
                    )
                }
            } else if (activeTab == 1) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                    modifier = Modifier.fillMaxWidth().testTag("control_experiment_card")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("THREE-LENS CONTROL EXPERIMENT (No Lens vs +2.00D vs -2.00D)", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                        Text("Proves optical contrast between +2.00D, No Lens, and -2.00D", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = { viewModel.runControlExperiment() },
                            enabled = !isRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("run_control_exp_button")
                        ) {
                            Text(if (isRunning) "ANALYZING 3 CONTROL LENSES..." else "RUN THREE-LENS CONTROL EXPERIMENT", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                controlResult?.let { ctrl ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = TechSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (ctrl.isDisplacementPatternDetected) PrecisionGreen else ErrorRed),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = ctrl.statusMessage.uppercase(),
                                fontWeight = FontWeight.Bold,
                                color = if (ctrl.isDisplacementPatternDetected) PrecisionGreen else ErrorRed,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            ExpRowSummary("No Lens Baseline", ctrl.noLensResult)
                            ExpRowSummary("Known +2.00 D Lens", ctrl.plus2LensResult)
                            ExpRowSummary("Known -2.00 D Lens", ctrl.minus2LensResult)
                        }
                    }
                }
            } else {
                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                    modifier = Modifier.fillMaxWidth().testTag("repeatability_10x_card")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("10X REPEATABILITY SUITE", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                        Text("Evaluates mean displacement & standard deviation across 10 repeat captures", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = { viewModel.run10xRepeatabilityExperiment() },
                            enabled = !isRunning,
                            colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("run_10x_repeatability_button")
                        ) {
                            Text(if (isRunning) "RUNNING 10X CAPTURES..." else "EXECUTE 10X REPEATABILITY SUITE", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                repSummary?.let { rep ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = TechSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, PrecisionGreen),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text("10X REPEATABILITY STATISTICAL SUMMARY", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(12.dp))

                            Text("• Sample Count: ${rep.sampleCount}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean DX: ${String.format(Locale.US, "%.3f", rep.meanDx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean DY: ${String.format(Locale.US, "%.3f", rep.meanDy)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• StdDev DX (σ): ${String.format(Locale.US, "%.3f", rep.stdDevDx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TechBlue)
                            Text("• StdDev DY (σ): ${String.format(Locale.US, "%.3f", rep.stdDevDy)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TechBlue)
                            Text("• Mean Magnitude: ${String.format(Locale.US, "%.3f", rep.meanMagnitude)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Repeatability Score: ${(rep.repeatabilityScore * 100).toInt()}%", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrecisionGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DisplacementResultsCard(
    res: DisplacementExperimentResult,
    onExportCsv: () -> Unit,
    onOpenVisualDebug: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = TechSurface),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (res.opticalDisplacementDetected) PrecisionGreen else ErrorRed),
        modifier = Modifier.fillMaxWidth().testTag("displacement_results_card")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(res.lensLabel, fontWeight = FontWeight.Bold, color = TechBlue)
                Text(
                    text = if (res.opticalDisplacementDetected) "DISPLACEMENT DETECTED" else "NO DISPLACEMENT",
                    color = if (res.opticalDisplacementDetected) PrecisionGreen else ErrorRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            MetricRow("Tracked Features Count", "${res.trackedPointsCount} points")
            MetricRow("Mean DX", "${String.format(Locale.US, "%+.3f", res.meanDx)} px")
            MetricRow("Mean DY", "${String.format(Locale.US, "%+.3f", res.meanDy)} px")
            MetricRow("StdDev DX (σ)", "${String.format(Locale.US, "%.3f", res.stdDevDx)} px")
            MetricRow("StdDev DY (σ)", "${String.format(Locale.US, "%.3f", res.stdDevDy)} px")
            MetricRow("Max Displacement", "${String.format(Locale.US, "%.2f", res.maxDisplacement)} px")
            MetricRow("Min Displacement", "${String.format(Locale.US, "%.2f", res.minDisplacement)} px")
            MetricRow("Tracking Confidence", "${(res.trackingConfidence * 100).toInt()}%")

            Spacer(modifier = Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onExportCsv,
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Export Raw CSV", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onOpenVisualDebug,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.RemoveRedEye, contentDescription = null, tint = TechBlue)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Visual Vector Debug", fontSize = 11.sp, color = TechBlue)
                }
            }
        }
    }
}

@Composable
fun ExpRowSummary(label: String, res: DisplacementExperimentResult) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = TechTextPrimary)
            Text("Mean Mag: ${String.format(Locale.US, "%.2f", res.meanMagnitude)} px", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = TechBlue)
        }
        Text("DX: ${String.format(Locale.US, "%+.2f", res.meanDx)} px | DY: ${String.format(Locale.US, "%+.2f", res.meanDy)} px | Points: ${res.trackedPointsCount}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextSecondary)
    }
}

@Composable
fun MetricRow(label: String, valStr: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TechTextSecondary)
        Text(valStr, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = TechTextPrimary)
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
            Text("Green = Valid tracked feature | Red = Low confidence / Invalid feature | Arrow = dx/dy vector", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

            Spacer(modifier = Modifier.height(16.dp))

            val vectors = expResult?.field?.vectors ?: createSampleDebugVectors()

            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Black),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().height(320.dp).testTag("visual_debug_canvas_card")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Draw lens boundary circle
                    val centerX = w / 2f
                    val centerY = h / 2f
                    val lensRadius = min(w, h) * 0.38f

                    drawCircle(
                        color = Color(0xFF388E3C),
                        radius = lensRadius,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = 3f)
                    )

                    // Draw Grid Reference Features & Displacement Vectors
                    for (v in vectors) {
                        val normRefX = (v.refX / 640f) * w
                        val normRefY = (v.refY / 480f) * h

                        val normObsX = (v.obsX / 640f) * w
                        val normObsY = (v.obsY / 480f) * h

                        val isGood = v.isValid && v.confidence > 0.35
                        val pointColor = if (isGood) Color(0xFF00E676) else Color(0xFFFF1744)

                        // Reference feature point
                        drawCircle(
                            color = Color.Yellow,
                            radius = 4f,
                            center = Offset(normRefX, normRefY)
                        )

                        // Tracked feature point
                        drawCircle(
                            color = pointColor,
                            radius = 5f,
                            center = Offset(normObsX, normObsY)
                        )

                        // Displacement Vector Line (Amplified 3x for visual clarity)
                        val ampObsX = normRefX + (normObsX - normRefX) * 3f
                        val ampObsY = normRefY + (normObsY - normRefY) * 3f

                        drawLine(
                            color = pointColor,
                            start = Offset(normRefX, normRefY),
                            end = Offset(ampObsX, ampObsY),
                            strokeWidth = 3f
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            expResult?.let { res ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("VECTOR STATISTICAL SUMMARY", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("• Total Sample Points: ${res.field.vectors.size}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        Text("• Valid Tracked Vectors: ${res.trackedPointsCount}", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrecisionGreen)
                        Text("• Mean Vector Delta: (${String.format(Locale.US, "%+.2f", res.meanDx)}, ${String.format(Locale.US, "%+.2f", res.meanDy)}) px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun createSampleDebugVectors(): List<DisplacementVector> {
    val list = mutableListOf<DisplacementVector>()
    val cols = 7
    val rows = 7
    val stepX = 640 / (cols + 1)
    val stepY = 480 / (rows + 1)

    for (r in 1..rows) {
        for (c in 1..cols) {
            val rx = (c * stepX).toFloat()
            val ry = (r * stepY).toFloat()

            val dx = (c - 4) * 2.5f
            val dy = (r - 4) * 2.5f

            list.add(
                DisplacementVector(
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
