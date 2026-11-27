package io.github.syedmsidsm.smscanner.domain.scan

import android.graphics.Bitmap
import android.os.SystemClock
import org.opencv.android.OpenCVLoader
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfInt
import org.opencv.core.MatOfPoint
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 1:1 Kotlin port of docs/reference/old-app/guidance/reference_detect.py (SPEC Block 3 step 3).
 * Runs on both still Bitmaps (workLongSide = 1000) and live CameraX Y-plane / RGB frames (workLongSide = 480).
 */
class OpenCvEdgeFinder : EdgeFinder {

    override val name: String = "OpenCV-Classic"

    companion object {
        private const val MIN_AREA_FRACTION = 0.15
        private const val MIN_ANGLE = 45.0
        private const val MAX_ANGLE = 135.0
        private const val MIN_PAPERNESS = 0.50

        @Volatile
        private var initialized = false

        fun ensureLoaded(): Boolean {
            if (!initialized) {
                synchronized(this) {
                    if (!initialized) {
                        initialized = OpenCVLoader.initLocal()
                    }
                }
            }
            return initialized
        }
    }

    override fun findEdges(bitmap: Bitmap, workLongSide: Int): EdgeResult {
        val t0 = SystemClock.elapsedRealtime()
        if (!ensureLoaded()) {
            return EdgeResult(quad = null, confidence = 0f, elapsedMs = SystemClock.elapsedRealtime() - t0)
        }
        val rgba = Mat()
        val bgr = Mat()
        try {
            Utils.bitmapToMat(bitmap, rgba)
            Imgproc.cvtColor(rgba, bgr, Imgproc.COLOR_RGBA2BGR)
            return findEdgesBgr(bgr, workLongSide, t0)
        } finally {
            rgba.release()
            bgr.release()
        }
    }

    /**
     * Accurate, anti-aliased live-preview detection from a CameraX RGBA_8888 ImageProxy.
     * Uses native-converted RGBA + OpenCV INTER_AREA downscale (exact match to reference_detect.py).
     */
    fun findEdgesRgba(
        rgbaBuffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        rotationDegrees: Int,
        workLongSide: Int = 640,
    ): EdgeResult {
        val t0 = SystemClock.elapsedRealtime()
        if (!ensureLoaded() || width <= 0 || height <= 0) {
            return EdgeResult(quad = null, confidence = 0f, elapsedMs = SystemClock.elapsedRealtime() - t0)
        }
        val rgba = Mat(height, width, CvType.CV_8UC4)
        val bgr = Mat()
        val oriented = Mat()
        try {
            val rowBytes = width * 4
            val bytes = ByteArray(height * rowBytes)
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
            val res = findEdgesBgr(oriented, workLongSide, t0)
            val ow = oriented.cols()
            val oh = oriented.rows()
            val normQuad = res.quad?.let { q ->
                Quad(
                    tl = QuadPoint(q.tl.x / ow.toFloat(), q.tl.y / oh.toFloat()),
                    tr = QuadPoint(q.tr.x / ow.toFloat(), q.tr.y / oh.toFloat()),
                    br = QuadPoint(q.br.x / ow.toFloat(), q.br.y / oh.toFloat()),
                    bl = QuadPoint(q.bl.x / ow.toFloat(), q.bl.y / oh.toFloat()),
                )
            }
            return res.copy(quad = normQuad, frameWidth = ow, frameHeight = oh)
        } finally {
            rgba.release()
            bgr.release()
            oriented.release()
        }
    }

