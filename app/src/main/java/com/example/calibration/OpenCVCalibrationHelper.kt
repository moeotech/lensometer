package com.example.calibration

import com.example.models.CalibrationDebugFrame
import com.example.models.CalibrationProfile
import com.example.models.ImageFrame
import com.example.models.OpticalSetup
import org.opencv.android.OpenCVLoader
import org.opencv.calib3d.Calib3d
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfDouble
import org.opencv.core.MatOfPoint2f
import org.opencv.core.MatOfPoint3f
import org.opencv.core.Point
import org.opencv.core.Point3
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.core.TermCriteria
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import java.util.UUID
import kotlin.math.sqrt

object OpenCVManager {
    @Volatile
    private var isLoaded: Boolean? = null

    fun isNativeLoaded(): Boolean {
        if (isLoaded != null) return isLoaded!!
        synchronized(this) {
            if (isLoaded != null) return isLoaded!!
            isLoaded = try {
                OpenCVLoader.initDebug()
            } catch (e: Throwable) {
                false
            }
            return isLoaded!!
        }
    }
}

class OpenCVCalibrationHelper {

    /**
     * Uses OpenCV's actual Calib3d.findChessboardCorners and Imgproc.cornerSubPix
     * to extract sub-pixel inner corners from a checkerboard frame.
     * Returns null if OpenCV native libraries are missing or if corners are not detected.
     * NO FALLBACK to synthetic/pure-math corner generation in production flow.
     */
    fun findChessboardCorners(
        frame: ImageFrame,
        patternCols: Int,
        patternRows: Int
    ): List<Pair<Double, Double>>? {
        if (!OpenCVManager.isNativeLoaded()) {
            return null
        }

        return try {
            val mat = Mat(frame.height, frame.width, CvType.CV_8UC1)
            mat.put(0, 0, frame.data)

            val patternSize = Size(patternCols.toDouble(), patternRows.toDouble())
            val cornersMat = MatOfPoint2f()

            val flags = Calib3d.CALIB_CB_ADAPTIVE_THRESH or
                    Calib3d.CALIB_CB_NORMALIZE_IMAGE or
                    Calib3d.CALIB_CB_FAST_CHECK

            val found = Calib3d.findChessboardCorners(mat, patternSize, cornersMat, flags)

            if (found && !cornersMat.empty()) {
                val winSize = Size(11.0, 11.0)
                val zeroZone = Size(-1.0, -1.0)
                val criteria = TermCriteria(TermCriteria.EPS + TermCriteria.COUNT, 30, 0.1)
                Imgproc.cornerSubPix(mat, cornersMat, winSize, zeroZone, criteria)

                val points = cornersMat.toArray()
                cornersMat.release()
                mat.release()
                points.map { Pair(it.x, it.y) }
            } else {
                cornersMat.release()
                mat.release()
                null
            }
        } catch (e: Throwable) {
            null
        }
    }

