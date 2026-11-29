package io.github.syedmsidsm.smscanner.domain.screenshot

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import java.util.Locale

data class ScreenshotCandidate(
    val id: Long,
    val uri: Uri,
    val takenAtMs: Long,
)

enum class PhotoAccessLevel { NONE, SELECTED_ONLY, FULL }

/**
 * Finds the single newest screenshot from MediaStore taken within the last 10 minutes
 * that hasn't been dismissed or already scanned (SPEC Block 13).
 * Nothing is copied or read beyond thumbnail/metadata until the user taps the card.
 */
object ScreenshotFinder {

    const val MAX_AGE_MS: Long = 10L * 60L * 1000L
    private const val FUTURE_SKEW_MS: Long = 60L * 1000L
    const val MAX_DISMISSED_IDS: Int = 50

    fun requiredPhotoPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
        )
        else -> arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
        )
    }

    fun photoAccessLevel(context: Context): PhotoAccessLevel = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
            val full = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
                PackageManager.PERMISSION_GRANTED
            val partial = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) ==
                PackageManager.PERMISSION_GRANTED
            when {
                full -> PhotoAccessLevel.FULL
                partial -> PhotoAccessLevel.SELECTED_ONLY
                else -> PhotoAccessLevel.NONE
            }
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                PhotoAccessLevel.FULL
            } else {
                PhotoAccessLevel.NONE
            }
        }
        else -> {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                PhotoAccessLevel.FULL
            } else {
                PhotoAccessLevel.NONE
            }
        }
    }

    fun isEligibleScreenshot(
        relativePath: String?,
        displayName: String?,
        takenAtMs: Long,
        nowMs: Long,
        id: Long,
        dismissedIds: Collection<Long>,
    ): Boolean {
        if (id in dismissedIds) return false
        val ageMs = nowMs - takenAtMs
        if (ageMs < -FUTURE_SKEW_MS || ageMs > MAX_AGE_MS) return false
        val pathLower = relativePath.orEmpty().lowercase(Locale.ROOT)
        val nameLower = displayName.orEmpty().lowercase(Locale.ROOT)
        return pathLower.contains("screenshots") || nameLower.startsWith("screenshot")
    }

    fun appendDismissedId(existing: List<Long>, newId: Long): List<Long> {
        val updated = existing.filter { it != newId } + newId
        return if (updated.size > MAX_DISMISSED_IDS) {
            updated.takeLast(MAX_DISMISSED_IDS)
        } else {
            updated
        }
    }

    fun findNewestScreenshot(
        context: Context,
        dismissedIds: Collection<Long>,
        nowMs: Long = System.currentTimeMillis(),
    ): ScreenshotCandidate? {
        if (photoAccessLevel(context) == PhotoAccessLevel.NONE) return null

        val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.DATA
        }
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            pathCol,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_TAKEN,
        )
        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        return runCatching {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val pathIdx = cursor.getColumnIndex(pathCol)
                val nameIdx = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                val addedIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_ADDED)
                val takenIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)

                var checked = 0
                while (cursor.moveToNext() && checked < 25) {
                    checked++
                    val id = cursor.getLong(idIdx)
                    val path = if (pathIdx >= 0) cursor.getString(pathIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val addedSec = if (addedIdx >= 0) cursor.getLong(addedIdx) else 0L
                    val takenMs = if (takenIdx >= 0) cursor.getLong(takenIdx) else 0L
                    val timestampMs = when {
                        addedSec > 0L -> addedSec * 1000L
                        takenMs > 0L -> takenMs
                        else -> 0L
                    }
                    if (isEligibleScreenshot(path, name, timestampMs, nowMs, id, dismissedIds)) {
                        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                        return@use ScreenshotCandidate(id = id, uri = uri, takenAtMs = timestampMs)
                    }
                }
                null
            }
        }.getOrNull()
    }

    fun loadThumbnail(context: Context, uri: Uri, maxPx: Int = 360): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                return context.contentResolver.loadThumbnail(uri, Size(maxPx, maxPx), null)
            }
        }
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (bounds.outWidth / sample > maxPx * 2 || bounds.outHeight / sample > maxPx * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull()
    }
}
