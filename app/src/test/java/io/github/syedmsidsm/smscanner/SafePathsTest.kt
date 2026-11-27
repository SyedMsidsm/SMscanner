package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.data.files.SafePaths
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.UUID

class SafePathsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun validUuidV4Accepted() {
        val id = UUID.randomUUID().toString().lowercase()
        assertTrue(SafePaths.isValidUuidV4(id))
        assertEquals(id, SafePaths.requireUuidV4(id))
    }

    @Test
    fun hostileIdsRejected() {
        val badIds = listOf("", "..", "../x", "a/b", "a".repeat(300), "00000000-0000-1000-8000-000000000000")
        for (bad in badIds) {
            assertFalse("Expected $bad to be rejected", SafePaths.isValidUuidV4(bad))
        }
    }

    @Test(expected = SecurityException::class)
    fun pathTraversalRejected() {
        SafePaths.child(tempFolder.root, "docs", "..", "secret.txt")
    }

    @Test
    fun safeChildResolvesInsideBase() {
        val child = SafePaths.child(tempFolder.root, "docs", "page.jpg")
        assertTrue(child.canonicalPath.startsWith(tempFolder.root.canonicalPath))
    }
}