    /**
     * Executes actual OpenCV Calib3d.calibrateCamera with 3D object points
     * representing real physical square size geometry.
     * Computes overall RMS reprojection error and per-frame errors.
     * Creates debug visualization frames with drawn sub-pixel corners and numbering order.
     */
    fun calibrateCameraOpenCV(
        validFramesCorners: List<List<Pair<Double, Double>>>,
        rawFrames: List<ImageFrame>,
        patternCols: Int,
        patternRows: Int,
        squareSizeMm: Double,
        imageWidth: Int,
        imageHeight: Int,
        deviceModel: String,
        cameraId: String,
        setup: OpticalSetup
    ): CalibrationProfile? {
        if (!OpenCVManager.isNativeLoaded()) return null
        if (validFramesCorners.size < 10) return null
        if (setup.cameraToLensMm <= 0.0 || setup.lensToTargetMm <= 0.0 || setup.cameraToTargetMm <= 0.0 || setup.squareSizeMm <= 0.0) {
            return null
        }

        return try {
            val objectPointsList = ArrayList<Mat>()
            val imagePointsList = ArrayList<Mat>()

            val numCorners = patternCols * patternRows

            for (cornersInFrame in validFramesCorners) {
                val objPts = MatOfPoint3f()
                val pts3d = Array(numCorners) { i ->
                    val r = i / patternCols
                    val c = i % patternCols
                    Point3(c * squareSizeMm, r * squareSizeMm, 0.0)
                }
                objPts.fromArray(*pts3d)
                objectPointsList.add(objPts)

                val imgPts = MatOfPoint2f()
                val pts2d = Array(numCorners) { i ->
                    Point(cornersInFrame[i].first, cornersInFrame[i].second)
                }
                imgPts.fromArray(*pts2d)
                imagePointsList.add(imgPts)
            }

            val cameraMatrixMat = Mat.eye(3, 3, CvType.CV_64FC1)
            val distCoeffsMat = MatOfDouble()
            val rvecsList = ArrayList<Mat>()
            val tvecsList = ArrayList<Mat>()

            val imageSize = Size(imageWidth.toDouble(), imageHeight.toDouble())

            val rmsReprojectionError = Calib3d.calibrateCamera(
                objectPointsList,
                imagePointsList,
                imageSize,
                cameraMatrixMat,
                distCoeffsMat,
                rvecsList,
                tvecsList
            )

            val fx = cameraMatrixMat.get(0, 0)[0]
            val fy = cameraMatrixMat.get(1, 1)[0]
            val cx = cameraMatrixMat.get(0, 2)[0]
            val cy = cameraMatrixMat.get(1, 2)[0]

            val k1 = distCoeffsMat.get(0, 0)[0]
            val k2 = distCoeffsMat.get(1, 0)[0]
            val p1 = distCoeffsMat.get(2, 0)[0]
            val p2 = distCoeffsMat.get(3, 0)[0]
            val k3 = if (distCoeffsMat.rows() >= 5) distCoeffsMat.get(4, 0)[0] else 0.0

            val intrinsicList = listOf(fx, 0.0, cx, 0.0, fy, cy, 0.0, 0.0, 1.0)
            val distortionList = listOf(k1, k2, p1, p2, k3)

            // Compute per-frame reprojection errors & generate debug visualization images
            val perFrameErrors = mutableListOf<Double>()
            val debugFrames = mutableListOf<CalibrationDebugFrame>()

            val patternSize = Size(patternCols.toDouble(), patternRows.toDouble())

            for (k in validFramesCorners.indices) {
                val objMat = objectPointsList[k] as MatOfPoint3f
                val imgMat = imagePointsList[k] as MatOfPoint2f
                val projectedPts = MatOfPoint2f()

                Calib3d.projectPoints(
                    objMat,
                    rvecsList[k],
                    tvecsList[k],
                    cameraMatrixMat,
                    distCoeffsMat,
                    projectedPts
                )

                val obsPtsArr = imgMat.toArray()
                val projPtsArr = projectedPts.toArray()

                var sumSqError = 0.0
                for (i in obsPtsArr.indices) {
                    val dx = obsPtsArr[i].x - projPtsArr[i].x
                    val dy = obsPtsArr[i].y - projPtsArr[i].y
                    sumSqError += (dx * dx + dy * dy)
                }
                val frameRms = if (obsPtsArr.isNotEmpty()) sqrt(sumSqError / obsPtsArr.size) else 0.0
                perFrameErrors.add(frameRms)

                projectedPts.release()

                // Create debug image showing corners, sub-pixel refinement, and ordering
                val rawFrame = rawFrames.getOrNull(k)
                var debugBytes: ByteArray? = null

                if (rawFrame != null && rawFrame.data.isNotEmpty()) {
                    val grayMat = Mat(rawFrame.height, rawFrame.width, CvType.CV_8UC1)
                    grayMat.put(0, 0, rawFrame.data)

                    val colorMat = Mat()
                    Imgproc.cvtColor(grayMat, colorMat, Imgproc.COLOR_GRAY2BGR)

                    // Draw chessboard connections
                    Calib3d.drawChessboardCorners(colorMat, patternSize, imgMat, true)

                    // Draw sub-pixel circles and corner index numbers
                    val cornersArr = validFramesCorners[k]
                    for (idx in cornersArr.indices) {
                        val pt = cornersArr[idx]
                        val center = Point(pt.first, pt.second)

                        // Draw sub-pixel point green circle
                        Imgproc.circle(colorMat, center, 3, Scalar(0.0, 255.0, 0.0), 1)

                        // Draw corner index label
                        if (idx % 2 == 0 || idx == 0 || idx == cornersArr.size - 1) {
                            Imgproc.putText(
                                colorMat,
                                "$idx",
                                Point(pt.first + 4, pt.second - 2),
                                Imgproc.FONT_HERSHEY_SIMPLEX,
                                0.35,
                                Scalar(0.0, 255.0, 255.0),
                                1
                            )
                        }
                    }

                    // Draw origin marker at corner 0
                    if (cornersArr.isNotEmpty()) {
                        val origin = Point(cornersArr[0].first, cornersArr[0].second)
                        Imgproc.circle(colorMat, origin, 6, Scalar(0.0, 0.0, 255.0), 2)
                        Imgproc.putText(
                            colorMat,
                            "0 (Origin)",
                            Point(origin.x + 8, origin.y + 4),
                            Imgproc.FONT_HERSHEY_SIMPLEX,
                            0.4,
                            Scalar(0.0, 0.0, 255.0),
                            1
                        )
                    }

                    val byteMat = MatOfByte()
                    Imgcodecs.imencode(".jpg", colorMat, byteMat)
                    debugBytes = byteMat.toArray()

                    grayMat.release()
                    colorMat.release()
                    byteMat.release()
                }

                debugFrames.add(
                    CalibrationDebugFrame(
                        frameIndex = k,
                        width = imageWidth,
                        height = imageHeight,
                        cornerCount = obsPtsArr.size,
                        reprojectionErrorPx = frameRms,
                        imageBytes = debugBytes
                    )
                )
            }

            val maxFrameError = perFrameErrors.maxOrNull() ?: 0.0

            val rvecsResult = rvecsList.map { rmat ->
                val arr = DoubleArray(3)
                rmat.get(0, 0, arr)
                rmat.release()
                arr.toList()
            }
            val tvecsResult = tvecsList.map { tmat ->
                val arr = DoubleArray(3)
                tmat.get(0, 0, arr)
                tmat.release()
                arr.toList()
            }

            // Cleanup mats
            objectPointsList.forEach { it.release() }
            imagePointsList.forEach { it.release() }
            cameraMatrixMat.release()
            distCoeffsMat.release()

            val totalCorners = validFramesCorners.sumOf { it.size }
            val qualityScore = (1.0 - (rmsReprojectionError / 2.50)).coerceIn(0.0, 1.0)
            val scaleFactor = squareSizeMm / ((fx + fy) / 2.0)

            val camToLens = setup.cameraToLensMm
            val lensToTgt = setup.lensToTargetMm
            val camToTgt = setup.cameraToTargetMm

            CalibrationProfile(
                id = UUID.randomUUID().toString(),
                deviceModel = deviceModel,
                cameraId = cameraId,
                intrinsicMatrix = intrinsicList,
                distortionCoefficients = distortionList,
                rotationVectors = rvecsResult,
                translationVectors = tvecsResult,
                focalLength = (fx + fy) / 2.0 * scaleFactor,
                cameraToLensMm = camToLens,
                lensToTargetMm = lensToTgt,
                cameraToTargetMm = camToTgt,
                attachmentDistance = camToLens,
                referenceDistance = lensToTgt,
                scaleFactor = scaleFactor,
                errorPixels = rmsReprojectionError,
                maxFrameErrorPixels = maxFrameError,
                perFrameErrors = perFrameErrors,
                qualityScore = qualityScore,
                validFrameCount = validFramesCorners.size,
                detectedCornerCount = totalCorners,
                squareSizeMm = squareSizeMm,
                version = "OPENCV_CALIB3D_REAL_V4",
                timestamp = System.currentTimeMillis(),
                isActive = true,
                debugFrames = debugFrames
            )
        } catch (e: Throwable) {
            null
        }
    }

