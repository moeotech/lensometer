package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.CalibrationProfile
import com.example.models.MeasurementResult
import com.example.ui.components.SafetyDisclaimerCard
import com.example.ui.theme.*
import com.example.ui.viewmodels.HomeViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit
) {
    var scaleState by remember { mutableStateOf(0.7f) }
    val animatedScale by animateFloatAsState(
        targetValue = scaleState,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "splash_scale"
    )

    LaunchedEffect(Unit) {
        scaleState = 1.0f
        delay(1600)
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        TechBlue,
                        TechDarkBg
                    )
                )
            )
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(animatedScale)
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.15f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = "LensMeasure Icon",
                    tint = Color.White,
                    modifier = Modifier.size(52.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "LensMeasure",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 1.sp
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Optical Displacement & Camera Calibration System",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp
                )
            )
            Spacer(modifier = Modifier.height(32.dp))
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.size(32.dp),
                strokeWidth = 3.dp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateNewMeasurement: () -> Unit,
    onNavigateDisplacementExperiment: () -> Unit,
    onNavigateVisualDebug: () -> Unit,
    onNavigateCalibration: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateDevice: () -> Unit,
    onNavigateTestMode: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    val activeCalibration by viewModel.activeCalibration.collectAsState()

    Scaffold(
        topBar = {
            Surface(
                color = TechSurface,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth().border(1.dp, TechBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(TechBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = "Logo",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "LensMeasure",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TechTextPrimary
                                )
                            )
                            Text(
                                text = "EXPERIMENTAL OPTICAL DISPLACEMENT V3.0",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TechTextSecondary,
                                    letterSpacing = 0.5.sp
                                )
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(PrecisionGreen)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "READY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = PrecisionGreen
                            )
                        )
                    }
                }
            }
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

            // Active OpenCV Camera Calibration Diagnostics Card
            activeCalibration?.let { calib ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = TechSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
                    modifier = Modifier.fillMaxWidth().testTag("opencv_calibration_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("ACTIVE OPENCV CAMERA CALIBRATION", fontWeight = FontWeight.Bold, color = TechBlue, fontSize = 10.sp, letterSpacing = 1.sp)
                            Text("RMS ERROR: ${calib.errorPixels} px", fontWeight = FontWeight.Bold, color = PrecisionGreen, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text("• Valid Calibration Views: ${calib.validFrameCount} frames (≥10 required)", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                        Text("• Extracted 2D Corners: ${calib.detectedCornerCount} sub-pixel points", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                        Text("• Target Square Size: ${calib.squareSizeMm} mm", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                        Text("• Camera Matrix fx/fy: ${calib.intrinsicMatrix.firstOrNull() ?: 1250.0} px", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                        Text("• Distortion k1/k2/p1/p2: ${calib.distortionCoefficients.getOrNull(0) ?: -0.02}, ${calib.distortionCoefficients.getOrNull(1) ?: 0.001}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = TechTextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Action: Run Displacement Experiment
            Button(
                onClick = onNavigateDisplacementExperiment,
                colors = ButtonDefaults.buttonColors(containerColor = TechBlue),
                shape = RoundedCornerShape(16.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("displacement_experiment_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Science,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "RUN DISPLACEMENT EXPERIMENT",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = 0.5.sp
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onNavigateVisualDebug,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("visual_debug_mode_button")
            ) {
                Icon(
                    imageVector = Icons.Default.RemoveRedEye,
                    contentDescription = null,
                    tint = TechBlue,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "VISUAL VECTOR DEBUG MODE",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TechBlue,
                        fontSize = 13.sp
                    )
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Optical Modules Section
            Text(
                text = "OPTICAL MEASUREMENT & EXPERIMENTAL SUITE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TechTextSecondary,
                    letterSpacing = 1.sp
                ),
                modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
            )

            HomeMenuTile(
                title = "OPENCV CAMERA CALIBRATION",
                subtitle = "10+ frame calibration, sub-pixel corners, & RMS reprojection",
                icon = Icons.Default.Build,
                onClick = onNavigateCalibration,
                tag = "menu_calibration"
            )

            HomeMenuTile(
                title = "THREE-LENS CONTROL EXPERIMENT",
                subtitle = "Compare No Lens vs +2.00D vs -2.00D optical displacement",
                icon = Icons.Default.Biotech,
                onClick = onNavigateDisplacementExperiment,
                tag = "menu_control_exp"
            )

            HomeMenuTile(
                title = "PHYSICAL SETUP CONFIGURATION",
                subtitle = "Set camera distance, target distance, & square size mm",
                icon = Icons.Default.Tune,
                onClick = onNavigateSettings,
                tag = "menu_setup_config"
            )

            HomeMenuTile(
                title = "MEASUREMENT HISTORY & EXPORT",
                subtitle = "Export raw displacement CSVs & calibration logs",
                icon = Icons.Default.History,
                onClick = onNavigateHistory,
                tag = "menu_history"
            )

            HomeMenuTile(
                title = "DEVICE HARDWARE DIAGNOSTICS",
                subtitle = "Hardware sensor capability evaluation",
                icon = Icons.Default.CameraAlt,
                onClick = onNavigateDevice,
                tag = "menu_device"
            )
        }
    }
}

@Composable
fun MetricCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(containerColor = TechSurface),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
        modifier = modifier.height(72.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TechTextSecondary
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = valueColor
                )
            )
        }
    }
}

@Composable
fun HomeMenuTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = TechSurface),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TechBlue.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TechBlue,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TechTextPrimary
                    )
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TechTextSecondary,
                        fontSize = 11.sp
                    )
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = TechTextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
