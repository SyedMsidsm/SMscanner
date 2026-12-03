package io.github.syedmsidsm.smscanner.domain.drive

import io.github.syedmsidsm.smscanner.work.AutoBackupWorker
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.min

/**
 * Minimal, R8-safe Google Drive REST API v3 client over HTTPS (SPEC Block 26 steps 2–5, S10).
 * - Enforces HTTPS-only URLs on official Google hosts in production (`requireHttps = true`).
 * - Supports 2 MB chunked resumable uploads that recover exact byte offsets after network drops (HTTP 308).
 * - Never stores OAuth access tokens on disk; session state file holds only the temporary upload URI + filename + size.
 * - Pruning deletes ONLY files matching `AutoBackupWorker.AUTO_BACKUP_NAME_REGEX`.
 */
class DriveRestClient(
    private val apiBaseUrl: String = DEFAULT_API_BASE,
    private val uploadBaseUrl: String = DEFAULT_UPLOAD_BASE,
    private val revokeUrl: String = DEFAULT_REVOKE_URL,
    private val requireHttps: Boolean = true,
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    internal data class ResumableSessionState(
        val fileName: String,
        val totalBytes: Long,
        val sessionUri: String,
    )

    data class RemoteDriveFile(
        val id: String,
        val name: String,
    )

    data class UploadResult(
        val fileId: String,
        val fileName: String,
        val totalBytes: Long,
    )

    fun validateUrl(rawUrl: String) {
        val u = URL(rawUrl)
        if (requireHttps) {
            require(u.protocol.equals("https", ignoreCase = true)) {
                "Only HTTPS connections are allowed for Google Drive (S10)."
            }
            val host = u.host.lowercase()
            require(host == "www.googleapis.com" || host == "oauth2.googleapis.com") {
                "Disallowed Google Drive host: $host"
            }
        }
    }

    /** Fetches the signed-in user's email/display name via `drive/v3/about` using only `drive.file` scope. */
    fun fetchUserEmail(accessToken: String): String? {
        val endpoint = "$apiBaseUrl/drive/v3/about?fields=user(emailAddress,displayName)"
        validateUrl(endpoint)
        val conn = openConn(endpoint, "GET", accessToken)
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val user = json.parseToJsonElement(body).jsonObject["user"]?.jsonObject ?: return null
            user["emailAddress"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: user["displayName"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        } finally {
            conn.disconnect()
        }
    }

    /** Finds or creates the app-owned "SMscanner" folder in Google Drive. */
    fun findOrCreateFolder(
        accessToken: String,
        folderName: String = DriveCopy.SMSCANNER_FOLDER_NAME,
    ): String {
        val safeName = folderName.replace("'", "")
        val q = URLEncoder.encode(
            "name = '$safeName' and mimeType = 'application/vnd.google-apps.folder' and trashed = false",
            "UTF-8",
        )
        val searchUrl = "$apiBaseUrl/drive/v3/files?q=$q&fields=files(id,name)&spaces=drive&pageSize=10"
        validateUrl(searchUrl)
        val searchConn = openConn(searchUrl, "GET", accessToken)
        try {
            val code = searchConn.responseCode
            if (code == 401 || code == 403) throwForAuthOrQuota(searchConn, code)
            if (code !in 200..299) throw IOException("Drive folder lookup failed ($code)")
            val body = searchConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val files = json.parseToJsonElement(body).jsonObject["files"]?.jsonArray
            val existingId = files?.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.content
            if (!existingId.isNullOrBlank()) return existingId
        } finally {
            searchConn.disconnect()
        }

        // Create the SMscanner folder
        val createUrl = "$apiBaseUrl/drive/v3/files?fields=id"
        validateUrl(createUrl)
        val createConn = openConn(createUrl, "POST", accessToken, contentType = "application/json; charset=UTF-8")
        try {
            val payload = """{"name":"${escapeJson(safeName)}","mimeType":"application/vnd.google-apps.folder"}"""
            createConn.doOutput = true
            createConn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = createConn.responseCode
            if (code == 401 || code == 403) throwForAuthOrQuota(createConn, code)
            if (code !in 200..299) throw IOException("Could not create SMscanner folder ($code)")
            val body = createConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.content
                ?.takeIf { it.isNotBlank() }
                ?: throw IOException("Drive did not return folder ID")
        } finally {
            createConn.disconnect()
        }
    }

    /**
     * Performs a chunked resumable upload (default 2 MB chunks; 256 KB aligned) into [folderId].
     * If [sessionStateFile] holds a matching in-progress session URI, queries the server's exact
     * byte offset via Content-Range status probe and resumes seamlessly without re-uploading finished chunks.
     */
    fun uploadResumable(
        accessToken: String,
        folderId: String,
        localFile: File,
        fileName: String,
        sessionStateFile: File? = null,
        chunkSizeBytes: Int = DEFAULT_CHUNK_BYTES,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): UploadResult {
        require(localFile.exists() && localFile.length() > 0L) { "Backup file is empty or missing." }
        val totalBytes = localFile.length()
        val alignedChunk = ((chunkSizeBytes / CHUNK_ALIGN_BYTES).coerceAtLeast(1)) * CHUNK_ALIGN_BYTES

        var sessionUri = loadSavedSessionUri(sessionStateFile, fileName, totalBytes)
        var offset = 0L

        if (sessionUri != null) {
            when (val status = queryResumableOffset(accessToken, sessionUri, totalBytes)) {
                is OffsetStatus.ResumeAt -> offset = status.nextOffset
                is OffsetStatus.AlreadyComplete -> {
                    sessionStateFile?.delete()
                    onProgress(totalBytes, totalBytes)
                    return UploadResult(status.fileId, fileName, totalBytes)
                }
                OffsetStatus.Expired -> {
                    sessionStateFile?.delete()
                    sessionUri = null
                }
            }
        }

        if (sessionUri == null) {
            sessionUri = initiateResumableSession(accessToken, folderId, fileName, totalBytes)
            saveSessionUri(sessionStateFile, ResumableSessionState(fileName, totalBytes, sessionUri))
            offset = 0L
        }

        val buffer = ByteArray(alignedChunk)
        RandomAccessFile(localFile, "r").use { raf ->
            while (offset < totalBytes) {
                raf.seek(offset)
                val remaining = totalBytes - offset
                val toRead = min(buffer.size.toLong(), remaining).toInt()
                raf.readFully(buffer, 0, toRead)
                val endByte = offset + toRead - 1L

                validateUrl(sessionUri)
                val conn = openConn(sessionUri, "PUT", accessToken, contentType = "application/octet-stream")
                try {
                    conn.setRequestProperty("Content-Range", "bytes $offset-$endByte/$totalBytes")
                    conn.setFixedLengthStreamingMode(toRead)
                    conn.doOutput = true
                    conn.outputStream.use { it.write(buffer, 0, toRead) }

                    val code = conn.responseCode
                    when {
                        code in 200..299 -> {
                            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                            val fileId = runCatching {
                                json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.content
                            }.getOrNull().orEmpty()
                            sessionStateFile?.delete()
                            onProgress(totalBytes, totalBytes)
                            return UploadResult(fileId = fileId, fileName = fileName, totalBytes = totalBytes)
                        }
                        code == 308 -> {
                            val rangeHeader = conn.getHeaderField("Range")
                            val serverNext = parseRangeNextOffset(rangeHeader)
                            offset = if (serverNext != null && serverNext > offset) serverNext else (endByte + 1L)
                            onProgress(offset.coerceAtMost(totalBytes), totalBytes)
                        }
                        code == 401 || code == 403 -> {
                            throwForAuthOrQuota(conn, code)
                        }
                        code == 404 || code == 410 -> {
                            // Session expired on server; clear saved session so next retry starts fresh
                            sessionStateFile?.delete()
                            throw IOException("Resumable session expired ($code)")
                        }
                        else -> {
                            throw IOException("Drive upload chunk failed ($code)")
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }
        }
        throw IOException("Upload ended before completion response.")
    }

    /** Lists files inside [folderId] and deletes older automatic backups beyond [keepLast]. */
    fun pruneOldBackups(
        accessToken: String,
        folderId: String,
        keepLast: Int,
    ): Int {
        if (keepLast <= 0) return 0
        val files = listFolderFiles(accessToken, folderId)
            .filter { AutoBackupWorker.AUTO_BACKUP_NAME_REGEX.matches(it.name) }
            .sortedByDescending { it.name }
        val toDelete = files.drop(keepLast)
        var deleted = 0
        for (f in toDelete) {
            val delUrl = "$apiBaseUrl/drive/v3/files/${URLEncoder.encode(f.id, "UTF-8")}"
            validateUrl(delUrl)
            val conn = openConn(delUrl, "DELETE", accessToken)
            try {
                if (conn.responseCode in 200..299 || conn.responseCode == 404) {
                    deleted++
                }
            } finally {
                conn.disconnect()
            }
        }
        return deleted
    }

    fun listFolderFiles(accessToken: String, folderId: String): List<RemoteDriveFile> {
        val safeId = folderId.replace("'", "")
        val q = URLEncoder.encode("'$safeId' in parents and trashed = false", "UTF-8")
        val url = "$apiBaseUrl/drive/v3/files?q=$q&fields=files(id,name)&pageSize=100"
        validateUrl(url)
        val conn = openConn(url, "GET", accessToken)
        return try {
            val code = conn.responseCode
            if (code == 401 || code == 403) throw DriveUnauthorizedException("Drive authorization expired ($code)")
            if (code !in 200..299) throw IOException("Could not list Drive backups ($code)")
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val arr = json.parseToJsonElement(body).jsonObject["files"]?.jsonArray ?: return emptyList()
            arr.mapNotNull { el ->
                val obj: JsonObject = el.jsonObject
                val id = obj["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                RemoteDriveFile(id, name)
            }
        } finally {
            conn.disconnect()
        }
    }

    /** Revokes an OAuth token directly with Google's OAuth2 revocation endpoint (SPEC S10). */
    fun revokeTokenBestEffort(accessToken: String): Boolean {
        if (accessToken.isBlank()) return false
        return runCatching {
            validateUrl(revokeUrl)
            val conn = (URL(revokeUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            try {
                val form = "token=${URLEncoder.encode(accessToken, "UTF-8")}"
                conn.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }
                conn.responseCode in 200..299
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)
    }

    private fun initiateResumableSession(
        accessToken: String,
        folderId: String,
        fileName: String,
        totalBytes: Long,
    ): String {
        val initUrl = "$uploadBaseUrl/upload/drive/v3/files?uploadType=resumable&fields=id,name,size"
        validateUrl(initUrl)
        val conn = openConn(initUrl, "POST", accessToken, contentType = "application/json; charset=UTF-8")
        try {
            conn.setRequestProperty("X-Upload-Content-Type", "application/octet-stream")
            conn.setRequestProperty("X-Upload-Content-Length", totalBytes.toString())
            val meta = """{"name":"${escapeJson(fileName)}","parents":["${escapeJson(folderId)}"]}"""
            conn.doOutput = true
            conn.outputStream.use { it.write(meta.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code == 401 || code == 403) throwForAuthOrQuota(conn, code)
            if (code !in 200..299) throw IOException("Could not start Drive upload ($code)")
            val location = conn.getHeaderField("Location")
                ?.takeIf { it.isNotBlank() }
                ?: throw IOException("Drive did not return resumable upload URI")
            validateUrl(location)
            return location
        } finally {
            conn.disconnect()
        }
    }

    private sealed class OffsetStatus {
        data class ResumeAt(val nextOffset: Long) : OffsetStatus()
        data class AlreadyComplete(val fileId: String) : OffsetStatus()
        data object Expired : OffsetStatus()
    }

    private fun queryResumableOffset(
        accessToken: String,
        sessionUri: String,
        totalBytes: Long,
    ): OffsetStatus {
        validateUrl(sessionUri)
        val conn = openConn(sessionUri, "PUT", accessToken)
        return try {
            conn.setRequestProperty("Content-Range", "bytes */$totalBytes")
            conn.setFixedLengthStreamingMode(0)
            conn.doOutput = true
            conn.outputStream.use {}
            val code = conn.responseCode
            when {
                code in 200..299 -> {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val id = runCatching { json.parseToJsonElement(body).jsonObject["id"]?.jsonPrimitive?.content }.getOrNull().orEmpty()
                    OffsetStatus.AlreadyComplete(id)
                }
                code == 308 -> {
                    val next = parseRangeNextOffset(conn.getHeaderField("Range")) ?: 0L
                    OffsetStatus.ResumeAt(next.coerceIn(0L, totalBytes))
                }
                code == 401 || code == 403 -> throw DriveUnauthorizedException("Drive authorization expired ($code)")
                else -> OffsetStatus.Expired
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun throwForAuthOrQuota(conn: HttpURLConnection, code: Int): Nothing {
        val errBody = runCatching {
            conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        }.getOrNull().orEmpty()
        if (code == 403) {
            if (errBody.contains("storageQuotaExceeded", ignoreCase = true)) {
                throw DriveNonRetryableException("Google Drive storage is full")
            }
            if (errBody.contains("accessNotConfigured", ignoreCase = true) ||
                errBody.contains("has not been used in project", ignoreCase = true)
            ) {
                throw DriveNonRetryableException("Google Drive API is disabled")
            }
        }
        throw DriveUnauthorizedException("Drive authorization expired ($code)")
    }

    private fun openConn(
        rawUrl: String,
        method: String,
        accessToken: String,
        contentType: String? = null,
    ): HttpURLConnection = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 20_000
        readTimeout = 45_000
        instanceFollowRedirects = false
        setRequestProperty("Authorization", "Bearer $accessToken")
        if (contentType != null) {
            setRequestProperty("Content-Type", contentType)
        }
    }

    private fun loadSavedSessionUri(file: File?, fileName: String, totalBytes: Long): String? {
        if (file == null || !file.exists()) return null
        return runCatching {
            val st = json.decodeFromString<ResumableSessionState>(file.readText(Charsets.UTF_8))
            if (st.fileName == fileName && st.totalBytes == totalBytes) {
                validateUrl(st.sessionUri)
                st.sessionUri
            } else {
                null
            }
        }.getOrNull()
    }

    private fun saveSessionUri(file: File?, state: ResumableSessionState) {
        if (file == null) return
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(ResumableSessionState.serializer(), state), Charsets.UTF_8)
        }
    }

    companion object {
        const val DEFAULT_API_BASE = "https://www.googleapis.com"
        const val DEFAULT_UPLOAD_BASE = "https://www.googleapis.com"
        const val DEFAULT_REVOKE_URL = "https://oauth2.googleapis.com/revoke"
        const val CHUNK_ALIGN_BYTES = 256 * 1024
        const val DEFAULT_CHUNK_BYTES = 2 * 1024 * 1024 // 2 MB chunks (safe even for 500 MB backups)

        internal fun parseRangeNextOffset(rangeHeader: String?): Long? {
            if (rangeHeader.isNullOrBlank()) return null
            val match = Regex("bytes=\\d+-(\\d+)").find(rangeHeader) ?: return null
            val lastByte = match.groupValues[1].toLongOrNull() ?: return null
            return lastByte + 1L
        }

        private fun escapeJson(s: String): String =
            s.replace("\\", "\\\\").replace("\"", "\\\"")
    }
}

class DriveUnauthorizedException(message: String) : IOException(message)
class DriveNonRetryableException(message: String) : IOException(message)
