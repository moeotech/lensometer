package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.models.ImageQuality
import com.example.models.PowerMap
import com.example.ui.theme.*

@Composable
fun SafetyDisclaimerCard(
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = TechSurface,
            contentColor = TechTextPrimary
        ),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("safety_disclaimer_card")
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(WarningYellow.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Safety Warning",
                    tint = WarningYellow,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ENGINEERING PROTOTYPE NOTICE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = TechTextSecondary,
                        letterSpacing = 0.5.sp
                    )
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Results require verification with a calibrated professional lensmeter before clinical or prescription decisions.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = TechTextPrimary
                    )
                )
            }
        }
    }
}

@Composable
fun StatusBadge(
    label: String,
    value: String,
    isGood: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TechLightBg,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, TechBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isGood) PrecisionGreen else WarningYellow)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${label.uppercase()}: ",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = TechTextSecondary
                )
            )
            Text(
                text = value.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isGood) PrecisionGreen else WarningYellow
                )
            )
        }
    }
}

@Composable
fun QualityMetricBar(
    label: String,
    score: Double,
    modifier: Modifier = Modifier
) {
    val barColor = when {
        score >= 0.75 -> TerminalGreen
        score >= 0.50 -> WarningYellow
        else -> ErrorRed
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color.White.copy(alpha = 0.7f),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${(score * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                ),
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.15f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(score.toFloat().coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

@Composable
fun AlignmentReticle(
    quality: ImageQuality,
    modifier: Modifier = Modifier
) {
    val reticleColor = if (quality.acceptable) TerminalGreen else WarningYellow

    Canvas(modifier = modifier.fillMaxSize().testTag("alignment_reticle")) {
        val width = size.width
        val height = size.height
        val centerX = width / 2f
        val centerY = height / 2f

        // Draw Radial Grid Pattern background dots
        val gridSpacing = 30f
        var x = 0f
        while (x < width) {
            var y = 0f
            while (y < height) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = 1f,
                    center = Offset(x, y)
                )
                y += gridSpacing
            }
            x += gridSpacing
        }

        // Center Optical Grid Lines
        drawLine(
            color = Color.White.copy(alpha = 0.25f),
            start = Offset(centerX, 0f),
            end = Offset(centerX, height),
            strokeWidth = 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        )
        drawLine(
            color = Color.White.copy(alpha = 0.25f),
            start = Offset(0f, centerY),
            end = Offset(width, centerY),
            strokeWidth = 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        )

        // Outer Dashed Target Circle
        val outerRadius = minOf(width, height) * 0.38f
        drawCircle(
            color = Color.White.copy(alpha = 0.3f),
            center = Offset(centerX, centerY),
            radius = outerRadius,
            style = Stroke(width = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f))
        )

        // Primary Alignment Circle
        val lensRadius = minOf(width, height) * 0.26f
        drawCircle(
            color = reticleColor.copy(alpha = 0.6f),
            center = Offset(centerX, centerY),
            radius = lensRadius,
            style = Stroke(width = 2.5f)
        )

        // Center Crosshair Target
        val crossSize = 20f
        drawLine(
            color = reticleColor,
            start = Offset(centerX - crossSize, centerY),
            end = Offset(centerX + crossSize, centerY),
            strokeWidth = 3f
        )
        drawLine(
            color = reticleColor,
            start = Offset(centerX, centerY - crossSize),
            end = Offset(centerX, centerY + crossSize),
            strokeWidth = 3f
        )

        // Center Dot Pulse Point
        drawCircle(
            color = reticleColor,
            center = Offset(centerX, centerY),
            radius = 3f
        )
    }
}

@Composable
fun PowerMapGrid(
    powerMap: PowerMap,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(200.dp).testTag("power_map_grid")) {
        val cellSize = size.width / powerMap.width
        for (r in 0 until powerMap.height) {
            for (c in 0 until powerMap.width) {
                val powerVal = powerMap.values[r * powerMap.width + c]
                val intensity = ((powerVal + 5.0) / 10.0).coerceIn(0.0, 1.0).toFloat()
                val cellColor = Color(
                    red = intensity,
                    green = 0.4f,
                    blue = 1.0f - intensity,
                    alpha = 0.85f
                )
                drawRect(
                    color = cellColor,
                    topLeft = Offset(c * cellSize, r * cellSize),
                    size = Size(cellSize, cellSize)
                )
            }
        }
    }
}
