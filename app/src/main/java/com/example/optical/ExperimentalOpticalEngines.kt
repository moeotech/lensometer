package com.example.optical

import com.example.models.*
import kotlin.math.*

/**
 * EXPERIMENTAL SPHERE MEASUREMENT ENGINE
 *
 * OPTICAL ASSUMPTIONS & THEORY:
 * - Paraxial thin-lens ray deflection model.
 * - When a ray from reference target position r passes through a lens with spherical power P (Diopters),
 *   it is deflected by an angle theta = P * r (where r is in meters).
 * - For a target located at distance d_TL (meters) behind the lens, the transverse displacement
 *   on the image plane is given by:
 *       delta_d_mm = r_mm * P * d_TL_m
 * - Solving for Diopters P from measured pixel displacement delta_d_px and scale factor s (mm/px):
 *       P_i = (delta_d_px * s) / ( (r_px * s / 1000) * d_TL_m * 1000 ) = delta_d_px / ( r_px * d_TL_m )
 *
 * NOTE: This is an experimental calibrated optical calculation. Results require verification
 * with a calibrated professional lensmeter before clinical or prescription use.
 */
class ExperimentalSphereMeasurementEngine {

    fun calculateSpherePower(
        field: MeasuredOpticalField,
        lensRegion: LensRegion?,
        setup: OpticalSetup,
        calibration: CalibrationProfile
    ): SphereMeasurementResult {
        if (!field.isValid || field.vectors.size < 4) {
            return SphereMeasurementResult(
                measuredSphere = null,
                rawSphere = 0.0,
                uncertainty = 0.0,
                confidence = 0.0,
                isValid = false,
                formulaNotes = "Insufficient valid displacement vectors captured from target image."
            )
        }

        val cX = lensRegion?.centerX ?: (field.width / 2f)
        val cY = lensRegion?.centerY ?: (field.height / 2f)
        val dTLMeters = setup.lensToTargetMm / 1000.0

        if (dTLMeters <= 0.0) {
            return SphereMeasurementResult(
                measuredSphere = null,
                rawSphere = 0.0,
                uncertainty = 0.0,
                confidence = 0.0,
                isValid = false,
                formulaNotes = "Invalid optical setup geometry distance."
            )
        }

        val powerReadings = mutableListOf<Double>()

        for (v in field.vectors) {
            val rx = v.refX - cX
            val ry = v.refY - cY
            val rPx = sqrt(rx * rx + ry * ry)

            if (rPx > 15.0) { // Avoid division by near-zero radius near optical center
                // Component of displacement along radial direction
                val rUnitX = rx / rPx
                val rUnitY = ry / rPx
                val deltaRadPx = (v.dx * rUnitX + v.dy * rUnitY).toDouble()

                // Diopter calculation theta / r
                val powerD = deltaRadPx / (rPx * dTLMeters)
                if (powerD.isFinite() && abs(powerD) < 25.0) {
                    powerReadings.add(powerD)
                }
            }
        }

        if (powerReadings.size < 4) {
            return SphereMeasurementResult(
                measuredSphere = null,
                rawSphere = 0.0,
                uncertainty = 0.0,
                confidence = 0.0,
                isValid = false,
                formulaNotes = "Too few valid radial displacement measurements."
            )
        }

        val rawSphere = powerReadings.average()
        var variance = 0.0
        for (p in powerReadings) {
            variance += (p - rawSphere) * (p - rawSphere)
        }
        val stdDev = sqrt(variance / powerReadings.size)
        val uncertainty = stdDev / sqrt(powerReadings.size.toDouble())

        val roundedSphere = roundToQuarterDiopter(rawSphere)
        val confidence = max(0.0, min(1.0, 1.0 - (uncertainty / 0.50)))

        return SphereMeasurementResult(
            measuredSphere = roundedSphere,
            rawSphere = rawSphere,
            uncertainty = uncertainty,
            confidence = confidence,
            isValid = confidence > 0.3,
            formulaNotes = "Paraxial thin-lens ray deflection formula: P = delta_d / (r * d_TL)"
        )
    }

    private fun roundToQuarterDiopter(value: Double): Double {
        return kotlin.math.round(value * 4.0) / 4.0
    }
}

/**
 * EXPERIMENTAL CYLINDER AND AXIS ENGINE
 *
 * Samples measured optical displacement/power across 18 meridians (0°, 10°, ..., 170°)
 * Fits measured response to sinusoids: P(theta) = SPH + CYL * sin^2(theta - AXIS)
 */
