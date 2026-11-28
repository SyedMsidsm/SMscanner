package io.github.syedmsidsm.smscanner.domain.scan

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.net.Uri

/**
 * Flavor-agnostic bridge to Google ML Kit Document Scanner (SPEC 5.4, D8).
 * GitHub flavor implements it with Play Services; F-Droid flavor is a no-op with zero Google dependencies.
 */
interface GoogleScanner {
    val isAvailable: Boolean
    fun buildStartIntentSender(
        activity: Activity,
        onReady: (IntentSender) -> Unit,
        onError: (Throwable) -> Unit,
    )
    fun extractPageUris(resultCode: Int, data: Intent?): List<Uri>
}
