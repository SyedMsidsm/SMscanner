package io.github.syedmsidsm.smscanner.domain.scan

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri

/**
 * F-Droid no-op implementation: zero Google dependencies (SPEC 5.4).
 */
class FlavorGoogleScanner : GoogleScanner {
    override val isAvailable: Boolean = false
    override fun buildStartIntentSender(
        activity: Activity,
        onReady: (IntentSender) -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        onError(UnsupportedOperationException("Google scanner is not included in the F-Droid build"))
    }
    override fun extractPageUris(resultCode: Int, data: Intent?): List<Uri> = emptyList()
}