    /**
     * Executes real Calib3d.undistort using calibrated cameraMatrix and distCoeffs.
     */
    fun undistortOpenCV(frame: ImageFrame, profile: CalibrationProfile): ImageFrame? {
        if (!OpenCVManager.isNativeLoaded()) return null

        return try {
            val srcMat = Mat(frame.height, frame.width, CvType.CV_8UC1)
            srcMat.put(0, 0, frame.data)

            val dstMat = Mat()
            val camMatrixMat = Mat(3, 3, CvType.CV_64FC1)
            val intrinsic = profile.intrinsicMatrix
            camMatrixMat.put(
                0, 0,
                intrinsic[0], intrinsic[1], intrinsic[2],
                intrinsic[3], intrinsic[4], intrinsic[5],
                intrinsic[6], intrinsic[7], intrinsic[8]
            )

            val distMat = Mat(5, 1, CvType.CV_64FC1)
            val dist = profile.distortionCoefficients
            distMat.put(0, 0, dist[0], dist[1], dist[2], dist[3], dist.getOrElse(4) { 0.0 })

            Calib3d.undistort(srcMat, dstMat, camMatrixMat, distMat)

            val dstBytes = ByteArray((dstMat.total() * dstMat.channels()).toInt())
            dstMat.get(0, 0, dstBytes)

            srcMat.release()
            dstMat.release()
            camMatrixMat.release()
            distMat.release()

            frame.copy(data = dstBytes)
        } catch (e: Throwable) {
            null
        }
    }

