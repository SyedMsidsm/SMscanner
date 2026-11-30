package io.github.syedmsidsm.smscanner.domain.translate

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * GitHub-flavor on-device translator backed by Google ML Kit Translate (SPEC 5.4, Block 20).
 * Downloads each language model (~30 MB) once on-device; after that, translation runs 100% offline.
 */
class FlavorTranslator(private val appContext: Context) : DocumentTranslator {

    override val isAvailable: Boolean = true

    private val modelManager: RemoteModelManager
        get() = RemoteModelManager.getInstance()

    override suspend fun downloadedLanguages(): Set<TranslateLang> = runCatching {
        val models = modelManager.getDownloadedModels(TranslateRemoteModel::class.java).awaitResult()
        models.mapNotNull { model ->
            TranslateLang.entries.firstOrNull { it.toMlKitCode() == model.language }
        }.toSet()
    }.getOrDefault(emptySet())

    override suspend fun downloadLanguage(lang: TranslateLang, wifiOnly: Boolean): Result<Unit> = runCatching {
        // Fail fast if Wi-Fi-only is enabled but the phone is currently on metered/mobile data
        if (wifiOnly && !hasUnmeteredWifi()) {
            error("Wi-Fi required: connect to Wi-Fi or allow mobile data")
        }
        val model = TranslateRemoteModel.Builder(lang.toMlKitCode()).build()
        val alreadyDownloaded = runCatching {
            modelManager.isModelDownloaded(model).awaitResult()
        }.getOrDefault(false)
        if (alreadyDownloaded) return@runCatching Unit

        // Cancel any stale pending DownloadManager job (e.g. a previous Wi-Fi-only request)
        // so ML Kit enqueues a fresh download with the current wifiOnly / mobile-data conditions.
        runCatching { modelManager.deleteDownloadedModel(model).awaitResult() }

        val conditions = DownloadConditions.Builder().apply {
            if (wifiOnly) requireWifi()
        }.build()
        withTimeout(60_000L) {
            modelManager.download(model, conditions).awaitResult()
        }
        Unit
    }

    override suspend fun removeLanguage(lang: TranslateLang): Result<Unit> = runCatching {
        val model = TranslateRemoteModel.Builder(lang.toMlKitCode()).build()
        modelManager.deleteDownloadedModel(model).awaitResult()
        Unit
    }

    override suspend fun translateText(
        text: String,
        source: TranslateLang,
        target: TranslateLang,
    ): Result<String> = runCatching {
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(source.toMlKitCode())
            .setTargetLanguage(target.toMlKitCode())
            .build()
        val client = Translation.getClient(options)
        try {
            client.translate(text).awaitResult()
        } finally {
            client.close()
        }
    }

    private fun hasUnmeteredWifi(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun TranslateLang.toMlKitCode(): String = when (this) {
        TranslateLang.ENGLISH -> TranslateLanguage.ENGLISH
        TranslateLang.ARABIC -> TranslateLanguage.ARABIC
        TranslateLang.URDU -> TranslateLanguage.URDU
        TranslateLang.KANNADA -> TranslateLanguage.KANNADA
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { e ->
            if (cont.isActive) cont.resumeWithException(e)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
}
