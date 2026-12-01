package io.github.syedmsidsm.smscanner

import android.app.Application
import android.webkit.WebView
import androidx.camera.lifecycle.ProcessCameraProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.work.TrashPurgeWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SMscannerApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Allow multi-page WebView-to-PDF rendering without viewport clipping (Block 21)
        runCatching { WebView.enableSlowWholeDocumentDraw() }
        PDFBoxResourceLoader.init(applicationContext)
        container = AppContainer(this)
        container.crashReportStore.installUncaughtExceptionHandler()
        // Clear scratch/share cache directories on start-up (SPEC 7.1)
        cacheDir.resolve("tmp").deleteRecursively()
        cacheDir.resolve("share").deleteRecursively()
        cacheDir.resolve("viewer_tmp").deleteRecursively()
        // Schedule daily 30-day recycle-bin cleanup (SPEC Block 7 step 6)
        TrashPurgeWorker.scheduleDaily(this)
        // Pre-warm CameraX & DocAligner ONNX in the background so opening the scanner is near-instant
        ProcessCameraProvider.getInstance(this)
        appScope.launch {
            runCatching { container.edgeFinder.warmUp() }
        }
    }
}
