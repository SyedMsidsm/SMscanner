package io.github.syedmsidsm.smscanner.ui.screens.benchmark

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.domain.ocr.BenchmarkRow
import io.github.syedmsidsm.smscanner.domain.ocr.BenchmarkRunner
import io.github.syedmsidsm.smscanner.domain.ocr.OcrEngine
import io.github.syedmsidsm.smscanner.domain.ocr.OcrModelStore
import io.github.syedmsidsm.smscanner.domain.ocr.PlatformLatinOcrProvider
import io.github.syedmsidsm.smscanner.domain.ocr.TesseractOcrEngine
import io.github.syedmsidsm.smscanner.ui.holo.HoloDoneBar
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloSectionHeader
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Debug-only OCR Benchmark screen using the Holo kit (SPEC Block 1 step 3).
 */
@Composable
fun BenchmarkScreen(
    onClose: () -> Unit,
    onExportCsv: (String) -> Unit,
) {
    val context = LocalContext.current
    val c = HoloTheme.colors
    val scope = rememberCoroutineScope()

    val inputDir = remember(context) { File(context.filesDir, "benchmark-input").apply { mkdirs() } }
    val outputCsvFile = remember(context) { File(context.filesDir, "benchmark-results.csv") }
    val modelStore = remember(context) { OcrModelStore(context) }
    val engines = remember(context) {
        buildList<OcrEngine> {
            add(
                TesseractOcrEngine(
                    id = "tess_fast",
                    displayName = "Tesseract 5 (fast)",
                    dataRoot = modelStore.tessDataRoot,
                ),
            )
            PlatformLatinOcrProvider().createOrNull()?.let { add(it) }
        }
    }

    var running by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Ready. Folder: ${inputDir.name}") }
    var rows by remember { mutableStateOf<List<BenchmarkRow>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        HoloDoneBar(onCancel = onClose, onDone = onClose)

        HoloSectionHeader(title = stringResource(R.string.benchmark_title))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BasicText(
                text = statusText,
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 14.sp,
                    color = c.secondaryText,
                ),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .background(if (running) c.switchOffThumb else c.accent)
                        .clickable(enabled = !running) {
                            running = true
                            statusText = "Starting benchmark…"
                            scope.launch {
                                modelStore.ensureModelsExtracted()
                                val result = BenchmarkRunner(engines).runFolder(inputDir) { msg ->
                                    statusText = msg
                                }
                                val csv = BenchmarkRunner.toCsv(result)
                                withContext(Dispatchers.IO) {
                                    outputCsvFile.writeText(csv, Charsets.UTF_8)
                                }
                                rows = result
                                statusText = "Done: ${result.size} runs saved to ${outputCsvFile.name}"
                                running = false
                            }
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = stringResource(R.string.benchmark_run),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 0.8.sp,
                            color = c.textOnGreen,
                        ),
                    )
                }

                if (rows.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .border(1.dp, c.accent)
                            .clickable { onExportCsv(BenchmarkRunner.toCsv(rows)) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(R.string.benchmark_export_csv),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                letterSpacing = 0.8.sp,
                                color = c.accent,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            for (r in rows) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.card)
                        .border(1.dp, c.cardBorder)
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = "${r.engineId} · ${r.pageName}",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                color = c.text,
                            ),
                        )
                        BasicText(
                            text = String.format(
                                Locale.US,
                                "CER %.1f%% · WER %.1f%% · %.2fs · %.0f MB",
                                r.cer * 100,
                                r.wer * 100,
                                r.seconds,
                                r.peakMemoryMb,
                            ),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 12.sp,
                                color = c.secondaryText,
                            ),
                        )
                    }
                }
            }
        }
    }
}