    /**
     * Fast luma, glare, and Laplacian sharpness metrics directly on a CameraX RGBA_8888 buffer.
     */
    fun analyzeRgbaQuality(
        rgbaBuffer: ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
    ): FrameQuality {
        val step = max(2, max(width, height) / 160)
        val limit = rgbaBuffer.limit()
        fun lumaAt(x: Int, y: Int): Int {
            val idx = y * rowStride + x * 4
            if (idx < 0 || idx + 2 >= limit) return 0
            val r = rgbaBuffer.get(idx).toInt() and 0xFF
            val g = rgbaBuffer.get(idx + 1).toInt() and 0xFF
            val b = rgbaBuffer.get(idx + 2).toInt() and 0xFF
            return (77 * r + 150 * g + 29 * b) shr 8
        }
        var lumaSum = 0.0
        var brightCount = 0
        var sampleCount = 0
        var lapSum = 0.0
        var lapSqSum = 0.0
        var lapCount = 0
        var y = step
        while (y < height - step) {
            var x = step
            while (x < width - step) {
                val c = lumaAt(x, y)
                lumaSum += c
                if (c >= 245) brightCount++
                sampleCount++
                val lap = (4 * c - lumaAt(x - step, y) - lumaAt(x + step, y) - lumaAt(x, y - step) - lumaAt(x, y + step)).toDouble()
                lapSum += lap
                lapSqSum += lap * lap
                lapCount++
                x += step
            }
            y += step
        }
        val meanLuma = if (sampleCount > 0) (lumaSum / sampleCount).toFloat() else 128f
        val glareRatio = if (sampleCount > 0) brightCount.toFloat() / sampleCount.toFloat() else 0f
        val variance = if (lapCount > 1) {
            val meanLap = lapSum / lapCount
            (lapSqSum / lapCount - meanLap * meanLap).coerceAtLeast(0.0).toFloat()
        } else {
            100f
        }
        return FrameQuality(meanLuma = meanLuma, brightPixelRatio = glareRatio, sharpness = variance)
    }

    fun findEdgesBgr(bgr: Mat, workLongSide: Int = 1000, t0: Long = SystemClock.elapsedRealtime()): EdgeResult {
        val fullH = bgr.rows()
        val fullW = bgr.cols()
        if (fullH <= 0 || fullW <= 0) {
            return EdgeResult(null, 0f, SystemClock.elapsedRealtime() - t0)
        }

        val scale = workLongSide.toDouble() / max(fullH, fullW).toDouble()
        val small = Mat()
        val actualScale = if (scale < 1.0) {
            Imgproc.resize(
                bgr,
                small,
                Size((fullW * scale).roundToInt().toDouble(), (fullH * scale).roundToInt().toDouble()),
                0.0,
                0.0,
                Imgproc.INTER_AREA,
            )
            scale
        } else {
            bgr.copyTo(small)
            1.0
        }

        val h = small.rows()
        val w = small.cols()
        val paperMask = paperMaskOf(small)
        val candidates = collectCandidates(small, paperMask)

        var bestScore = 0.0
        var bestConfidence = 0f
        var bestQuad: Array<Point>? = null

        try {
            for ((contour, rawQuad) in candidates) {
                val (s, conf, ordered) = scoreQuad(rawQuad, contour, w, h, paperMask)
                if (s > bestScore) {
                    bestScore = s
                    bestConfidence = conf
                    bestQuad = ordered
                }
                contour.release()
            }
        } finally {
            paperMask.release()
            small.release()
        }

        val elapsed = SystemClock.elapsedRealtime() - t0
        if (bestQuad == null) {
            return EdgeResult(quad = null, confidence = 0f, elapsedMs = elapsed)
        }

        val inv = (1.0 / actualScale).toFloat()
        val quad = Quad(
            tl = QuadPoint(bestQuad[0].x.toFloat() * inv, bestQuad[0].y.toFloat() * inv),
            tr = QuadPoint(bestQuad[1].x.toFloat() * inv, bestQuad[1].y.toFloat() * inv),
            br = QuadPoint(bestQuad[2].x.toFloat() * inv, bestQuad[2].y.toFloat() * inv),
            bl = QuadPoint(bestQuad[3].x.toFloat() * inv, bestQuad[3].y.toFloat() * inv),
        )
        return EdgeResult(quad = quad, confidence = bestConfidence.coerceIn(0f, 1f), elapsedMs = elapsed)
    }

