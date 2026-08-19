package com.example.ui.screens

import android.widget.Toast
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.camera.CameraXManager
import com.example.models.*
import com.example.ui.components.AlignmentReticle
import com.example.ui.components.PowerMapGrid
import com.example.ui.components.QualityMetricBar
import com.example.ui.components.SafetyDisclaimerCard
import com.example.ui.theme.*
import com.example.ui.viewmodels.MeasurementViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMeasurementScreen(
    viewModel: MeasurementViewModel,
    onNavigateCamera: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val selectedEye by viewModel.selectedEye.collectAsState()
    val selectedLensType by viewModel.selectedLensType.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Prepare Lens Measurement",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, color = TechTextPrimary)
                    )
                },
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
            Text(
                text = "1. SELECT TARGET EYE",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TechTextSecondary, letterSpacing = 1.sp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Eye.values().forEach { eye ->
                    val isSelected = selectedEye == eye
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clickable { viewModel.selectEye(eye) }
                            .testTag("select_eye_${eye.name.lowercase()}"),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) TechBlue else TechSurface
                        ),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) TechBlue else TechBorder)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = eye.shortName,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else TechTextPrimary,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "2. LENS DESIGN PROFILE",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TechTextSecondary, letterSpacing = 1.sp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            LensType.values().forEach { type ->
                val isSelected = selectedLensType == type
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { viewModel.selectLensType(type) }
                        .testTag("select_lens_${type.name.lowercase()}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) TechBlue.copy(alpha = 0.08f) else TechSurface
                    ),
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isSelected) TechBlue else TechBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { viewModel.selectLensType(type) },
                            colors = RadioButtonDefaults.colors(selectedColor = TechBlue)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = type.displayName,
                            fontWeight = FontWeight.Bold,
                            color = TechTextPrimary,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "3. ATTACHMENT SPECIFICATIONS",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TechTextSecondary, letterSpacing = 1.sp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = TechSurface),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    ParamSpecRow("Camera-Lens Axis", "80.0 mm")
                    ParamSpecRow("Lens-Target Gap", "70.0 mm")
                    ParamSpecRow("Pattern Geometry", "Concentric Grid V1")
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onNavigateCamera,
                colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("proceed_to_camera_button")
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(10.dp))
                Text("PROCEED TO ALIGNMENT & CAPTURE", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
fun ParamSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TechTextSecondary)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = TechTextPrimary))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraMeasurementScreen(
    viewModel: MeasurementViewModel,
    onNavigateResult: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraManager = remember { CameraXManager(context, lifecycleOwner) }

    val liveQuality by viewModel.liveQuality.collectAsState()
    val isAnalyzing by viewModel.isAnalyzing.collectAsState()
    val refFrame by viewModel.referenceFrame.collectAsState()

    var isExposureLocked by remember { mutableStateOf(false) }
    var isFocusLocked by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cameraManager.start()
    }

    DisposableEffect(Unit) {
        onDispose { cameraManager.stop() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Live Camera Alignment", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TechDarkBg)
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(TechDarkBg)
                .testTag("camera_view_container")
        ) {
            // Live Preview Surface
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        cameraManager.bindPreview(surfaceProvider)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Live Reticle Overlay
            AlignmentReticle(quality = liveQuality)

            // Top Quality Metrics HUD Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.8f))
                    .border(1.dp, Color.White.copy(alpha = 0.15f))
                    .padding(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("ALIGNMENT HUD", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (liveQuality.acceptable) "ALIGNMENT OPTIMAL" else "ADJUST SETUP",
                        color = if (liveQuality.acceptable) TerminalGreen else WarningYellow,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QualityMetricBar("Sharpness", liveQuality.sharpness, Modifier.weight(1f))
                    QualityMetricBar("Exposure", liveQuality.exposure, Modifier.weight(1f))
                    QualityMetricBar("Reflection", liveQuality.reflection, Modifier.weight(1f))
                }
            }

            // Controls & Capture Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isAnalyzing) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = TerminalGreen)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Extracting Deflection Matrix...", color = TerminalGreen, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        FilterChip(
                            selected = isExposureLocked,
                            onClick = {
                                isExposureLocked = !isExposureLocked
                                if (isExposureLocked) cameraManager.lockExposure()
                            },
                            label = { Text(if (isExposureLocked) "AE Locked" else "Lock AE", fontSize = 11.sp) },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )

                        FilterChip(
                            selected = isFocusLocked,
                            onClick = {
                                isFocusLocked = !isFocusLocked
                                if (isFocusLocked) cameraManager.lockFocus()
                            },
                            label = { Text(if (isFocusLocked) "AF Locked" else "Lock AF", fontSize = 11.sp) },
                            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = {
                                cameraManager.captureFrame { frame ->
                                    viewModel.captureReferenceFrame(frame)
                                    Toast.makeText(context, "Reference Target Frame Captured", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f).height(50.dp).testTag("capture_reference_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2E39)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (refFrame != null) "✓ Ref Stored" else "1. Ref Frame", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                cameraManager.captureFrame { frame ->
                                    viewModel.captureLensFrameAndAnalyze(frame)
                                    onNavigateResult()
                                }
                            },
                            modifier = Modifier.weight(1.2f).height(50.dp).testTag("capture_lens_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                            shape = RoundedCornerShape(12.dp),
                            enabled = liveQuality.acceptable
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("2. Measure Lens", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementResultScreen(
    viewModel: MeasurementViewModel,
    onNavigateAgain: () -> Unit,
    onNavigateHome: () -> Unit
) {
    val context = LocalContext.current
    val result by viewModel.measurementResult.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Optical Measurement Grid", color = TechTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateHome) {
                        Icon(Icons.Default.Home, contentDescription = "Home", tint = TechTextPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = TechSurface)
            )
        },
        containerColor = TechLightBg
    ) { paddingValues ->
        if (result == null) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = TechBlue)
            }
        } else {
            val res = result!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                SafetyDisclaimerCard()

                Spacer(modifier = Modifier.height(16.dp))

                // Prescription Data Grid Header Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                    modifier = Modifier.fillMaxWidth().testTag("prescription_result_card")
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(
                                    text = "${res.eye.label.uppercase()} (${res.eye.shortName})",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = TechTextPrimary)
                                )
                                Text(
                                    text = res.lensType.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(color = TechTextSecondary, fontWeight = FontWeight.Bold)
                                )
                            }
                            Surface(
                                color = PrecisionGreen.copy(alpha = 0.15f),
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, PrecisionGreen.copy(alpha = 0.3f))
                            ) {
                                Text(
                                    text = "CONF. ${(res.confidence * 100).toInt()}%",
                                    color = PrecisionGreen,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Technical Data Grid Matrix
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GridValueTile("SPHERE (SPH)", res.sphere?.let { String.format(Locale.US, "%+.2f D", it) } ?: "N/A", Modifier.weight(1f))
                            GridValueTile("CYLINDER (CYL)", res.cylinder?.let { String.format(Locale.US, "%+.2f D", it) } ?: "N/A", Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GridValueTile("AXIS", res.axis?.let { String.format(Locale.US, "%.0f°", it) } ?: "N/A", Modifier.weight(1f))
                            GridValueTile("ADDITION", res.add?.let { String.format(Locale.US, "%+.2f D", it) } ?: "N/A", Modifier.weight(1f))
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = TechBorder)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("PRISM HORIZONTAL", style = MaterialTheme.typography.labelSmall, color = TechTextSecondary, fontSize = 9.sp)
                                Text("${res.prismHorizontal ?: 0.0} Δ", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                            }
                            Column {
                                Text("PRISM VERTICAL", style = MaterialTheme.typography.labelSmall, color = TechTextSecondary, fontSize = 9.sp)
                                Text("${res.prismVertical ?: 0.0} Δ", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("OPTICAL CENTER X", style = MaterialTheme.typography.labelSmall, color = TechTextSecondary, fontSize = 9.sp)
                                Text("${res.opticalCenterX ?: 0.0} mm", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                            }
                            Column {
                                Text("OPTICAL CENTER Y", style = MaterialTheme.typography.labelSmall, color = TechTextSecondary, fontSize = 9.sp)
                                Text("${res.opticalCenterY ?: 0.0} mm", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Itemized Confidence Breakdown
                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("ITEMIZED CONFIDENCE BREAKDOWN", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = TechTextSecondary, fontSize = 10.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        QualityMetricBar("SPH Confidence", res.confidenceBreakdown.sphereConfidence)
                        Spacer(modifier = Modifier.height(8.dp))
                        QualityMetricBar("CYL Confidence", res.confidenceBreakdown.cylinderConfidence)
                        Spacer(modifier = Modifier.height(8.dp))
                        QualityMetricBar("AXIS Confidence", res.confidenceBreakdown.axisConfidence)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Export Options Buttons Row
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val pdf = viewModel.exportPdf(res)
                            Toast.makeText(context, "Exported PDF: ${pdf.name}", Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.weight(1f).testTag("export_pdf_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = TechSurface, contentColor = TechTextPrimary),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder)
                    ) {
                        Text("PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val csv = viewModel.exportCsv(res)
                            Toast.makeText(context, "Exported CSV: ${csv.name}", Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.weight(1f).testTag("export_csv_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = TechSurface, contentColor = TechTextPrimary),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder)
                    ) {
                        Text("CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val json = viewModel.exportJson(res)
                            Toast.makeText(context, "Exported JSON: ${json.name}", Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.weight(1f).testTag("export_json_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = TechSurface, contentColor = TechTextPrimary),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder)
                    ) {
                        Text("JSON", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onNavigateAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(56.dp).testTag("measure_again_button")
                ) {
                    Text("MEASURE ANOTHER LENS", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

@Composable
fun GridValueTile(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(TechLightBg)
            .border(1.dp, TechBorder, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = TechTextSecondary, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = TechBlue
                )
            )
        }
    }
}
