package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ScanSessionStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sessionSurvivesRestartWithAllThreePagesAndCanBeDiscarded() {
        val store = ScanSessionStore(tempFolder.root)
        assertNull(store.findUnfinishedSession())

        var session = store.createNewSession(nowMs = 1000L)
        repeat(3) { idx ->
            val (pageId, file) = store.newPageFile(session.sessionId)
            file.writeBytes(byteArrayOf(1, 2, 3, idx.toByte()))
            session = store.addPage(
                session,
                ScanSessionPage(id = pageId, fileName = file.name, capturedAt = 1000L + idx),
            )
        }

        // Simulate fresh app restart reading from disk
        val reloaded = ScanSessionStore(tempFolder.root).findUnfinishedSession()
        assertNotNull(reloaded)
        assertEquals(3, reloaded!!.pages.size)

        store.discardSession(reloaded.sessionId)
        assertNull(store.findUnfinishedSession())
    }
}
