package io.github.syedmsidsm.smscanner.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

data class TagWithCount(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val docCount: Int,
)

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<TagEntity>

    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query(
        """
        SELECT t.id, t.name, t.createdAt,
               COUNT(d.id) AS docCount
        FROM tags t
        LEFT JOIN document_tags dt ON dt.tagId = t.id
        LEFT JOIN documents d ON d.id = dt.documentId AND d.deletedAt IS NULL
        GROUP BY t.id
        ORDER BY t.name COLLATE NOCASE ASC
        """,
    )
    fun observeAllWithCounts(): Flow<List<TagWithCount>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(tag: TagEntity): Long

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Query("UPDATE tags SET name = :newName WHERE id = :tagId")
    suspend fun rename(tagId: Long, newName: String)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteById(tagId: Long)

    @Query("SELECT * FROM document_tags")
    fun observeAllCrossRefs(): Flow<List<DocumentTagCrossRef>>

    @Query("SELECT tagId FROM document_tags WHERE documentId = :docId")
    suspend fun getTagIdsForDocument(docId: String): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCrossRef(ref: DocumentTagCrossRef)

    @Query("DELETE FROM document_tags WHERE documentId = :docId")
    suspend fun clearTagsForDocument(docId: String)
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeLiveDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun getLiveDocuments(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeletedDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE deletedAt IS NOT NULL AND deletedAt < :cutoffMs")
    suspend fun getExpiredDeletedDocuments(cutoffMs: Long): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE id = :docId LIMIT 1")
    fun observeById(docId: String): Flow<DocumentEntity?>

    @Query("SELECT * FROM documents WHERE id = :docId LIMIT 1")
    suspend fun getById(docId: String): DocumentEntity?

    @Query("SELECT COALESCE(MAX(searchRowId), 0) + 1 FROM documents")
    suspend fun nextSearchRowId(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(doc: DocumentEntity)

    @Update
    suspend fun update(doc: DocumentEntity)

    @Query("UPDATE documents SET name = :name, updatedAt = :updatedAt WHERE id = :docId")
    suspend fun rename(docId: String, name: String, updatedAt: Long)

    @Query("UPDATE documents SET pageSize = :pageSize, updatedAt = :updatedAt WHERE id = :docId")
    suspend fun updatePageSize(docId: String, pageSize: String, updatedAt: Long)

    @Query("UPDATE documents SET pdfBuiltAt = :builtAt WHERE id = :docId")
    suspend fun markPdfBuilt(docId: String, builtAt: Long)

    @Query("UPDATE documents SET mirrorUri = :uri WHERE id = :docId")
    suspend fun updateMirrorUri(docId: String, uri: String?)

    @Query("UPDATE documents SET locked = :locked, updatedAt = :updatedAt WHERE id = :docId")
    suspend fun setLocked(docId: String, locked: Int, updatedAt: Long)

    @Query("UPDATE documents SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :docId")
    suspend fun moveToRecycleBin(docId: String, deletedAt: Long)

    @Query("UPDATE documents SET deletedAt = NULL, updatedAt = :restoredAt WHERE id = :docId")
    suspend fun restoreFromRecycleBin(docId: String, restoredAt: Long)

    @Query("DELETE FROM documents WHERE id = :docId")
    suspend fun deleteForever(docId: String)

    @Query("UPDATE documents SET pageCount = :count, coverPageId = :coverPageId, updatedAt = :updatedAt WHERE id = :docId")
    suspend fun updatePageSummary(docId: String, count: Int, coverPageId: String?, updatedAt: Long)

    @Query("INSERT OR REPLACE INTO document_search (rowid, name, body) VALUES (:searchRowId, :name, :body)")
    suspend fun upsertSearchIndex(searchRowId: Long, name: String, body: String)

    @Query("DELETE FROM document_search WHERE rowid = :searchRowId")
    suspend fun deleteSearchIndex(searchRowId: Long)

    @Query(
        """
        SELECT d.* FROM documents d
        INNER JOIN document_search ON document_search.rowid = d.searchRowId
        WHERE d.deletedAt IS NULL AND d.locked = 0 AND document_search MATCH :ftsQuery
        ORDER BY d.updatedAt DESC
        """,
    )
    suspend fun searchLiveFts(ftsQuery: String): List<DocumentEntity>

    @Query(
        """
        SELECT DISTINCT d.* FROM documents d
        LEFT JOIN pages p ON p.documentId = d.id
        WHERE d.deletedAt IS NULL AND d.locked = 0
          AND (d.name LIKE '%' || :query || '%' COLLATE NOCASE
               OR p.ocrText LIKE '%' || :query || '%' COLLATE NOCASE)
        ORDER BY d.updatedAt DESC
        """,
    )
    suspend fun searchLiveLike(query: String): List<DocumentEntity>
}

@Dao
interface PageDao {
    @Query("SELECT * FROM pages WHERE documentId = :docId ORDER BY position ASC")
    fun observePages(docId: String): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages WHERE documentId = :docId ORDER BY position ASC")
    suspend fun getPages(docId: String): List<PageEntity>

    @Query("SELECT * FROM pages WHERE id = :pageId LIMIT 1")
    suspend fun getById(pageId: String): PageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(pages: List<PageEntity>)

    @Query("UPDATE pages SET position = :position WHERE id = :pageId")
    suspend fun updatePosition(pageId: String, position: Int)

    @Query("UPDATE pages SET ocrText = :text, ocrLangs = :langs, ocrStatus = :status, ocrWordsPath = :wordsPath WHERE id = :pageId")
    suspend fun updateOcr(pageId: String, text: String?, langs: String?, status: String, wordsPath: String?)

    @Query("UPDATE pages SET ocrStatus = :status WHERE documentId = :docId")
    suspend fun updateAllOcrStatus(docId: String, status: String)

    @Query("DELETE FROM pages WHERE id IN (:pageIds)")
    suspend fun deleteByIds(pageIds: List<String>)

    @Query("DELETE FROM pages WHERE documentId = :docId")
    suspend fun deleteAllForDocument(docId: String)
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM documents")
    suspend fun getAllDocuments(): List<DocumentEntity>

    @Query("SELECT * FROM pages ORDER BY documentId ASC, position ASC")
    suspend fun getAllPages(): List<PageEntity>

    @Query("SELECT * FROM tags")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM document_tags")
    suspend fun getAllDocumentTags(): List<DocumentTagCrossRef>

    @Query("SELECT * FROM qr_history")
    suspend fun getAllQrHistory(): List<QrHistoryEntity>

    @Query("SELECT * FROM signatures")
    suspend fun getAllSignatures(): List<SignatureEntity>

    @Query("SELECT * FROM workflows")
    suspend fun getAllWorkflows(): List<WorkflowEntity>

    @Query("SELECT COALESCE(MAX(updatedAt), 0) FROM documents")
    suspend fun getMaxDocumentUpdatedAt(): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQrHistory(items: List<QrHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSignatures(items: List<SignatureEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWorkflows(items: List<WorkflowEntity>)
}

@Dao
interface WorkflowDao {
    @Query("SELECT * FROM workflows ORDER BY builtIn DESC, sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<WorkflowEntity>>

    @Query("SELECT * FROM workflows ORDER BY builtIn DESC, sortOrder ASC, createdAt ASC")
    suspend fun getAll(): List<WorkflowEntity>

    @Query("SELECT * FROM workflows WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WorkflowEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(workflow: WorkflowEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(items: List<WorkflowEntity>)

    @Query("DELETE FROM workflows WHERE id = :id AND builtIn = 0")
    suspend fun deleteCustomById(id: String): Int
}

@Database(
    entities = [
        DocumentEntity::class,
        PageEntity::class,
        TagEntity::class,
        DocumentTagCrossRef::class,
        DocumentSearchFts::class,
        QrHistoryEntity::class,
        SignatureEntity::class,
        WorkflowEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class SMscannerDatabase : RoomDatabase() {
    abstract fun tagDao(): TagDao
    abstract fun documentDao(): DocumentDao
    abstract fun pageDao(): PageDao
    abstract fun backupDao(): BackupDao
    abstract fun workflowDao(): WorkflowDao

    companion object {
        private val STARTER_TAGS = listOf(
            "Receipts",
            "Bills",
            "ID Card",
            "Notes",
            "Agreements",
            "Whiteboard",
        )

        fun build(context: Context): SMscannerDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                SMscannerDatabase::class.java,
                "smscanner.db",
            )
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys=ON;")
                    }

                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        val now = System.currentTimeMillis()
                        STARTER_TAGS.forEach { name ->
                            db.execSQL(
                                "INSERT OR IGNORE INTO tags (name, createdAt) VALUES (?, ?)",
                                arrayOf<Any>(name, now),
                            )
                        }
                    }
                })
                .build()
    }
}