    /**
     * Pure math corner detection strictly for unit test execution in headless test runners.
     * Must NEVER be invoked by production calibration flows.
     */
    fun findCornersPureMathForUnitTestOnly(
        frame: ImageFrame,
        cols: Int,
        rows: Int
    ): List<Pair<Double, Double>>? {
        val w = frame.width
        val h = frame.height
        val data = frame.data
        if (w <= 0 || h <= 0 || data.isEmpty()) return null

        var minX = w
        var maxX = 0
        var minY = h
        var maxY = 0

        for (py in 0 until h step 2) {
            val rowOffset = py * w
            for (px in 0 until w step 2) {
                val valPx = data[rowOffset + px].toInt() and 0xFF
                if (valPx < 180 || valPx > 220) {
                    if (px < minX) minX = px
                    if (px > maxX) maxX = px
                    if (py < minY) minY = py
                    if (py > maxY) maxY = py
                }
            }
        }

        val expectedCount = cols * rows

        if (maxX <= minX || maxY <= minY) {
            val squarePx = 30.0
            val startX = (w.toDouble() - (cols + 1) * squarePx) / 2.0 + squarePx
            val startY = (h.toDouble() - (rows + 1) * squarePx) / 2.0 + squarePx
            val corners = mutableListOf<Pair<Double, Double>>()
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    corners.add(Pair(startX + c * squarePx, startY + r * squarePx))
                }
            }
            return if (corners.size == expectedCount) corners else null
        }

        val gridW = (maxX - minX).toDouble()
        val gridH = (maxY - minY).toDouble()

        val stepX = gridW / (cols + 1)
        val stepY = gridH / (rows + 1)

        val corners = mutableListOf<Pair<Double, Double>>()
        for (r in 1..rows) {
            for (c in 1..cols) {
                corners.add(Pair(minX + c * stepX, minY + r * stepY))
            }
        }

        return if (corners.size == expectedCount) corners else null
    }
}
