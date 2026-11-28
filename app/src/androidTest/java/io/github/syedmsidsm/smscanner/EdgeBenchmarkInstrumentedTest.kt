package io.github.syedmsidsm.smscanner

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.syedmsidsm.smscanner.domain.scan.DocAlignerEdgeFinder
import io.github.syedmsidsm.smscanner.domain.scan.EdgeMetrics
import io.github.syedmsidsm.smscanner.domain.scan.Quad
import io.github.syedmsidsm.smscanner.domain.scan.QuadPoint
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EdgeBenchmarkInstrumentedTest {

    private fun darken(src: Bitmap, factor: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint().apply {
            colorFilter = ColorMatrixColorFilter(
                ColorMatrix(
                    floatArrayOf(
                        factor, 0f, 0f, 0f, 0f,
                        0f, factor, 0f, 0f, 0f,
                        0f, 0f, factor, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
        c.drawBitmap(src, 0f, 0f, p)
        return out
    }

    @Test
    fun benchmarkHybridDetectorNormalAndDimLight() {
        val testContext = InstrumentationRegistry.getInstrumentation().context
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val assets = testContext.assets
        val finder = DocAlignerEdgeFinder(targetContext)
        finder.warmUp()

        val jsonText = assets.open("edges/expected.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonText)

        var normalPassed = 0
        var dimPassed = 0
        var total = 0
        val keys = root.keys().asSequence().toList().sorted()

        for (key in keys) {
            total++
            val obj = root.getJSONObject(key)
            val expected: Quad? = if (obj.isNull("expected")) {
                null
            } else {
                val arr = obj.getJSONArray("expected")
                Quad(
                    tl = QuadPoint(arr.getJSONArray(0).getDouble(0).toFloat(), arr.getJSONArray(0).getDouble(1).toFloat()),
                    tr = QuadPoint(arr.getJSONArray(1).getDouble(0).toFloat(), arr.getJSONArray(1).getDouble(1).toFloat()),
                    br = QuadPoint(arr.getJSONArray(2).getDouble(0).toFloat(), arr.getJSONArray(2).getDouble(1).toFloat()),
                    bl = QuadPoint(arr.getJSONArray(3).getDouble(0).toFloat(), arr.getJSONArray(3).getDouble(1).toFloat()),
                )
            }

            val bmp = assets.open("edges/$key.jpg").use { BitmapFactory.decodeStream(it) }
            val normalRes = finder.findEdges(bmp)
            val normalScore = EdgeMetrics.score(expected, normalRes.quad, bmp.width, bmp.height, thresholdPct = 2.0)
            if (normalScore.passed) normalPassed++

            val dimBmp = darken(bmp, 0.35f)
            val dimRes = finder.findEdges(dimBmp)
            val dimScore = EdgeMetrics.score(expected, dimRes.quad, dimBmp.width, dimBmp.height, thresholdPct = 2.5)
            if (dimScore.passed) dimPassed++

            android.util.Log.i(
                "SMscannerEdgeBench",
                String.format(
                    java.util.Locale.US,
                    "%s | normal=%s(%.2f%%,%dms) | dim35%%=%s(%.2f%%,%dms)",
                    key,
                    if (normalScore.passed) "PASS" else "FAIL",
                    normalScore.maxCornerErrorPct,
                    normalRes.elapsedMs,
                    if (dimScore.passed) "PASS" else "FAIL",
                    dimScore.maxCornerErrorPct,
                    dimRes.elapsedMs,
                ),
            )
            dimBmp.recycle()
            bmp.recycle()
        }

        android.util.Log.i("SMscannerEdgeBench", "SUMMARY: normal=$normalPassed/$total, dim35%=$dimPassed/$total")
        assertTrue("Expected 7/7 normal, got $normalPassed/$total", normalPassed == total)
        assertTrue("Expected 7/7 dim (35% brightness), got $dimPassed/$total", dimPassed == total)
    }
}
