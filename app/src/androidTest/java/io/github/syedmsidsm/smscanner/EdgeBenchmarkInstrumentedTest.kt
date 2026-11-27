package io.github.syedmsidsm.smscanner

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.syedmsidsm.smscanner.domain.scan.DocAlignerEdgeFinder
import io.github.syedmsidsm.smscanner.domain.scan.EdgeMetrics
import io.github.syedmsidsm.smscanner.domain.scan.OpenCvEdgeFinder
import io.github.syedmsidsm.smscanner.domain.scan.Quad
import io.github.syedmsidsm.smscanner.domain.scan.QuadPoint
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class EdgeBenchmarkInstrumentedTest {

    @Test
    fun benchmarkOpenCvEdgeFinderOnGoldenSet() {
        val testContext = InstrumentationRegistry.getInstrumentation().context
        val targetContext = InstrumentationRegistry.getInstrumentation().targetContext
        val assets = testContext.assets
        val openCv = OpenCvEdgeFinder()
        val docAligner = DocAlignerEdgeFinder(targetContext)

        val jsonText = assets.open("edges/expected.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonText)
        val csvLines = mutableListOf("engine,scene,pass,avg_err_pct,max_err_pct,confidence,unsure,still_ms,live_ms")

        var cvPassed = 0
        var daPassed = 0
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

            val cvStill = openCv.findEdges(bmp, workLongSide = 1000)
            val cvLive = openCv.findEdges(bmp, workLongSide = 480)
            val cvScore = EdgeMetrics.score(expected, cvStill.quad, bmp.width, bmp.height, thresholdPct = 2.0)
            if (cvScore.passed) cvPassed++
            csvLines.add(
                String.format(
                    java.util.Locale.US,
                    "OpenCV,%s,%s,%.2f,%.2f,%.2f,%s,%d,%d",
                    key,
                    if (cvScore.passed) "PASS" else "FAIL",
                    cvScore.avgCornerErrorPct,
                    cvScore.maxCornerErrorPct,
                    cvStill.confidence,
                    cvStill.isUnsure,
                    cvStill.elapsedMs,
                    cvLive.elapsedMs,
                ),
            )

            val daRes = docAligner.findEdges(bmp)
            val daScore = EdgeMetrics.score(expected, daRes.quad, bmp.width, bmp.height, thresholdPct = 2.0)
            if (daScore.passed) daPassed++
            csvLines.add(
                String.format(
                    java.util.Locale.US,
                    "DocAligner,%s,%s,%.2f,%.2f,%.2f,%s,%d,%d",
                    key,
                    if (daScore.passed) "PASS" else "FAIL",
                    daScore.avgCornerErrorPct,
                    daScore.maxCornerErrorPct,
                    daRes.confidence,
                    daRes.isUnsure,
                    daRes.elapsedMs,
                    daRes.elapsedMs,
                ),
            )

            bmp.recycle()
        }

        val outFile = File(targetContext.getExternalFilesDir(null), "edge-benchmark.csv")
        outFile.writeText(csvLines.joinToString("\n"))
        for (line in csvLines) {
            android.util.Log.i("SMscannerEdgeBench", line)
        }
        android.util.Log.i("SMscannerEdgeBench", "SUMMARY: OpenCV=$cvPassed/$total, DocAligner=$daPassed/$total")
        assertTrue("Expected OpenCV 7/7, got $cvPassed/$total", cvPassed == total)
    }
}
