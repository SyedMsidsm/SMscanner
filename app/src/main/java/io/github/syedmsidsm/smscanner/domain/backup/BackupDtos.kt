package io.github.syedmsidsm.smscanner.domain.backup

import kotlinx.serialization.Serializable

/**
 * Dedicated serializable DTOs for SMscanner Format v1 (`smscanner-backup`)
 * and legacy Abdul's Scanner v1 (`abdulsscanner-backup`) import (SPEC Block 10 steps 2 & 6).
 * Room entities are never serialized directly.
 */
@Serializable
data class BackupManifestDto(
    val format: String = FORMAT_SMSCANNER,
    val formatVersion: Int = CURRENT_VERSION,
    val appVersionName: String = "",
    val appVersionCode: Long = 0L,
    val createdAt: Long = 0L,
    val documentCount: Int = 0,
    val pageCount: Int = 0,
    val fileCount: Int = 0,
) {
    companion object {
        const val FORMAT_SMSCANNER = "smscanner-backup"
        const val FORMAT_OLD_ABDULS = "abdulsscanner-backup"
        const val CURRENT_VERSION = 1
    }
}

@Serializable
data class BackupDataDto(
    val documents: List<BackupDocumentDto> = emptyList(),
    val pages: List<BackupPageDto> = emptyList(),
    val tags: List<BackupTagDto> = emptyList(),
    val documentTags: List<BackupDocumentTagDto> = emptyList(),
    val qrHistory: List<BackupQrDto> = emptyList(),
    val signatures: List<BackupSignatureDto> = emptyList(),
    val workflows: List<BackupWorkflowDto> = emptyList(),
)

@Serializable
data class BackupDocumentDto(
    val id: String,
    val name: String,
    val kind: String = "DOCS",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val pageCount: Int = 0,
    val coverPageId: String? = null,
    val pageSize: String = "A4",
    val locked: Int = 0,
    val isLocked: Boolean = false,
    val deletedAt: Long? = null,
    val sourceName: String? = null,
)

@Serializable
data class BackupPageDto(
    val id: String,
    val documentId: String = "",
    val docId: String = "", // Legacy Abdul's Scanner field name
    val position: Int = 0,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val cropQuad: String? = null,
    val rotation: Int = 0,
    val filter: String = "ORIGINAL",
    val brightness: Int = 0,
    val contrast: Int = 0,
    val marks: String = "[]",
    val overlays: String? = null, // Legacy Abdul's Scanner field name
    val ocrText: String? = null,
    val ocrLangs: String? = null,
    val ocrLang: String? = null, // Legacy Abdul's Scanner field name
    val ocrStatus: String = "NONE",
    val hasOriginal: Boolean = false,
    val hasOcrWords: Boolean = false,
    val createdAt: Long = 0L,
) {
    fun resolvedDocumentId(): String = documentId.ifBlank { docId }

    fun resolvedFilter(): String = when (filter.uppercase()) {
        "NO_SHADOW", "ORIGINAL", "LIGHTEN", "MAGIC_COLOR", "GRAYSCALE", "BW", "ECO" -> filter.uppercase()
        "ENHANCED" -> "MAGIC_COLOR"
        "BLACK_WHITE" -> "BW"
        "GREYSCALE" -> "GRAYSCALE"
        else -> "ORIGINAL"
    }

    fun resolvedMarks(): String = overlays?.takeIf { marks == "[]" } ?: marks

    fun resolvedOcrLangs(): String? = ocrLangs ?: ocrLang
}

@Serializable
data class BackupTagDto(
    val id: Long,
    val name: String,
    val createdAt: Long = 0L,
)

@Serializable
data class BackupDocumentTagDto(
    val documentId: String = "",
    val docId: String = "", // Legacy Abdul's Scanner field name
    val tagId: Long,
) {
    fun resolvedDocumentId(): String = documentId.ifBlank { docId }
}

@Serializable
data class BackupQrDto(
    val id: Long = 0L,
    val rawValue: String,
    val format: String = "QR_CODE",
    val valueType: String = "TEXT",
    val source: String = "CAMERA",
    val scannedAt: Long = 0L,
    val createdAt: Long = 0L, // Legacy Abdul's Scanner field name
) {
    fun resolvedScannedAt(): Long = if (scannedAt != 0L) scannedAt else createdAt
}

@Serializable
data class BackupSignatureDto(
    val id: String,
    val createdAt: Long = 0L,
)

@Serializable
data class BackupWorkflowDto(
    val id: String,
    val name: String,
    val stepsJson: String = "[]",
    val builtIn: Int = 0,
    val sortOrder: Int = 0,
    val createdAt: Long = 0L,
)
