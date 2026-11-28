package io.github.syedmsidsm.smscanner

import android.app.Application
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.work.TrashPurgeWorker

class SMscannerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
        container = AppContainer(this)
        container.crashReportStore.installUncaughtExceptionHandler()
        // Clear scratch/share cache directories on start-up (SPEC 7.1)
        cacheDir.resolve("tmp").deleteRecursively()
        cacheDir.resolve("share").deleteRecursively()
        // Schedule daily 30-day recycle-bin cleanup (SPEC Block 7 step 6)
        TrashPurgeWorker.scheduleDaily(this)
    }
}
