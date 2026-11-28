package io.github.syedmsidsm.smscanner.domain.security

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Android framework BiometricPrompt helper using BIOMETRIC_STRONG (API 28+, SPEC S8).
 * Zero external libraries; works cleanly on both GitHub and F-Droid builds.
 */
object BiometricHelper {

    fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val bm = context.getSystemService(BiometricManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
                BiometricManager.BIOMETRIC_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        }
    }

    fun authenticate(
        context: Context,
        title: String,
        subtitle: String?,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onFallbackOrCancel: () -> Unit,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !isAvailable(context)) {
            onFallbackOrCancel()
            return
        }
        val executor = ContextCompat.getMainExecutor(context)
        val builder = BiometricPrompt.Builder(context)
            .setTitle(title)
            .setNegativeButton(negativeButtonText, executor) { _, _ -> onFallbackOrCancel() }
        if (!subtitle.isNullOrBlank()) {
            builder.setSubtitle(subtitle)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        }
        val prompt = builder.build()
        val cancelSignal = CancellationSignal()
        prompt.authenticate(
            cancelSignal,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    onFallbackOrCancel()
                }
            },
        )
    }
}
