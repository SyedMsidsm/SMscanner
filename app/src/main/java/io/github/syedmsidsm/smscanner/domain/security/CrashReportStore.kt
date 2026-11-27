package io.github.syedmsidsm.smscanner.domain.security

import android.os.Build
import io.github.syedmsidsm.smscanner.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Opt-in crash report storage (SPEC Block 0 step 11, S12).
 * Stores ONLY stack trace, device model, Android version, and app version — never document data.
 */
class CrashReportStore(private val filesDir: File) {

    private val reportFile: File get() = File(filesDir, REPORT_FILENAME)
    private val tempFile: File get() = File(filesDir, "$REPORT_FILENAME.tmp")

    fun installUncaughtExceptionHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val text = formatReport(
                    appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    throwable = throwable,
                )
                saveReport(text)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun saveReport(text: String) {
        filesDir.mkdirs()
        tempFile.writeText(text, Charsets.UTF_8)
        if (!tempFile.renameTo(reportFile)) {
            reportFile.writeText(text, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    fun readPendingReport(): String? =
        reportFile.takeIf { it.exists() && it.length() > 0L }?.readText(Charsets.UTF_8)

    fun clearPendingReport() {
        reportFile.delete()
        tempFile.delete()
    }

    companion object {
        private const val REPORT_FILENAME = "pending-crash-report.txt"
        private const val MAX_STACK_CHARS = 8_000

        fun formatReport(
            appVersion: String,
            deviceModel: String,
            androidVersion: String,
            throwable: Throwable,
        ): String {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            val trace = sw.toString().take(MAX_STACK_CHARS)
            return buildString {
                appendLine("SMscanner crash report")
                appendLine("App version: $appVersion")
                appendLine("Phone: $deviceModel")
                appendLine("Android: $androidVersion")
                appendLine()
                appendLine("Stack trace:")
                append(trace)
            }
        }
    }
}
