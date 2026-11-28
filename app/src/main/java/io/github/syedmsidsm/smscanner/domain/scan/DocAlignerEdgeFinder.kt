package io.github.syedmsidsm.smscanner.domain.scan

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.dnn.Dnn
import org.opencv.dnn.Net
import org.opencv.imgproc.Imgproc
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.min

/**
 * Neural document-corner finder powered by DocAligner LCNet100 (Apache-2.0, 4.55 MB).
 * Runs directly on OpenCV 4.14.0's built-in DNN module (zero extra runtime dependencies).
 */
class DocAlignerEdgeFinder(private val appContext: Context) : EdgeFinder {

    override val name: String = "DocAligner-Hybrid"

    private val fallback = OpenCvEdgeFinder()

    @Volatile
    private var net: Net? = null
    @Volatile
    private var loadFailed = false
    private var reusableRgbaBytes = ByteArray(0)

    /** Pre-loads the ONNX network off the main thread so the very first camera frame is instant. */
    fun warmUp() {
        ensureNet()
    }

    private fun ensureNet(): Net? {
        net?.let { return it }
        if (loadFailed) return null
        synchronized(this) {
            net?.let { return it }
            if (loadFailed) return null
            if (!OpenCvEdgeFinder.ensureLoaded()) {
                loadFailed = true
                return null
            }
            return runCatching {
                val modelFile = File(appContext.filesDir, "models/docaligner_lcnet100_v3.onnx")
                if (!modelFile.exists() || modelFile.length() == 0L) {
                    modelFile.parentFile?.mkdirs()
                    val tmp = File(modelFile.parentFile, "${modelFile.name}.tmp")
                    appContext.assets.open("models/$MODEL_FILE").use { input ->
                        tmp.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (!tmp.renameTo(modelFile)) {
                        tmp.copyTo(modelFile, overwrite = true)
                        tmp.delete()
                    }
                }
                val loaded = Dnn.readNetFromONNX(modelFile.absolutePath)
                loaded.setPreferableBackend(Dnn.DNN_BACKEND_OPENCV)
                loaded.setPreferableTarget(Dnn.DNN_TARGET_CPU)
                net = loaded
                loaded
            }.onFailure {
                android.util.Log.e(TAG, "Failed to load DocAligner ONNX via OpenCV DNN", it)
                loadFailed = true
            }.getOrNull()
        }
    }

    override fun findEdges(bitmap: Bitmap, workLongSide: Int): EdgeResult {
        val t0 = SystemClock.elapsedRealtime()
        val dnn = ensureNet() ?: return EdgeResult(null, 0f, SystemClock.elapsedRealtime() - t0)
        val rgba = Mat()
        val bgr = Mat()
        try {
            Utils.bitmapToMat(bitmap, rgba)
            Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
            return findEdgesBgr(dnn, bgr, normalize = false, t0 = t0)
        } finally {
            rgba.release()
            bgr.release()
        }
    }

    fun findEdgesRgba(
        rgbaBuffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        rotationDegrees: Int,
    ): EdgeResult {
        val t0 = SystemClock.elapsedRealtime()
        val dnn = ensureNet() ?: return EdgeResult(null, 0f, SystemClock.elapsedRealtime() - t0)
        if (width <= 0 || height <= 0) return EdgeResult(null, 0f, SystemClock.elapsedRealtime() - t0)

        val rgba = Mat(height, width, CvType.CV_8UC4)
        val bgr = Mat()
        val oriented = Mat()
        try {
            val rowBytes = width * 4
            val needed = height * rowBytes
            if (reusableRgbaBytes.size != needed) {
                reusableRgbaBytes = ByteArray(needed)
            }
            val bytes = reusableRgbaBytes
            val dup = rgbaBuffer.duplicate().apply { rewind() }
            if (rowStride == rowBytes) {
                dup.get(bytes, 0, min(bytes.size, dup.remaining()))
            } else {
                for (y in 0 until height) {
                    val pos = y * rowStride
                    if (pos + rowBytes <= dup.limit()) {
                        dup.position(pos)
                        dup.get(bytes, y * rowBytes, rowBytes)
                    }
                }
            }
            rgba.put(0, 0, bytes)
            Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
            when ((rotationDegrees % 360 + 360) % 360) {
                90 -> Core.rotate(bgr, oriented, Core.ROTATE_90_CLOCKWISE)
                180 -> Core.rotate(bgr, oriented, Core.ROTATE_180)
                270 -> Core.rotate(bgr, oriented, Core.ROTATE_90_COUNTERCLOCKWISE)
                else -> bgr.copyTo(oriented)
            }
            return findEdgesBgr(dnn, oriented, normalize = true, t0 = t0)
        } finally {
            rgba.release()
            bgr.release()
            oriented.release()
        }
    }

    private fun findEdgesBgr(dnn: Net, bgr: Mat, normalize: Boolean, t0: Long): EdgeResult {
        val origW = bgr.cols()
        val origH = bgr.rows()
        if (origW <= 0 || origH <= 0) return EdgeResult(null, 0f, SystemClock.elapsedRealtime() - t0)

        // Auto-gain lift for dimly lit rooms so the neural model sees normal indoor exposure
        val meanScalar = Core.mean(bgr)
        val meanLuma = 0.114 * meanScalar.`val`[0] + 0.587 * meanScalar.`val`[1] + 0.299 * meanScalar.`val`[2]
        val nnInput: Mat
        val ownedInput: Boolean
        if (meanLuma in 5.0..95.0) {
            val gain = (125.0 / meanLuma).coerceIn(1.0, 3.0)
            nnInput = Mat()
            bgr.convertTo(nnInput, -1, gain, 6.0)
            ownedInput = true
        } else {
            nnInput = bgr
            ownedInput = false
        }

        // Exact DocAligner preprocess: BGR, resize 256x256, divide by 255.0, NCHW
        val blob = Dnn.blobFromImage(
            nnInput,
            1.0 / 255.0,
            Size(INPUT_SIZE.toDouble(), INPUT_SIZE.toDouble()),
            Scalar(0.0, 0.0, 0.0),
            false,
            false,
        )
        val output = synchronized(dnn) {
            dnn.setInput(blob)
            dnn.forward()
        }
        blob.release()

        val neuralResult = decodeHeatmapOutput(output, origW, origH, normalize, t0)
        output.release()
        if (neuralResult.quad != null) {
            if (ownedInput) nnInput.release()
            return neuralResult
        }

        // Instant fallback to classic OpenCV on the auto-gain-lifted BGR Mat when neural misses a corner (e.g. dark/printed book cover)
        val fb = fallback.findEdgesBgr(nnInput, workLongSide = if (normalize) 480 else 1000, t0 = t0)
        if (ownedInput) nnInput.release()
        val minFallbackConf = if (meanLuma >= 45.0) 0.60f else 0.75f
        if (fb.quad == null || fb.confidence < minFallbackConf) return neuralResult
        val fbQuad = if (normalize) {
            val w = origW.toFloat().coerceAtLeast(1f)
            val h = origH.toFloat().coerceAtLeast(1f)
            Quad(
                tl = QuadPoint(fb.quad.tl.x / w, fb.quad.tl.y / h),
                tr = QuadPoint(fb.quad.tr.x / w, fb.quad.tr.y / h),
                br = QuadPoint(fb.quad.br.x / w, fb.quad.br.y / h),
                bl = QuadPoint(fb.quad.bl.x / w, fb.quad.bl.y / h),
            )
        } else {
            fb.quad
        }
        return fb.copy(quad = fbQuad, frameWidth = origW, frameHeight = origH)
    }

    private fun decodeHeatmapOutput(
        output: Mat,
        origW: Int,
        origH: Int,
        normalize: Boolean,
        t0: Long,
    ): EdgeResult {
        // Output shape is [1, 4, hmH, hmW]
        if (output.dims() < 4 || output.size(1) < 4) {
            return EdgeResult(null, 0f, SystemClock.elapsedRealtime() - t0, origW, origH)
        }
        val hmH = output.size(2)
        val hmW = output.size(3)
        val hmPixels = hmH * hmW
        val allData = FloatArray(4 * hmPixels)
        output.get(intArrayOf(0, 0, 0, 0), allData)

        val corners = ArrayList<QuadPoint>(4)
        var confSum = 0f
        var minPeak = 1f

        for (c in 0 until 4) {
            val offset = c * hmPixels
            val hmMat = Mat(hmH, hmW, CvType.CV_32FC1)
            hmMat.put(0, 0, allData.copyOfRange(offset, offset + hmPixels))
            val mm = Core.minMaxLoc(hmMat)
            val peak = mm.maxVal.toFloat()
            if (peak < HEATMAP_THRESHOLD) {
                hmMat.release()
                return EdgeResult(null, peak.coerceIn(0f, 1f), SystemClock.elapsedRealtime() - t0, origW, origH)
            }
            if (peak < minPeak) minPeak = peak
            confSum += peak.coerceIn(0f, 1f)

            val pt = extractHeatmapCentroid(hmMat, hmW, hmH)
            hmMat.release()
            if (pt == null) {
                return EdgeResult(null, 0f, SystemClock.elapsedRealtime() - t0, origW, origH)
            }
            val nx = (pt.x / hmW.toDouble()).toFloat().coerceIn(0f, 1f)
            val ny = (pt.y / hmH.toDouble()).toFloat().coerceIn(0f, 1f)
            if (normalize) {
                corners.add(QuadPoint(nx, ny))
            } else {
                corners.add(QuadPoint(nx * origW.toFloat(), ny * origH.toFloat()))
            }
        }

        val avgPeak = confSum / 4f
        if (avgPeak < AVG_HEATMAP_THRESHOLD) {
            return EdgeResult(null, avgPeak.coerceIn(0f, 1f), SystemClock.elapsedRealtime() - t0, origW, origH)
        }

        val ordered = orderCorners(corners)
        val quad = Quad(ordered[0], ordered[1], ordered[2], ordered[3])

        val refArea = if (normalize) 1f else (origW.toFloat() * origH.toFloat())
        val areaFrac = quad.area() / refArea.coerceAtLeast(1f)
        if (areaFrac < 0.08f) {
            return EdgeResult(null, 0f, SystemClock.elapsedRealtime() - t0, origW, origH)
        }

        val confidence = (0.5f * avgPeak + 0.5f * minPeak).coerceIn(0f, 1f)
        return EdgeResult(
            quad = quad,
            confidence = confidence,
            elapsedMs = SystemClock.elapsedRealtime() - t0,
            frameWidth = origW,
            frameHeight = origH,
        )
    }

    private fun extractHeatmapCentroid(hmMat: Mat, hmW: Int, hmH: Int): Point? {
        val bin = Mat()
        val u8 = Mat()
        val hierarchy = Mat()
        val contours = ArrayList<MatOfPoint>()
        try {
            Imgproc.threshold(hmMat, bin, HEATMAP_THRESHOLD.toDouble(), 255.0, Imgproc.THRESH_BINARY)
            bin.convertTo(u8, CvType.CV_8UC1)
            Imgproc.findContours(u8, contours, hierarchy, Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE)
            val largest = contours.maxByOrNull { Imgproc.contourArea(it) } ?: return null
            val moments = Imgproc.moments(largest)
            return if (moments.m00 > 1e-5) {
                Point(moments.m10 / moments.m00, moments.m01 / moments.m00)
            } else {
                val mm = Core.minMaxLoc(hmMat)
                Point(mm.maxLoc.x.coerceIn(0.0, (hmW - 1).toDouble()), mm.maxLoc.y.coerceIn(0.0, (hmH - 1).toDouble()))
            }
        } finally {
            contours.forEach { it.release() }
            hierarchy.release()
            bin.release()
            u8.release()
        }
    }

    private fun orderCorners(pts: List<QuadPoint>): List<QuadPoint> {
        val cx = pts.map { it.x }.average()
        val cy = pts.map { it.y }.average()
        val clockwise = pts.sortedBy { kotlin.math.atan2(it.y - cy, it.x - cx) }
        val tlIdx = clockwise.indices.minBy { clockwise[it].x + clockwise[it].y }
        return List(4) { i -> clockwise[(tlIdx + i) % 4] }
    }

    companion object {
        private const val TAG = "DocAlignerEdgeFinder"
        private const val MODEL_FILE = "docaligner_lcnet100.onnx"
        private const val INPUT_SIZE = 256
        private const val HEATMAP_THRESHOLD = 0.10f
        private const val AVG_HEATMAP_THRESHOLD = 0.22f
    }
}
