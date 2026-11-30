package io.github.syedmsidsm.smscanner.domain.translate

import android.content.Context

/**
 * F-Droid flavor stub: zero Google/ML Kit dependencies; Translate tile and Settings section stay hidden (SPEC 5.4).
 */
@Suppress("UNUSED_PARAMETER")
class FlavorTranslator(appContext: Context) : DocumentTranslator {
    override val isAvailable: Boolean = false
    override suspend fun downloadedLanguages(): Set<TranslateLang> = emptySet()
    override suspend fun downloadLanguage(lang: TranslateLang, wifiOnly: Boolean): Result<Unit> =
        Result.failure(UnsupportedOperationException("Translate is not available in the F-Droid build"))
    override suspend fun removeLanguage(lang: TranslateLang): Result<Unit> =
        Result.failure(UnsupportedOperationException("Translate is not available in the F-Droid build"))
    override suspend fun translateText(text: String, source: TranslateLang, target: TranslateLang): Result<String> =
        Result.failure(UnsupportedOperationException("Translate is not available in the F-Droid build"))
}