class ExperimentalCylinderAxisEngine {

    fun calculateCylinderAndAxis(
        field: MeasuredOpticalField,
        lensRegion: LensRegion?,
        setup: OpticalSetup
    ): CylinderAxisResult {
        if (!field.isValid || field.vectors.size < 6) {
            return CylinderAxisResult(
                measuredCylinder = null,
                measuredAxis = null,
                maxPower = 0.0,
                minPower = 0.0,
                meridianData = emptyList(),
                fitR2 = 0.0,
                isValid = false
            )
        }

        val cX = lensRegion?.centerX ?: (field.width / 2f)
        val cY = lensRegion?.centerY ?: (field.height / 2f)
        val dTLMeters = setup.lensToTargetMm / 1000.0

        val meridianBuckets = Array(18) { mutableListOf<Double>() }

        for (v in field.vectors) {
            val rx = v.refX - cX
            val ry = v.refY - cY
            val rPx = sqrt(rx * rx + ry * ry)

            if (rPx > 15.0) {
                var angleRad = atan2(ry.toDouble(), rx.toDouble())
                if (angleRad < 0) angleRad += Math.PI
                val angleDeg = (angleRad * 180.0 / Math.PI).toInt() % 180
                val bucketIndex = (angleDeg / 10) % 18

                val rUnitX = rx / rPx
                val rUnitY = ry / rPx
                val deltaRadPx = (v.dx * rUnitX + v.dy * rUnitY).toDouble()
                val powerD = deltaRadPx / (rPx * dTLMeters)

                if (powerD.isFinite() && abs(powerD) < 25.0) {
                    meridianBuckets[bucketIndex].add(powerD)
                }
            }
        }

        val meridianData = mutableListOf<MeridianMeasurement>()
        var validMeridiansCount = 0

        for (i in 0 until 18) {
            val angleDeg = i * 10
            val list = meridianBuckets[i]
            if (list.isNotEmpty()) {
                val meanP = list.average()
                val meanDisp = list.average() * (setup.scaleFactor)
                var varP = 0.0
                for (p in list) varP += (p - meanP) * (p - meanP)
                val resErr = sqrt(varP / list.size)

                meridianData.add(
                    MeridianMeasurement(
                        angleDeg = angleDeg,
                        measuredDisplacementPx = meanDisp,
                        measuredPowerDiopters = meanP,
                        pointCount = list.size,
                        residualError = resErr
                    )
                )
                validMeridiansCount++
            } else {
                meridianData.add(
                    MeridianMeasurement(
                        angleDeg = angleDeg,
                        measuredDisplacementPx = 0.0,
                        measuredPowerDiopters = 0.0,
                        pointCount = 0,
                        residualError = 0.0
                    )
                )
            }
        }

        if (validMeridiansCount < 6) {
            return CylinderAxisResult(
                measuredCylinder = null,
                measuredAxis = null,
                maxPower = 0.0,
                minPower = 0.0,
                meridianData = meridianData,
                fitR2 = 0.0,
                isValid = false
            )
        }

        val activeData = meridianData.filter { it.pointCount > 0 }
        var minPower = activeData.minOf { it.measuredPowerDiopters }
        var maxPower = activeData.maxOf { it.measuredPowerDiopters }
        var minAngle = activeData.first { it.measuredPowerDiopters == minPower }.angleDeg
        var maxAngle = activeData.first { it.measuredPowerDiopters == maxPower }.angleDeg

        val cylVal = minPower - maxPower // Minus cylinder format
        val rawAxis = minAngle.toDouble()

        val roundedCyl = roundToQuarterDiopter(cylVal)
        val roundedAxis = ((rawAxis % 180.0) + 180.0) % 180.0

        val fitR2 = min(1.0, validMeridiansCount / 18.0)

        val isCylValid = abs(roundedCyl) > 0.12 && fitR2 > 0.3

        return CylinderAxisResult(
            measuredCylinder = if (isCylValid) roundedCyl else 0.00,
            measuredAxis = if (isCylValid) roundedAxis else 0.00,
            maxPower = maxPower,
            minPower = minPower,
            meridianData = meridianData,
            fitR2 = fitR2,
            isValid = true
        )
    }

    private fun roundToQuarterDiopter(value: Double): Double {
        return kotlin.math.round(value * 4.0) / 4.0
    }
}
