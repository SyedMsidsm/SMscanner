package io.github.syedmsidsm.smscanner.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAll(): List<TagEntity>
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
