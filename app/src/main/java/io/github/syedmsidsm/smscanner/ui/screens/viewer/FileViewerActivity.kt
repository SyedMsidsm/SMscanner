package io.github.syedmsidsm.smscanner.ui.screens.viewer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import io.github.syedmsidsm.smscanner.MainActivity
import io.github.syedmsidsm.smscanner.SMscannerApp
import io.github.syedmsidsm.smscanner.data.settings.AppTheme
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme

/**
 * Dedicated exported read-only Activity for "Open with" (ACTION_VIEW) and Share-to
 * (ACTION_SEND / ACTION_SEND_MULTIPLE) for PDFs and images (SPEC Block 16, S5, S14).
 */
class FileViewerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)

        val uris = extractUris(intent)
        val sourceApp = resolveReferrerLabel()
        val container = (application as SMscannerApp).container

        setContent {
            HoloTheme(appTheme = AppTheme.DARK) {
                FileViewerScreen(
                    uris = uris,
                    sourceAppLabel = sourceApp,
                    container = container,
                    onBack = { finish() },
                    onOpenInDocs = { docId ->
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            putExtra(MainActivity.EXTRA_OPEN_DOCUMENT_ID, docId)
                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(openIntent)
                        finish()
                    },
                )
            }
        }
    }

    private fun extractUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val result = LinkedHashSet<Uri>()
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                intent.data?.let { result.add(it) }
                intent.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) {
                        clip.getItemAt(i).uri?.let { result.add(it) }
                    }
                }
            }
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.let { result.add(it) }
                intent.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) {
                        clip.getItemAt(i).uri?.let { result.add(it) }
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.forEach { result.add(it) }
                intent.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) {
                        clip.getItemAt(i).uri?.let { result.add(it) }
                    }
                }
            }
        }
        return result.toList()
    }

    private fun resolveReferrerLabel(): String? {
        val refPkg = referrer?.host?.takeIf { it.isNotBlank() && it != packageName } ?: return null
        return runCatching {
            val info = packageManager.getApplicationInfo(refPkg, 0)
            packageManager.getApplicationLabel(info).toString().takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
