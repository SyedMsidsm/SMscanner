package io.github.syedmsidsm.smscanner.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "documents",
    indices = [
        Index(value = ["searchRowId"], unique = true),
        Index(value = ["deletedAt"]),
        Index(value = ["updatedAt"]),
        Index(value = ["name"]),
    ],
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val searchRowId: Long,
    val name: String,
    val kind: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pageCount: Int,
    val coverPageId: String?,
    val pageSize: String,
    val locked: Int = 0,
    val deletedAt: Long? = null,
    val pdfBuiltAt: Long? = null,
    val mirrorUri: String? = null,
    val sourceName: String? = null,
)

@Entity(
    tableName = "pages",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["documentId"]),
        Index(value = ["position"]),
    ],
)
data class PageEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val position: Int,
    val sourcePath: String,
    val originalPath: String? = null,
    val renderedPath: String,
    val thumbPath: String,
    val widthPx: Int,
    val heightPx: Int,
    val cropQuad: String? = null,
    val rotation: Int = 0,
    val filter: String = "MAGIC_COLOR",
    val brightness: Int = 0,
    val contrast: Int = 0,
    val marks: String = "[]",
    val ocrText: String? = null,
    val ocrLangs: String? = null,
    val ocrStatus: String = "NONE",
    val ocrWordsPath: String? = null,
    val createdAt: Long,
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)],
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val createdAt: Long,
)

@Entity(
    tableName = "document_tags",
    primaryKeys = ["documentId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["tagId"])],
)
data class DocumentTagCrossRef(
    val documentId: String,
    val tagId: Long,
)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "document_search")
data class DocumentSearchFts(
    val name: String,
    val body: String,
)

@Entity(tableName = "qr_history")
data class QrHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawValue: String,
    val format: String,
    val valueType: String,
    val source: String,
    val scannedAt: Long,
)

@Entity(tableName = "signatures")
data class SignatureEntity(
    @PrimaryKey val id: String,
    val path: String,
    val createdAt: Long,
)

@Entity(tableName = "workflows")
data class WorkflowEntity(
    @PrimaryKey val id: String,
    val name: String,
    val stepsJson: String,
    val builtIn: Int,
    val sortOrder: Int,
    val createdAt: Long,
)
