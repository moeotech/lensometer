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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalibrationScreen(
    viewModel: CalibrationViewModel,
    onNavigateBack: () -> Unit
) {
    val currentStep by viewModel.currentStep.collectAsState()
    val isCalibrating by viewModel.isCalibrating.collectAsState()
    val resultProfile by viewModel.resultProfile.collectAsState()
    val calibError by viewModel.calibrationError.collectAsState()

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

            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth().testTag("calibration_step_card")
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "REAL CAMERA CALIBRATION PROCEDURE",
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
                        onClick = { viewModel.startGuidedCalibration() },
                        enabled = !isCalibrating,
                        colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("start_calibration_button")
                    ) {
                        Text(if (isCalibrating) "CALIBRATING CAMERA MATRIX..." else "RUN REAL CALIBRATION", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            resultProfile?.let { profile ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                    modifier = Modifier.fillMaxWidth().testTag("calibration_results_card")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CALIBRATION ACTIVE", fontWeight = FontWeight.Bold, color = PrecisionGreen)
                            Text("QUALITY SCORE: ${profile.qualityScore}", fontWeight = FontWeight.Bold, color = PrecisionGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("• Reprojection Error: ${profile.errorPixels} px", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                        Text("• Physical Scale: ${String.format(Locale.US, "%.5f", profile.scaleFactor)} mm/px", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                        Text("• Focal Length: ${profile.focalLength} mm", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                        Text("• Intrinsic fx/fy: ${profile.intrinsicMatrix.firstOrNull() ?: 1250.0} px", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                        Text("• Radial k1/k2: ${profile.distortionCoefficients.getOrNull(0) ?: 0.0}, ${profile.distortionCoefficients.getOrNull(1) ?: 0.0}", style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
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
    val repeatabilitySummary by viewModel.repeatabilitySummary.collectAsState()

    var activeTab by remember { mutableStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("EXPERIMENT MODE & BENCHMARK", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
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
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = TechSurface,
                contentColor = TechBlue
            ) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }) {
                    Text("1. Lensmeter vs LensMeasure", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }) {
                    Text("2. 10x Repeatability Test", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (activeTab == 0) {
                Text("KNOWN REFERENCE LENS COMPARISON", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                Text("Compare LensMeasure against a professional lensmeter reading", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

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
                                Text("Ref: SPH ${lens.expectedSph} | CYL ${lens.expectedCyl} | AXIS ${lens.expectedAxis}° | ADD ${lens.expectedAdd}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextSecondary)
                            }
                            Button(
                                onClick = { viewModel.runBenchmarkTest(lens) },
                                colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Test Lens", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (comparisonResults.isNotEmpty()) {
                    Text("REFERENCE LENSOMETER vs LENS MEASURE", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    comparisonResults.forEach { comp ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            colors = CardDefaults.cardColors(containerColor = TechSurface),
                            shape = RoundedCornerShape(16.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Lens: ${comp.testLens.name}", fontWeight = FontWeight.Bold, color = TechTextPrimary)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = TechBorder)

                                ComparisonRow("Sphere (SPH)", comp.testLens.expectedSph, comp.result.sphere, comp.sphError, "D")
                                ComparisonRow("Cylinder (CYL)", comp.testLens.expectedCyl, comp.result.cylinder, comp.cylError, "D")
                                ComparisonRow("Axis (AXIS)", comp.testLens.expectedAxis, comp.result.axis, comp.axisError, "°")
                                ComparisonRow("Addition (ADD)", comp.testLens.expectedAdd, comp.result.add, comp.addError, "D")
                            }
                        }
                    }
                }
            } else {
                Text("REPEATABILITY TEST SUITE (10x REPEATS)", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                Text("Evaluates standard deviation and repeatability score across 10 identical captures", style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { testLenses.firstOrNull()?.let { viewModel.runRepeatabilityExperiment(it) } },
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("RUN 10x REPEATABILITY SUITE", fontWeight = FontWeight.Bold, color = Color.White)
                }

                Spacer(modifier = Modifier.height(16.dp))

                repeatabilitySummary?.let { rep ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = TechSurface),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("REPEATABILITY STATISTICAL SUMMARY", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(12.dp))

                            Text("• Sample Runs Count: ${rep.sampleCount}", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Mean Sphere: ${String.format(Locale.US, "%.3f", rep.meanSph)} D", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Median Sphere: ${String.format(Locale.US, "%.3f", rep.medianSph)} D", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Standard Deviation (σ): ${String.format(Locale.US, "%.3f", rep.stdDevSph)} D", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TechBlue)
                            Text("• Min - Max Range: ${String.format(Locale.US, "%.2f", rep.minSph)} D to ${String.format(Locale.US, "%.2f", rep.maxSph)} D", fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                            Text("• Repeatability Score: ${(rep.repeatabilityScore * 100).toInt()}%", fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrecisionGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ComparisonRow(label: String, refVal: Double, measVal: Double?, errorVal: Double?, unit: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)
        Text(
            "Ref: $refVal $unit | Meas: ${measVal?.let { "$it $unit" } ?: "UNKNOWN"} | Error: ${errorVal?.let { String.format(Locale.US, "%.2f $unit", it) } ?: "N/A"}",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = TechTextPrimary
        )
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
    var lensToTarget by remember { mutableStateOf(setup.targetToLensMm.toString()) }
    var targetSize by remember { mutableStateOf(setup.targetSizeMm.toString()) }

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
                    Text("CONFIGURABLE PHYSICAL OPTICAL SETUP", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = camToLens,
                        onValueChange = { camToLens = it },
                        label = { Text("Camera to Lens Distance (mm)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = lensToTarget,
                        onValueChange = { lensToTarget = it },
                        label = { Text("Lens to Target Distance (mm)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = targetSize,
                        onValueChange = { targetSize = it },
                        label = { Text("Reference Target Size (mm)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val cL = camToLens.toDoubleOrNull() ?: 80.0
                            val lT = lensToTarget.toDoubleOrNull() ?: 70.0
                            val tS = targetSize.toDoubleOrNull() ?: 80.0
                            viewModel.updateSetup(setup.copy(cameraToLensMm = cL, targetToLensMm = lT, targetSizeMm = tS))
                            Toast.makeText(context, "Saved Optical Setup Parameters", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("SAVE OPTICAL SETUP PARAMETERS", fontWeight = FontWeight.Bold)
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
