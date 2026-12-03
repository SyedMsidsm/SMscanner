package io.github.syedmsidsm.smscanner.domain.drive

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * GitHub-flavor implementation of [DriveCopy] (SPEC Block 26, S10).
 * Uses Google Identity Services (`AuthorizationClient`) requesting ONLY `drive.file` scope.
 * Never persists OAuth tokens; Google Play services manages sign-in state.
 */
class FlavorDriveCopy(context: Context) : DriveCopy {

    private val appContext = context.applicationContext
    private val restClient = DriveRestClient()

    override val isSupported: Boolean = true

    private fun buildAuthRequest(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DriveCopy.DRIVE_FILE_SCOPE)))
            .build()

    override suspend fun authorizeInteractive(): DriveAuthOutcome = withContext(Dispatchers.IO) {
        try {
            val client = Identity.getAuthorizationClient(appContext)
            val result = client.authorize(buildAuthRequest()).awaitTask()
            if (result.hasResolution()) {
                val pi = result.pendingIntent
                    ?: return@withContext DriveAuthOutcome.Failed("Google Sign-In could not open.")
                return@withContext DriveAuthOutcome.NeedsUserConsent(pi.intentSender)
            }
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                return@withContext DriveAuthOutcome.Failed("Could not get Google Drive permission.")
            }
            val email = result.toGoogleSignInAccount()?.email
                ?: runCatching { restClient.fetchUserEmail(token) }.getOrNull()
            DriveAuthOutcome.Authorized(accountEmail = email)
        } catch (t: Throwable) {
            DriveAuthOutcome.Failed(t.message ?: "Google Sign-In failed.")
        }
    }

    override suspend fun parseConsentResult(resultCode: Int, data: Intent?): DriveAuthOutcome = withContext(Dispatchers.IO) {
        if (resultCode != Activity.RESULT_OK || data == null) {
            return@withContext DriveAuthOutcome.Cancelled
        }
        try {
            val client = Identity.getAuthorizationClient(appContext)
            val result = client.getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (token.isNullOrBlank()) {
                return@withContext DriveAuthOutcome.Failed("Google Drive permission was not granted.")
            }
            val email = result.toGoogleSignInAccount()?.email
                ?: runCatching { restClient.fetchUserEmail(token) }.getOrNull()
            DriveAuthOutcome.Authorized(accountEmail = email)
        } catch (t: Throwable) {
            DriveAuthOutcome.Failed(t.message ?: "Could not complete Google Sign-In.")
        }
    }

    override suspend fun uploadBackupFile(
        localFile: File,
        fileName: String,
        keepLast: Int,
        sessionStateFile: File?,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit,
    ): DriveUploadOutcome = withContext(Dispatchers.IO) {
        val token = getSilentAccessToken() ?: return@withContext DriveUploadOutcome.NeedsSignIn
        try {
            val folderId = restClient.findOrCreateFolder(token, DriveCopy.SMSCANNER_FOLDER_NAME)
            val uploaded = restClient.uploadResumable(
                accessToken = token,
                folderId = folderId,
                localFile = localFile,
                fileName = fileName,
                sessionStateFile = sessionStateFile,
                onProgress = onProgress,
            )
            runCatching { restClient.pruneOldBackups(token, folderId, keepLast) }
            DriveUploadOutcome.Uploaded(
                remoteFileId = uploaded.fileId,
                remoteFileName = uploaded.fileName,
                bytesUploaded = uploaded.totalBytes,
            )
        } catch (_: DriveUnauthorizedException) {
            DriveUploadOutcome.NeedsSignIn
        } catch (e: DriveNonRetryableException) {
            DriveUploadOutcome.Failed(e.message ?: "Google Drive upload failed.", retryable = false)
        } catch (e: IOException) {
            DriveUploadOutcome.Failed(e.message ?: "Network error during Google Drive upload.", retryable = true)
        } catch (t: Throwable) {
            DriveUploadOutcome.Failed(t.message ?: "Google Drive upload failed.", retryable = false)
        }
    }

    override suspend fun revokeAccess(): Boolean = withContext(Dispatchers.IO) {
        var revoked = false
        val token = getSilentAccessToken()
        if (!token.isNullOrBlank()) {
            // Revoke the OAuth grant server-side at Google so third-party access is removed immediately (S10)
            if (restClient.revokeTokenBestEffort(token)) revoked = true
            // Clear the cached token inside Google Play services on this phone
            runCatching { GoogleAuthUtil.clearToken(appContext, token) }
        }
        runCatching {
            Identity.getSignInClient(appContext).signOut().awaitTask()
            revoked = true
        }
        revoked
    }

    private suspend fun getSilentAccessToken(): String? = runCatching {
        val client = Identity.getAuthorizationClient(appContext)
        val res = client.authorize(buildAuthRequest()).awaitTask()
        if (res.hasResolution()) null else res.accessToken?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitTask(): T =
    suspendCancellableCoroutine { cont ->
        addOnSuccessListener { value ->
            if (cont.isActive) cont.resume(value)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            cont.cancel()
        }
    }
