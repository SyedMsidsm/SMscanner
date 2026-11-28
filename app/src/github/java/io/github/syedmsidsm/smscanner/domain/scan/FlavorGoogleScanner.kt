package io.github.syedmsidsm.smscanner.domain.scan

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

/**
 * GitHub-flavor Google ML Kit Document Scanner implementation (SPEC 5.4, D8).
 */
class FlavorGoogleScanner : GoogleScanner {

    override val isAvailable: Boolean = true

    override fun buildStartIntentSender(
        activity: Activity,
        onReady: (IntentSender) -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener(onReady)
            .addOnFailureListener(onError)
    }

    override fun extractPageUris(resultCode: Int, data: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || data == null) return emptyList()
        val result = GmsDocumentScanningResult.fromActivityResultIntent(data) ?: return emptyList()
        return result.pages.orEmpty().map { it.imageUri }
    }
}
