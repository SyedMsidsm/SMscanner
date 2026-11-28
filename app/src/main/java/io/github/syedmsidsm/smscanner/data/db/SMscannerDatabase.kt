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

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAll(): List<TagEntity>
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeLiveDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE deletedAt IS NULL ORDER BY updatedAt DESC")
    suspend fun getLiveDocuments(): List<DocumentEntity>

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

    @Query("UPDATE documents SET deletedAt = :deletedAt, updatedAt = :deletedAt WHERE id = :docId")
    suspend fun moveToRecycleBin(docId: String, deletedAt: Long)

    @Query("UPDATE documents SET pageCount = :count, coverPageId = :coverPageId, updatedAt = :updatedAt WHERE id = :docId")
    suspend fun updatePageSummary(docId: String, count: Int, coverPageId: String?, updatedAt: Long)

    @Query("INSERT OR REPLACE INTO document_search (rowid, name, body) VALUES (:searchRowId, :name, :body)")
    suspend fun upsertSearchIndex(searchRowId: Long, name: String, body: String)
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

    @Query("DELETE FROM pages WHERE id IN (:pageIds)")
    suspend fun deleteByIds(pageIds: List<String>)

    @Query("DELETE FROM pages WHERE documentId = :docId")
    suspend fun deleteAllForDocument(docId: String)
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