    private fun paperMaskOf(small: Mat): Mat {
        val blurred = Mat()
        val hsv = Mat()
        val channels = ArrayList<Mat>(3)
        val vWork = Mat()
        val vOtsu = Mat()
        val vBright = Mat()
        val vMask = Mat()
        val sMask = Mat()
        val result = Mat()
        try {
            Imgproc.GaussianBlur(small, blurred, Size(5.0, 5.0), 0.0)
            Imgproc.cvtColor(blurred, hsv, Imgproc.COLOR_BGR2HSV)
            Core.split(hsv, channels)
            val sCh = channels[1]
            val vCh = channels[2]
            val meanV = Core.mean(vCh).`val`[0]
            if (meanV < 95.0) {
                // In dim light, CLAHE separates dim paper cleanly from dim backgrounds
                Imgproc.createCLAHE(3.0, Size(8.0, 8.0)).apply(vCh, vWork)
            } else {
                vCh.copyTo(vWork)
            }
            Imgproc.threshold(vWork, vOtsu, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
            Core.compare(vCh, Scalar(200.0), vBright, Core.CMP_GT)
            Core.bitwise_or(vOtsu, vBright, vMask)
            // Under dim warm indoor lighting, white paper has slightly higher HSV saturation
            val satLimit = if (meanV < 95.0) 110.0 else 75.0
            Core.compare(sCh, Scalar(satLimit), sMask, Core.CMP_LT)
            Core.bitwise_and(vMask, sMask, result)
            return result
        } finally {
            blurred.release()
            hsv.release()
            channels.forEach { it.release() }
            vWork.release()
            vOtsu.release()
            vBright.release()
            vMask.release()
            sMask.release()
        }
    }

    private fun collectCandidates(small: Mat, paperMask: Mat): List<Pair<MatOfPoint, Array<Point>>> {
        val h = small.rows()
        val w = small.cols()
        val gray = Mat()
        val blur = Mat()
        val k5 = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(5.0, 5.0))
        val k9 = Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(9.0, 9.0))
        val masks = ArrayList<Pair<Boolean, Mat>>(4)
        val out = ArrayList<Pair<MatOfPoint, Array<Point>>>()

