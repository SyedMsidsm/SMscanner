package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.files.DirectoryMirrorBackend
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.MirrorStore
import io.github.syedmsidsm.smscanner.data.settings.FileSizePreset
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.domain.pdf.PdfBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.UUID

class Block6StorageAndPdfTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun mirrorStore_writes_renames_and_removes_copy() {
        val mirrorDir = tempFolder.newFolder("Documents_SMscanner")
        val sourcePdf = File(tempFolder.root, "source.pdf").apply { writeText("%PDF-1.4 sample") }
        val store = MirrorStore(DirectoryMirrorBackend(mirrorDir))

        val uri1 = store.writeCopy(sourcePdf, "Invoice 01", null)
        assertNotNull(uri1)
        assertTrue(File(uri1!!).exists())
        assertEquals("Invoice 01.pdf", File(uri1).name)

        val uri2 = store.renameCopy(uri1, "Renamed Invoice")
        assertNotNull(uri2)
        assertFalse(File(uri1).exists())
        assertTrue(File(uri2!!).exists())
        assertEquals("Renamed Invoice.pdf", File(uri2).name)

        assertTrue(store.removeCopy(uri2))
        assertFalse(File(uri2).exists())
    }

    @Test
    fun fileStore_uses_safe_paths_and_sanitizes_share_names() {
        val filesDir = tempFolder.newFolder("files")
        val cacheDir = tempFolder.newFolder("cache")
        val fs = FileStore(filesDir, cacheDir)
        val docId = UUID.randomUUID().toString().lowercase()
        val pageId = UUID.randomUUID().toString().lowercase()

        val rendered = fs.resolve(fs.renderedRelPath(docId, pageId))
        rendered.writeText("jpg-bytes")
        assertTrue(rendered.exists())

        val shared = fs.copyToShareCache(rendered, "../evil:name?.jpg")
        assertTrue(shared.exists())
        assertEquals(fs.shareCacheDir.canonicalPath, shared.parentFile?.canonicalPath)
    }

    @Test
    fun pdfBuilder_page_rects_and_presets_match_expectations() {
        val a4Portrait = PdfBuilder.pageRectFor(PageSize.A4, 1000, 1414)
        assertTrue(a4Portrait.height > a4Portrait.width)

        val a4Landscape = PdfBuilder.pageRectFor(PageSize.A4, 1414, 1000)
        assertTrue(a4Landscape.width > a4Landscape.height)

        val letterPortrait = PdfBuilder.pageRectFor(PageSize.LETTER, 850, 1100)
        assertTrue(letterPortrait.height > letterPortrait.width)

        val autoSquare = PdfBuilder.pageRectFor(PageSize.AUTO, 1000, 1000)
        assertEquals(autoSquare.width, autoSquare.height, 1f)

        assertTrue(PdfBuilder.specFor(FileSizePreset.SMALL).maxSidePx < PdfBuilder.specFor(FileSizePreset.BALANCED).maxSidePx)
        assertTrue(PdfBuilder.specFor(FileSizePreset.BALANCED).maxSidePx < PdfBuilder.specFor(FileSizePreset.BEST).maxSidePx)
    }
}
