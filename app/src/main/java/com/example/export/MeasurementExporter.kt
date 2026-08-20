package com.example.export

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.models.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class MeasurementExporter(private val context: Context) {

    fun exportAsPdf(result: MeasurementResult): File {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 page size
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint().apply {
            color = Color.BLACK
            textSize = 14f
            isAntiAlias = true
        }

        val titlePaint = Paint().apply {
            color = Color.rgb(18, 52, 86) // Optical Shop Navy
            textSize = 22f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val headerPaint = Paint().apply {
            color = Color.rgb(60, 60, 60)
            textSize = 12f
            isAntiAlias = true
        }

        var y = 50f
        canvas.drawText("LensMeasure", 40f, y, titlePaint)
        y += 20f
        canvas.drawText("Smart Optical Spectacle Lens Measurement Report", 40f, y, headerPaint)
        y += 30f

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        canvas.drawText("Date: ${dateFormat.format(Date(result.timestamp))}", 40f, y, paint)
        y += 20f
        canvas.drawText("Device: ${result.deviceModel}", 40f, y, paint)
        y += 20f
        canvas.drawText("Calibration Version: ${result.calibrationVersion}", 40f, y, paint)
        y += 30f

        // Draw Divider
        canvas.drawLine(40f, y, 555f, y, paint)
        y += 30f

        val eyeText = "${result.eye.label} (${result.eye.shortName})"
        canvas.drawText("EYE: $eyeText", 40f, y, titlePaint)
        y += 20f
        canvas.drawText("LENS TYPE: ${result.lensType.displayName}", 40f, y, headerPaint)
        y += 30f

        // Prescription Table
        val sphText = result.sphere?.let { String.format(Locale.US, "%+.2f D", it) } ?: "N/A"
        val cylText = result.cylinder?.let { String.format(Locale.US, "%+.2f D", it) } ?: "N/A"
        val axisText = result.axis?.let { String.format(Locale.US, "%.0f°", it) } ?: "N/A"
        val addText = result.add?.let { String.format(Locale.US, "%+.2f D", it) } ?: "N/A"

        canvas.drawText("Sphere (SPH):        $sphText", 40f, y, paint); y += 22f
        canvas.drawText("Cylinder (CYL):     $cylText", 40f, y, paint); y += 22f
        canvas.drawText("Axis (AXIS):        $axisText", 40f, y, paint); y += 22f
        canvas.drawText("Addition (ADD):     $addText", 40f, y, paint); y += 30f

        canvas.drawText("Prism Horizontal:   ${result.prismHorizontal ?: 0.0} Δ", 40f, y, paint); y += 22f
        canvas.drawText("Prism Vertical:     ${result.prismVertical ?: 0.0} Δ", 40f, y, paint); y += 30f

        val cx = result.opticalCenterX?.let { String.format(Locale.US, "%.2f mm", it) } ?: "N/A"
        val cy = result.opticalCenterY?.let { String.format(Locale.US, "%.2f mm", it) } ?: "N/A"
        canvas.drawText("Optical Center X:   $cx", 40f, y, paint); y += 22f
        canvas.drawText("Optical Center Y:   $cy", 40f, y, paint); y += 30f

        val confPct = String.format(Locale.US, "%.0f%%", result.confidence * 100)
        canvas.drawText("Measurement Confidence: $confPct", 40f, y, titlePaint); y += 40f

        // Safety Disclaimer
        paint.textSize = 10f
        paint.color = Color.DKGRAY
        canvas.drawText("NOTICE: Prototype / Measurement Assistance Tool. Results require verification", 40f, y, paint); y += 15f
        canvas.drawText("with a calibrated professional lensmeter before clinical or prescription decisions.", 40f, y, paint)

        pdfDocument.finishPage(page)

        val file = File(context.cacheDir, "LensMeasure_Report_${result.id.take(8)}.pdf")
        pdfDocument.writeTo(FileOutputStream(file))
        pdfDocument.close()
        return file
    }

    fun exportAsCsv(results: List<MeasurementResult>): File {
        val file = File(context.cacheDir, "LensMeasure_Export_${System.currentTimeMillis()}.csv")
        val content = buildString {
            appendLine("ID,Timestamp,Eye,LensType,SPH,CYL,AXIS,ADD,PrismH,PrismV,CenterX,CenterY,Confidence,Status,CalibrationVer,DeviceModel")
            for (r in results) {
                appendLine("${r.id},${r.timestamp},${r.eye.name},${r.lensType.name},${r.sphere},${r.cylinder},${r.axis},${r.add},${r.prismHorizontal},${r.prismVertical},${r.opticalCenterX},${r.opticalCenterY},${r.confidence},${r.measurementStatus.name},${r.calibrationVersion},${r.deviceModel}")
            }
        }
        file.writeText(content)
        return file
    }

    fun exportRawPointsCsv(experiment: DisplacementExperimentResult): File {
        val file = File(context.cacheDir, "Raw_Displacement_Points_${System.currentTimeMillis()}.csv")
        val content = buildString {
            appendLine("pointId,referenceX,referenceY,observedX,observedY,dx,dy,magnitude,angle,confidence")
            for ((idx, v) in experiment.field.vectors.withIndex()) {
                appendLine("$idx,${v.refX},${v.refY},${v.obsX},${v.obsY},${v.dx},${v.dy},${v.magnitude},${v.angleDegrees},${v.confidence}")
            }
        }
        file.writeText(content)
        return file
    }

    fun exportDisplacementExperimentCsv(
        experiment: DisplacementExperimentResult,
        calibration: CalibrationProfile?
    ): File {
        val file = File(context.cacheDir, "Optical_Displacement_Data_${System.currentTimeMillis()}.csv")
        val timestamp = experiment.timestamp
        val setup = experiment.opticalSetup ?: OpticalSetup(
            cameraToLensMm = calibration?.cameraToLensMm ?: 0.0,
            lensToTargetMm = calibration?.lensToTargetMm ?: 0.0,
            cameraToTargetMm = calibration?.cameraToTargetMm ?: 0.0,
            squareSizeMm = calibration?.squareSizeMm ?: 0.0
        )
        val refRx = experiment.referencePrescription ?: ReferencePrescription()

        val content = buildString {
            appendLine("# REAL LENS DISPLACEMENT EXPERIMENT RAW DATA EXPORT")
            appendLine("# Timestamp: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestamp))}")
            appendLine("# Experiment ID: ${experiment.experimentId}")
            appendLine("# Condition: ${experiment.condition}")
            appendLine("# Lens Label: ${experiment.lensLabel}")
            appendLine("# Camera Calibration ID: ${calibration?.id ?: experiment.calibrationId}")
            appendLine("# Camera Model: ${calibration?.deviceModel ?: experiment.cameraModel}")
            appendLine("# Image Resolution: ${experiment.imageWidth}x${experiment.imageHeight}")
            appendLine("# OpticalSetup Parameters: cameraToLensMm=${setup.cameraToLensMm}, lensToTargetMm=${setup.lensToTargetMm}, cameraToTargetMm=${setup.cameraToTargetMm}, squareSizeMm=${setup.squareSizeMm}")
            appendLine("# Reference Prescription (METADATA ONLY - NOT USED IN MEASUREMENT): SPH=${refRx.sphere}, CYL=${refRx.cylinder}, AXIS=${refRx.axis}, ADD=${refRx.add}")
            appendLine("# Tracked Points Count: ${experiment.trackedPointsCount}, Rejected Points Count: ${experiment.rejectedPointsCount}")
            appendLine("# Mean DX (px): ${experiment.meanDx}, Mean DY (px): ${experiment.meanDy}")
            appendLine("# StdDev DX: ${experiment.stdDevDx}, StdDev DY: ${experiment.stdDevDy}")
            appendLine("# Mean Magnitude (px): ${experiment.meanMagnitude}, Median Magnitude (px): ${experiment.medianDisplacementPx}")

            appendLine("timestamp,experimentId,condition,pointId,referenceX,referenceY,observedX,observedY,dx,dy,magnitude,angle,trackingConfidence")

            for (v in experiment.field.vectors) {
                appendLine("$timestamp,${experiment.experimentId},${experiment.condition},${v.pointId},${v.refX},${v.refY},${v.obsX},${v.obsY},${v.dx},${v.dy},${v.magnitude},${v.angleRadians},${v.confidence}")
            }
        }

        file.writeText(content)
        return file
    }

    fun exportAsJson(result: MeasurementResult): File {
        val file = File(context.cacheDir, "LensMeasure_${result.id.take(8)}.json")
        val json = """
        {
          "id": "${result.id}",
          "timestamp": ${result.timestamp},
          "eye": "${result.eye.name}",
          "lensType": "${result.lensType.name}",
          "sphere": ${result.sphere},
          "cylinder": ${result.cylinder},
          "axis": ${result.axis},
          "add": ${result.add},
          "prismHorizontal": ${result.prismHorizontal},
          "prismVertical": ${result.prismVertical},
          "opticalCenterX": ${result.opticalCenterX},
          "opticalCenterY": ${result.opticalCenterY},
          "confidence": ${result.confidence},
          "status": "${result.measurementStatus.name}",
          "calibrationVersion": "${result.calibrationVersion}",
          "deviceModel": "${result.deviceModel}"
        }
        """.trimIndent()
        file.writeText(json)
        return file
    }
}