        try {
            Imgproc.cvtColor(small, gray, Imgproc.COLOR_BGR2GRAY)
            Imgproc.GaussianBlur(gray, blur, Size(5.0, 5.0), 0.0)

            // A: Canny edges from median brightness
            val med = medianGray(blur)
            val edges = Mat()
            val edgesDil = Mat()
            Imgproc.Canny(blur, edges, max(10.0, 0.66 * med), min(255.0, max(30.0, 1.33 * med)))
            Imgproc.dilate(edges, edgesDil, k5, Point(-1.0, -1.0), 2)
            edges.release()
            masks.add(true to edgesDil)

            // A2: Low-contrast & dim-light edges (CLAHE + low fixed thresholds)
            val clahe = Imgproc.createCLAHE(if (med < 95.0) 4.0 else 3.0, Size(8.0, 8.0))
            val eq = Mat()
            val eqBlur = Mat()
            val edgesLo = Mat()
            val edgesLoDil = Mat()
            clahe.apply(blur, eq)
            Imgproc.GaussianBlur(eq, eqBlur, Size(7.0, 7.0), 0.0)
            Imgproc.Canny(eqBlur, edgesLo, 20.0, 60.0)
            Imgproc.dilate(edgesLo, edgesLoDil, k5, Point(-1.0, -1.0), 2)
            edgesLo.release()
            masks.add(true to edgesLoDil)

            // B: Otsu brightness mask (use CLAHE-lifted gray in dim light)
            val otsu = Mat()
            val bright = Mat()
            val brightSrc = if (med < 95.0) eqBlur else blur
            Imgproc.threshold(brightSrc, otsu, 0.0, 255.0, Imgproc.THRESH_BINARY + Imgproc.THRESH_OTSU)
            Imgproc.morphologyEx(otsu, bright, Imgproc.MORPH_CLOSE, k9, Point(-1.0, -1.0), 2)
            otsu.release()
            eq.release()
            eqBlur.release()
            masks.add(false to bright)

            // C: Paper-like mask
            val pmClose = Mat()
            val pmOpen = Mat()
            Imgproc.morphologyEx(paperMask, pmClose, Imgproc.MORPH_CLOSE, k9, Point(-1.0, -1.0), 3)
            Imgproc.morphologyEx(pmClose, pmOpen, Imgproc.MORPH_OPEN, k5, Point(-1.0, -1.0), 1)
            pmClose.release()
            masks.add(false to pmOpen)

            val minContourArea = MIN_AREA_FRACTION * w * h * 0.5
            for ((isEdgeMask, mask) in masks) {
                val contours = ArrayList<MatOfPoint>()
                val hierarchy = Mat()
                val mode = if (isEdgeMask) Imgproc.RETR_LIST else Imgproc.RETR_EXTERNAL
                Imgproc.findContours(mask, contours, hierarchy, mode, Imgproc.CHAIN_APPROX_SIMPLE)
                hierarchy.release()

                val sorted = contours.sortedByDescending { Imgproc.contourArea(it) }
                for (i in sorted.indices) {
                    val c = sorted[i]
                    if (i < 8 && Imgproc.contourArea(c) >= minContourArea) {
                        out.add(c to toQuad(c, w, h))
                    } else {
                        c.release()
                    }
                }
            }
            return out
        } finally {
            gray.release()
            blur.release()
            k5.release()
            k9.release()
            masks.forEach { it.second.release() }
        }
    }

    private fun toQuad(contour: MatOfPoint, w: Int, h: Int): Array<Point> {
        val hullIndices = MatOfInt()
        Imgproc.convexHull(contour, hullIndices)
        val cPts = contour.toArray()
        val hIdx = hullIndices.toArray()
        hullIndices.release()

        val hullPts = Array(hIdx.size) { cPts[hIdx[it]] }
        val hull2f = MatOfPoint2f(*hullPts)
        val peri = Imgproc.arcLength(hull2f, true)
        val approx = MatOfPoint2f()
        Imgproc.approxPolyDP(hull2f, approx, 0.01 * peri, true)
        val poly = approx.toArray()
        approx.release()

        val result = when {
            poly.size == 4 -> poly
            poly.size < 4 -> minAreaBoxPoints(hull2f)
            else -> {
                val n = poly.size
                val edges = (0 until n).map { i -> poly[i] to poly[(i + 1) % n] }
                    .sortedByDescending { (a, b) -> hypot(b.x - a.x, b.y - a.y) }
                    .take(4)
                val cx = poly.map { it.x }.average()
                val cy = poly.map { it.y }.average()
                val sortedEdges = edges.sortedBy { (a, b) ->
                    atan2((a.y + b.y) * 0.5 - cy, (a.x + b.x) * 0.5 - cx)
                }
                val pts = ArrayList<Point>(4)
                var valid = true
                for (i in 0 until 4) {
                    val e1 = sortedEdges[i]
                    val e2 = sortedEdges[(i + 1) % 4]
                    val p = lineIntersection(e1.first, e1.second, e2.first, e2.second)
                    if (p == null || p.x < -0.1 * w || p.x > 1.1 * w || p.y < -0.1 * h || p.y > 1.1 * h) {
                        valid = false
                        break
                    }
                    pts.add(p)
                }
                if (valid) pts.toTypedArray() else minAreaBoxPoints(hull2f)
            }
        }
        hull2f.release()
        return result
    }

    private fun minAreaBoxPoints(hull2f: MatOfPoint2f): Array<Point> {
        val rect = Imgproc.minAreaRect(hull2f)
        val pts = Array(4) { Point() }
        rect.points(pts)
        return pts
    }

    private fun scoreQuad(
        rawQuad: Array<Point>,
        contour: MatOfPoint,
        w: Int,
        h: Int,
        paperMask: Mat,
    ): Triple<Double, Float, Array<Point>> {
        val q = orderCorners(rawQuad)
        for (p in q) {
            p.x = p.x.coerceIn(0.0, (w - 1).toDouble())
            p.y = p.y.coerceIn(0.0, (h - 1).toDouble())
        }
        val quadMat = MatOfPoint(*q)
        try {
            val area = Imgproc.contourArea(quadMat)
            val frac = area / (w.toDouble() * h.toDouble())
            if (frac < MIN_AREA_FRACTION || !Imgproc.isContourConvex(quadMat)) {
                return Triple(-1.0, 0f, q)
            }
            val angles = cornerAngles(q)
            val minA = angles.min()
            val maxA = angles.max()
            if (minA < MIN_ANGLE || maxA > MAX_ANGLE) {
                return Triple(-1.0, 0f, q)
            }

            val m = 0.01 * max(w, h)
            val borderHits = listOf(
                q.minOf { it.x } < m,
                q.minOf { it.y } < m,
                q.maxOf { it.x } > w - m,
                q.maxOf { it.y } > h - m,
            ).count { it }
            if (borderHits >= 3) {
                return Triple(-1.0, 0f, q)
            }

            val pn = paperness(quadMat, paperMask)
            if (pn < MIN_PAPERNESS) {
                return Triple(-1.0, 0f, q)
            }

            val fill = min(Imgproc.contourArea(contour) / max(area, 1.0), 1.0)
            val score = frac * fill * fill * pn * pn

            // Calibrated 0..1 confidence: combines fill quality, paperness, and angle regularity
            val anglePenalty = (angles.maxOf { abs(it - 90.0) } / 45.0).coerceIn(0.0, 1.0)
            val confidence = (0.45 * fill + 0.40 * pn + 0.15 * (1.0 - anglePenalty)).toFloat()
            return Triple(score, confidence, q)
        } finally {
            quadMat.release()
        }
    }

    private fun paperness(quadMat: MatOfPoint, paperMask: Mat): Double {
        val mask = Mat.zeros(paperMask.size(), CvType.CV_8UC1)
        val maskedPaper = Mat()
        try {
            Imgproc.fillConvexPoly(mask, quadMat, Scalar(255.0))
            val totalInside = Core.countNonZero(mask)
            if (totalInside == 0) return 0.0
            Core.bitwise_and(paperMask, mask, maskedPaper)
            return Core.countNonZero(maskedPaper).toDouble() / totalInside.toDouble()
        } finally {
            mask.release()
            maskedPaper.release()
        }
    }

    private fun orderCorners(pts: Array<Point>): Array<Point> {
        val tl = pts.minBy { it.x + it.y }
        val br = pts.maxBy { it.x + it.y }
        val tr = pts.minBy { it.y - it.x }
        val bl = pts.maxBy { it.y - it.x }
        return arrayOf(tl.clone(), tr.clone(), br.clone(), bl.clone())
    }

    private fun cornerAngles(q: Array<Point>): DoubleArray {
        val out = DoubleArray(4)
        for (i in 0 until 4) {
            val p0 = q[(i + 3) % 4]
            val p1 = q[i]
            val p2 = q[(i + 1) % 4]
            val v1x = p0.x - p1.x
            val v1y = p0.y - p1.y
            val v2x = p2.x - p1.x
            val v2y = p2.y - p1.y
            val dot = v1x * v2x + v1y * v2y
            val denom = hypot(v1x, v1y) * hypot(v2x, v2y) + 1e-6
            out[i] = Math.toDegrees(acos((dot / denom).coerceIn(-1.0, 1.0)))
        }
        return out
    }

    private fun lineIntersection(p1: Point, p2: Point, p3: Point, p4: Point): Point? {
        val den = (p1.x - p2.x) * (p3.y - p4.y) - (p1.y - p2.y) * (p3.x - p4.x)
        if (abs(den) < 1e-6) return null
        val a = p1.x * p2.y - p1.y * p2.x
        val b = p3.x * p4.y - p3.y * p4.x
        return Point(
            (a * (p3.x - p4.x) - (p1.x - p2.x) * b) / den,
            (a * (p3.y - p4.y) - (p1.y - p2.y) * b) / den,
        )
    }

    private fun medianGray(gray: Mat): Double {
        val hist = IntArray(256)
        val total = gray.rows() * gray.cols()
        val buf = ByteArray(total)
        gray.get(0, 0, buf)
        for (b in buf) hist[b.toInt() and 0xFF]++
        val half = total / 2
        var acc = 0
        for (i in 0..255) {
            acc += hist[i]
            if (acc >= half) return i.toDouble()
        }
        return 128.0
    }
}
