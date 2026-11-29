package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.editor.SignatureStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class Block15SignTest {

    @Test
    fun computeBoundsHandlesEmptyAndMultiStrokeInput() {
        assertNull(SignatureStore.computeBounds(emptyList()))
        assertNull(SignatureStore.computeBounds(listOf(emptyList())))

        val b = SignatureStore.computeBounds(
            listOf(
                listOf(10f to 20f, 50f to 80f),
                listOf(5f to 40f, 120f to 15f),
            ),
        )
        assertNotNull(b)
        assertEquals(5f, b!!.minX, 1e-4f)
        assertEquals(15f, b.minY, 1e-4f)
        assertEquals(120f, b.maxX, 1e-4f)
        assertEquals(80f, b.maxY, 1e-4f)
    }

    @Test
    fun savedSignaturesCapAtFiveKeepingNewest() {
        val tmpDir = Files.createTempDirectory("sig_store_test").toFile()
        try {
            val savedDir = SignatureStore.savedDir(tmpDir)
            for (i in 1..7) {
                val f = File(savedDir, "sig_$i.png")
                f.writeBytes(byteArrayOf(i.toByte()))
                f.setLastModified(1_700_000_000_000L + i * 1_000L)
            }
            SignatureStore.enforceCap(tmpDir)
            val remaining = SignatureStore.listSaved(tmpDir)
            assertEquals(SignatureStore.MAX_SAVED_SIGNATURES, remaining.size)
            assertEquals("sig_7.png", remaining.first().name)
            assertEquals("sig_3.png", remaining.last().name)
            assertTrue(File(savedDir, "sig_1.png").exists().not())
            assertTrue(File(savedDir, "sig_2.png").exists().not())
        } finally {
            tmpDir.deleteRecursively()
        }
    }
}
