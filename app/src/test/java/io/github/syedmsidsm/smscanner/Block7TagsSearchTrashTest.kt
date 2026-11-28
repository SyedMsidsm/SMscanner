package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.work.TrashPurgeWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Block7TagsSearchTrashTest {

    @Test
    fun fts_prefix_query_strips_special_chars_and_appends_wildcard() {
        assertEquals("invoice* 2026*", DocumentRepository.buildFtsPrefixQuery("invoice 2026"))
        assertEquals("bill*", DocumentRepository.buildFtsPrefixQuery("  \"bill\"-()  "))
        assertNull(DocumentRepository.buildFtsPrefixQuery("   ---   "))
        assertNull(DocumentRepository.buildFtsPrefixQuery(""))
    }

    @Test
    fun trash_retention_is_30_days() {
        assertEquals(30L, TrashPurgeWorker.RETENTION_DAYS)
        assertEquals(30L * 24L * 60L * 60L * 1000L, TrashPurgeWorker.RETENTION_MS)
    }
}
