package io.github.syedmsidsm.smscanner.domain.editor

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Editable annotation layer types stored per page in `PageEntity.marks` (SPEC Block 15).
 * Source images are never altered; marks render on top in both preview and PDF/JPEG output.
 */
@Serializable
enum class MarkType {
    SIGNATURE,
    TEXT,
    DRAW,
    HIGHLIGHT,
    WATERMARK,
}

@Serializable
data class PageMark(
    val id: String = UUID.randomUUID().toString(),
    val type: MarkType,
    val x: Float = 0.25f,
    val y: Float = 0.25f,
    val width: Float = 0.35f,
    val height: Float = 0.12f,
    val rotationDeg: Float = 0f,
    val colorArgb: Long = 0xFF1A1A1AL,
    val opacity: Float = 1f,
    val content: String = "",
    val fontSizeSp: Float = 18f,
    val strokeWidthDp: Float = 3f,
    val whiteBox: Boolean = false,
    val diagonal: Boolean = true,
)

object PageMarkJson {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(marks: List<PageMark>): String = json.encodeToString(marks)

    fun decode(raw: String?): List<PageMark> {
        if (raw.isNullOrBlank() || raw.trim() == "[]") return emptyList()
        return runCatching { json.decodeFromString<List<PageMark>>(raw) }.getOrDefault(emptyList())
    }
}

object PageMarkOps {
    private const val MIN_WIDTH = 0.05f
    private const val MIN_HEIGHT = 0.03f

    fun add(marks: List<PageMark>, mark: PageMark): List<PageMark> = marks + mark

    fun move(marks: List<PageMark>, id: String, dx: Float, dy: Float): List<PageMark> =
        marks.map { m ->
            if (m.id != id) {
                m
            } else {
                val nx = (m.x + dx).coerceIn(0f, (1f - m.width).coerceAtLeast(0f))
                val ny = (m.y + dy).coerceIn(0f, (1f - m.height).coerceAtLeast(0f))
                m.copy(x = nx, y = ny)
            }
        }

    fun resize(marks: List<PageMark>, id: String, newWidth: Float, newHeight: Float): List<PageMark> =
        marks.map { m ->
            if (m.id != id) {
                m
            } else {
                val w = newWidth.coerceIn(MIN_WIDTH, (1f - m.x).coerceAtLeast(MIN_WIDTH))
                val h = newHeight.coerceIn(MIN_HEIGHT, (1f - m.y).coerceAtLeast(MIN_HEIGHT))
                m.copy(width = w, height = h)
            }
        }

    fun update(marks: List<PageMark>, id: String, transform: (PageMark) -> PageMark): List<PageMark> =
        marks.map { m -> if (m.id == id) transform(m) else m }

    fun delete(marks: List<PageMark>, id: String): List<PageMark> =
        marks.filterNot { it.id == id }
}

/**
 * Bounded immutable undo stack covering every change since opening Edit PDF (SPEC Block 15).
 */
class EditorUndoStack<T>(private val maxEntries: Int = 40) {
    private val history = ArrayDeque<T>()

    val canUndo: Boolean get() = history.isNotEmpty()
    val size: Int get() = history.size

    fun push(snapshot: T) {
        history.addLast(snapshot)
        while (history.size > maxEntries) {
            history.removeFirst()
        }
    }

    fun pop(): T? = if (history.isEmpty()) null else history.removeLast()

    fun clear() {
        history.clear()
    }
}
