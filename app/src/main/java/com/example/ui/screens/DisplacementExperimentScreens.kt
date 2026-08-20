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
    val isRunning by viewModel.isRunning.collectAsState()
    val statusMsg by viewModel.statusMessage.collectAsState()
    val expResult by viewModel.experimentResult.collectAsState()
    val baselineSummary by viewModel.baselineSummary.collectAsState()
    val controlResult by viewModel.controlResult.collectAsState()
    val repSummary by viewModel.repeatabilitySummary.collectAsState()
    val selectedCondition by viewModel.selectedCondition.collectAsState()
    val refSphere by viewModel.refSphere.collectAsState()
    val refCylinder by viewModel.refCylinder.collectAsState()
    val refAxis by viewModel.refAxis.collectAsState()
    val refAdd by viewModel.refAdd.collectAsState()
    val activeCalib by viewModel.activeCalibration.collectAsState()
    val rawDebugData by viewModel.rawImageDebugData.collectAsState()

    var activeTab by remember { mutableStateOf(0) }
    var isDevModeEnabled by remember { mutableStateOf(true) }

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
            // Optical Setup Validation Banner
            Card(
                colors = CardDefaults.cardColors(containerColor = if (isSetupValid) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, if (isSetupValid) PrecisionGreen else ErrorRed),
                modifier = Modifier.fillMaxWidth().testTag("optical_setup_status_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (isSetupValid) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isSetupValid) PrecisionGreen else ErrorRed
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            if (isSetupValid) "OPTICAL SETUP VALIDATED" else "OPTICAL_SETUP_REQUIRED",
                            fontWeight = FontWeight.Bold,
                            color = if (isSetupValid) PrecisionGreen else ErrorRed,
                            fontSize = 11.sp
                        )
                        if (activeCalib != null) {
                            Text(
                                "Cam-Lens: ${activeCalib!!.cameraToLensMm}mm | Lens-Target: ${activeCalib!!.lensToTargetMm}mm | Square: ${activeCalib!!.squareSizeMm}mm",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = TechTextSecondary
                            )
                        } else {
                            Text(
                                "No active optical calibration found. Calibration and physical setup required.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TechTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Experiment Mode Selector
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("lens_condition_selector_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("1. SELECT LENS EXPERIMENT CONDITION", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(10.dp))

                    ConditionOption(
                        label = "A. NO LENS (Baseline Noise Calibration)",
                        selected = selectedCondition == "NO_LENS",
                        onSelect = { viewModel.setSelectedCondition("NO_LENS") }
                    )
                    ConditionOption(
                        label = "B. POSITIVE SPHERICAL LENS (Converging)",
                        selected = selectedCondition == "POSITIVE_SPHERICAL",
                        onSelect = { viewModel.setSelectedCondition("POSITIVE_SPHERICAL") }
                    )
                    ConditionOption(
                        label = "C. NEGATIVE SPHERICAL LENS (Diverging)",
                        selected = selectedCondition == "NEGATIVE_SPHERICAL",
                        onSelect = { viewModel.setSelectedCondition("NEGATIVE_SPHERICAL") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Reference Prescription Input Card (Used for Comparison ONLY)
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("reference_prescription_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("2. KNOWN REFERENCE PRESCRIPTION (COMPARISON ONLY)", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(4.dp))

                    Surface(
                        color = Color(0xFFFFF8E1),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "DISCLAIMER: Reference values are stored for metadata export & post-measurement comparison ONLY. The measurement algorithm NEVER uses these values.",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF57F17),
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = refSphere,
                            onValueChange = { viewModel.setRefSphere(it) },
                            label = { Text("Sphere (D)") },
                            modifier = Modifier.weight(1f).testTag("ref_sphere_input"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = refCylinder,
                            onValueChange = { viewModel.setRefCylinder(it) },
                            label = { Text("Cylinder (D)") },
                            modifier = Modifier.weight(1f).testTag("ref_cylinder_input"),
                            singleLine = true
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = refAxis,
                            onValueChange = { viewModel.setRefAxis(it) },
                            label = { Text("Axis (°)") },
                            modifier = Modifier.weight(1f).testTag("ref_axis_input"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = refAdd,
                            onValueChange = { viewModel.setRefAdd(it) },
                            label = { Text("ADD (D)") },
                            modifier = Modifier.weight(1f).testTag("ref_add_input"),
                            singleLine = true
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Navigation Mode Tabs
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = TechSurface,
                contentColor = TechBlue
            ) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }) {
                    Text("Single Capture", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }) {
                    Text("10x Baseline", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }) {
                    Text("10x Repeatability", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Tab(selected = activeTab == 3, onClick = { activeTab = 3 }) {
                    Text("3-Control Exp", modifier = Modifier.padding(10.dp), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            statusMsg?.let { msg ->
                Text(msg, fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
            }

            if (isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), color = TechBlue)
            }

            if (activeTab == 0) {
                Button(
                    onClick = { viewModel.runDisplacementExperiment() },
                    enabled = !isRunning && isSetupValid,
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("run_single_exp_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("CAPTURE & MEASURE DISPLACEMENT", fontWeight = FontWeight.Bold, color = Color.White)
                }

                Spacer(modifier = Modifier.height(16.dp))

                expResult?.let { res ->
                    DisplacementResultsCard(
                        res = res,
                        baselineMean = baselineSummary?.meanDisplacementPx ?: 0.50,
                        onExportCsv = {
                            val csv = viewModel.exportCsv(res)
                            Toast.makeText(context, "Exported Raw CSV: ${csv.name}", Toast.LENGTH_LONG).show()
                        },
                        onOpenVisualDebug = onNavigateVisualDebug
                    )
                }
            } else if (activeTab == 1) {
                Button(
                    onClick = { viewModel.run10xBaseline() },
                    enabled = !isRunning && isSetupValid,
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("run_10x_baseline_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RUN 10X BASELINE (NO LENS)", fontWeight = FontWeight.Bold, color = Color.White)
                }

                Spacer(modifier = Modifier.height(16.dp))

                baselineSummary?.let { summary ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = TechSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, PrecisionGreen),
                        modifier = Modifier.fillMaxWidth().testTag("baseline_summary_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("10X NO-LENS BASELINE SUMMARY", fontWeight = FontWeight.Bold, color = PrecisionGreen, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("• Sample Count: ${summary.sampleCount}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean Baseline Noise: ${String.format(Locale.US, "%.3f", summary.meanDisplacementPx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("• StdDev (σ): ${String.format(Locale.US, "%.3f", summary.stdDevDisplacementPx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Min - Max Noise: ${String.format(Locale.US, "%.2f", summary.minDisplacementPx)} px - ${String.format(Locale.US, "%.2f", summary.maxDisplacementPx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }
            } else if (activeTab == 2) {
                Button(
                    onClick = { viewModel.run10xRepeatabilityExperiment() },
                    enabled = !isRunning && isSetupValid,
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("run_10x_repeatability_button")
                ) {
                    Icon(Icons.Default.Repeat, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RUN 10X REPEATABILITY ($selectedCondition)", fontWeight = FontWeight.Bold, color = Color.White)
                }

                Spacer(modifier = Modifier.height(16.dp))

                repSummary?.let { rep ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = TechSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, PrecisionGreen),
                        modifier = Modifier.fillMaxWidth().testTag("repeatability_summary_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("10X REPEATABILITY STATISTICAL SUMMARY", fontWeight = FontWeight.Bold, color = PrecisionGreen, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("• Sample Count: ${rep.sampleCount}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean DX: ${String.format(Locale.US, "%+.3f", rep.meanDx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean DY: ${String.format(Locale.US, "%+.3f", rep.meanDy)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• StdDev DX (σ): ${String.format(Locale.US, "%.3f", rep.stdDevDx)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TechBlue)
                            Text("• StdDev DY (σ): ${String.format(Locale.US, "%.3f", rep.stdDevDy)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TechBlue)
                            Text("• Mean Magnitude: ${String.format(Locale.US, "%.3f", rep.meanMagnitude)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Median Magnitude: ${String.format(Locale.US, "%.3f", rep.medianMagnitude)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• StdDev Magnitude (σ): ${String.format(Locale.US, "%.3f", rep.stdDevMagnitude)} px", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Signal-to-Baseline Ratio: ${String.format(Locale.US, "%.2f", rep.signalToBaselineRatio)}x", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrecisionGreen)
                        }
                    }
                }
            } else {
                Button(
                    onClick = { viewModel.runControlExperiment() },
                    enabled = !isRunning && isSetupValid,
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("run_control_exp_button")
                ) {
                    Icon(Icons.Default.Compare, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RUN 3-CONDITION CONTROL EXPERIMENT", fontWeight = FontWeight.Bold, color = Color.White)
                }

                Spacer(modifier = Modifier.height(16.dp))

                controlResult?.let { ctrl ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = TechSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (ctrl.isDisplacementPatternDetected) PrecisionGreen else ErrorRed),
                        modifier = Modifier.fillMaxWidth().testTag("control_results_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                ctrl.statusMessage.uppercase(),
                                fontWeight = FontWeight.Bold,
                                color = if (ctrl.isDisplacementPatternDetected) PrecisionGreen else ErrorRed,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            ExpRowSummary("No Lens Baseline (Noise)", ctrl.noLensResult)
                            ExpRowSummary("Known +2.00 D Lens", ctrl.plus2LensResult)
                            ExpRowSummary("Known -2.00 D Lens", ctrl.minus2LensResult)

                            Spacer(modifier = Modifier.height(8.dp))
                            Text("• Signal/Baseline (+2.00D): ${String.format(Locale.US, "%.2f", ctrl.signalToBaselinePositive)}x", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text("• Signal/Baseline (-2.00D): ${String.format(Locale.US, "%.2f", ctrl.signalToBaselineNegative)}x", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Developer Mode Raw Image Debug Card
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("developer_debug_mode_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("DEVELOPER RAW IMAGE DEBUG MODE", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                        Switch(
                            checked = isDevModeEnabled,
                            onCheckedChange = { isDevModeEnabled = it }
                        )
                    }

                    if (isDevModeEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Saves raw camera frames, undistorted reference, and undistorted lens frames for offline algorithm verification.", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

                        rawDebugData?.let { debug ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Raw Reference Frame: ${debug.referenceFrame?.width}x${debug.referenceFrame?.height}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text("Raw Lens Frame: ${debug.lensFrame?.width}x${debug.lensFrame?.height}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text("Undistorted Reference Frame: ${debug.undistortedReferenceFrame?.width}x${debug.undistortedReferenceFrame?.height}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text("Undistorted Lens Frame: ${debug.undistortedLensFrame?.width}x${debug.undistortedLensFrame?.height}", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }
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
    baselineMean: Double = 0.50,
    onExportCsv: () -> Unit,
    onOpenVisualDebug: () -> Unit
) {
    val signalToBaseline = if (baselineMean > 0.001) res.meanMagnitude / baselineMean else res.meanMagnitude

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
