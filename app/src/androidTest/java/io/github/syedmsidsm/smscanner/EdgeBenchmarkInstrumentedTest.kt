package io.github.syedmsidsm.smscanner

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
        val finder = OpenCvEdgeFinder()

        val jsonText = assets.open("edges/expected.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonText)
        val csvLines = mutableListOf("scene,pass,avg_err_pct,max_err_pct,confidence,unsure,still_ms,live_ms")

        var passed = 0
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
            val stillRes = finder.findEdges(bmp, workLongSide = 1000)
            val liveRes = finder.findEdges(bmp, workLongSide = 480)
            val score = EdgeMetrics.score(expected, stillRes.quad, bmp.width, bmp.height, thresholdPct = 2.0)
            bmp.recycle()

            if (score.passed) passed++
            val line = String.format(
                java.util.Locale.US,
                "%s,%s,%.2f,%.2f,%.2f,%s,%d,%d",
                key,
                if (score.passed) "PASS" else "FAIL",
                score.avgCornerErrorPct,
                score.maxCornerErrorPct,
                stillRes.confidence,
                stillRes.isUnsure,
                stillRes.elapsedMs,
                liveRes.elapsedMs,
            )
            csvLines.add(line)
        }

        val outFile = File(targetContext.getExternalFilesDir(null), "edge-benchmark.csv")
        outFile.writeText(csvLines.joinToString("\n"))
        for (line in csvLines) {
            android.util.Log.i("SMscannerEdgeBench", line)
        }
        assertTrue("Expected all 7 golden scenes to pass, got $passed/$total:\n${csvLines.joinToString("\n")}", passed == total)
    }
}
