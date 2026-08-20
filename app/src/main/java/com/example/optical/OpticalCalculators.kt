package com.example.optical

import kotlin.math.*

class SphereCalculator {
    /**
     * Calculates Spherical Power in Diopters based on target displacement math:
     * P = delta_d / (r_mm * L_target_lens_m)
     */
    fun calculateSphere(
        displacementsPx: List<Double>,
        radiiPx: List<Double>,
        scaleMmPerPx: Double,
        targetToLensMm: Double
    ): Double {
        if (displacementsPx.isEmpty() || radiiPx.isEmpty()) return 0.0

        val targetToLensMeters = targetToLensMm / 1000.0
        var totalPower = 0.0
        var count = 0

        for (i in displacementsPx.indices) {
            val deltaMm = displacementsPx[i] * scaleMmPerPx
            val radiusMm = radiiPx[i] * scaleMmPerPx
            if (radiusMm > 0.5) { // avoid division by zero near optical center
                val radiusMeters = radiusMm / 1000.0
                val powerD = deltaMm / (radiusMeters * targetToLensMeters * 1000.0)
                totalPower += powerD
                count++
            }
        }

        val rawPower = if (count > 0) totalPower / count else 0.0
        return roundToQuarterDiopter(rawPower)
    }

    private fun roundToQuarterDiopter(value: Double): Double {
        return kotlin.math.round(value * 4.0) / 4.0
    }
}

class CylinderCalculator {
    data class CylinderResult(
        val sph: Double,
        val cyl: Double,
        val axis: Double
    )

    /**
     * Analyzes power response P(theta) across 18 meridians (0, 10, ..., 170)
     * Fits sinusoidal response: P(theta) = SPH + CYL * sin^2(theta - AXIS)
     */
    fun calculateCylinderAndAxis(
        meridianPowers: Map<Int, Double> // Angle in deg -> Measured Power
    ): CylinderResult {
        if (meridianPowers.isEmpty()) {
            return CylinderResult(0.0, 0.0, 0.0)
        }

        var minPower = Double.MAX_VALUE
        var maxPower = -Double.MAX_VALUE
        var minAngle = 0
        var maxAngle = 0

        for ((angle, power) in meridianPowers) {
            if (power < minPower) {
                minPower = power
                minAngle = angle
            }
            if (power > maxPower) {
                maxPower = power
                maxAngle = angle
            }
        }

        // Minus cylinder format: SPH = maxPower, CYL = minPower - maxPower, AXIS = minAngle
        val sph = roundToQuarter(maxPower)
        val cyl = roundToQuarter(minPower - maxPower)
        val rawAxis = minAngle.toDouble()
        val normalizedAxis = ((rawAxis % 180.0) + 180.0) % 180.0

        return CylinderResult(
            sph = sph,
            cyl = cyl,
            axis = normalizedAxis
        )
    }

    private fun roundToQuarter(value: Double): Double {
        return kotlin.math.round(value * 4.0) / 4.0
    }
}

class AxisCalculator {
    fun normalizeAxis(axisDegrees: Double): Double {
        var norm = axisDegrees % 180.0
        if (norm < 0) norm += 180.0
        if (norm == 0.0 && axisDegrees >= 180.0) norm = 180.0
        return kotlin.math.round(norm)
    }
}

class PrismCalculator {
    data class PrismResult(
        val horizontalPrism: Double,
        val verticalPrism: Double,
        val baseDirectionH: String, // "IN", "OUT", "NONE"
        val baseDirectionV: String  // "UP", "DOWN", "NONE"
    )

    /**
     * Prentice's Rule: Prism = Power * Decentration (cm)
     */
    fun calculatePrism(
        decentrationXMm: Double,
        decentrationYMm: Double,
        spherePower: Double,
        isRightEye: Boolean
    ): PrismResult {
        val hPrism = (decentrationXMm / 10.0) * abs(spherePower)
        val vPrism = (decentrationYMm / 10.0) * abs(spherePower)

        val baseH = when {
            hPrism < 0.05 -> "NONE"
            decentrationXMm > 0 -> if (isRightEye) "OUT" else "IN"
            else -> if (isRightEye) "IN" else "OUT"
        }

        val baseV = when {
            vPrism < 0.05 -> "NONE"
            decentrationYMm > 0 -> "UP"
            else -> "DOWN"
        }

        return PrismResult(
            horizontalPrism = (kotlin.math.round(hPrism * 100.0) / 100.0),
            verticalPrism = (kotlin.math.round(vPrism * 100.0) / 100.0),
            baseDirectionH = baseH,
            baseDirectionV = baseV
        )
    }
}

class OpticalCenterCalculator {
    data class OpticalCenterResult(
        val xMm: Double,
        val yMm: Double,
        val confidenceScore: Double
    )

    fun calculateCenter(
        lensCenterX: Float,
        lensCenterY: Float,
        zeroDeflectionX: Float,
        zeroDeflectionY: Float,
        scaleMmPerPx: Double
    ): OpticalCenterResult {
        val deltaXPx = (zeroDeflectionX - lensCenterX).toDouble()
        val deltaYPx = (zeroDeflectionY - lensCenterY).toDouble()

        val xMm = deltaXPx * scaleMmPerPx
        val yMm = deltaYPx * scaleMmPerPx

        val distPx = sqrt(deltaXPx * deltaXPx + deltaYPx * deltaYPx)
        val confidence = max(0.5, 1.0 - (distPx / 500.0))

        return OpticalCenterResult(
            xMm = (kotlin.math.round(xMm * 100.0) / 100.0),
            yMm = (kotlin.math.round(yMm * 100.0) / 100.0),
            confidenceScore = confidence
        )
    }
}
