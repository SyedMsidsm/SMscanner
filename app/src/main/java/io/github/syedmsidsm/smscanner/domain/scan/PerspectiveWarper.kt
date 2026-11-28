package io.github.syedmsidsm.smscanner.domain.scan

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint2f
import org.opencv.core.Point
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.File

/**
 * Perspective correction (OpenCV getPerspectiveTransform + warpPerspective) keeping the original photo untouched (SPEC Block 4 steps 2 & 4).
 */
object PerspectiveWarper {

    suspend fun warpToFile(
        origFile: File,
        destFile: File,
        quad: Quad,
        maxLongSide: Int = 3508,
    ): Boolean = withContext(Dispatchers.IO) {
        if (!OpenCvEdgeFinder.ensureLoaded()) return@withContext false
        val srcBmp = BitmapFactory.decodeFile(origFile.absolutePath) ?: return@withContext false
        val srcMat = Mat()
        val dstMat = Mat()
        val srcPts = MatOfPoint2f()
        val dstPts = MatOfPoint2f()
        var transform: Mat? = null
        var outBmp: Bitmap? = null
        try {
            val sw = srcBmp.width
            val sh = srcBmp.height
            val (outW, outH) = CropGeometry.computeWarpSize(quad, sw, sh, maxLongSide)

            Utils.bitmapToMat(srcBmp, srcMat)
            srcPts.fromArray(
                Point(quad.tl.x.toDouble() * sw, quad.tl.y.toDouble() * sh),
                Point(quad.tr.x.toDouble() * sw, quad.tr.y.toDouble() * sh),
                Point(quad.br.x.toDouble() * sw, quad.br.y.toDouble() * sh),
                Point(quad.bl.x.toDouble() * sw, quad.bl.y.toDouble() * sh),
            )
            dstPts.fromArray(
                Point(0.0, 0.0),
                Point((outW - 1).toDouble(), 0.0),
                Point((outW - 1).toDouble(), (outH - 1).toDouble()),
                Point(0.0, (outH - 1).toDouble()),
            )
            transform = Imgproc.getPerspectiveTransform(srcPts, dstPts)
            Imgproc.warpPerspective(
                srcMat,
                dstMat,
                transform,
                Size(outW.toDouble(), outH.toDouble()),
                Imgproc.INTER_CUBIC,
            )

            outBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            Utils.matToBitmap(dstMat, outBmp)

            val tmp = File(destFile.parentFile, "${destFile.name}.tmp")
            tmp.outputStream().use { out ->
                outBmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (!tmp.renameTo(destFile)) {
                tmp.copyTo(destFile, overwrite = true)
                tmp.delete()
            }
            true
        } finally {
            srcBmp.recycle()
            outBmp?.recycle()
            srcMat.release()
            dstMat.release()
            srcPts.release()
            dstPts.release()
            transform?.release()
        }
    }
}
