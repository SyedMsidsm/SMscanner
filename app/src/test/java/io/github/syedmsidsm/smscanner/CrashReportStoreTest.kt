package io.github.syedmsidsm.smscanner

import io.github.syedmsidsm.smscanner.domain.security.CrashReportStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashReportStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun formattedReportContainsOnlyTechnicalDetails() {
        val report = CrashReportStore.formatReport(
            appVersion = "0.00.0 (1)",
            deviceModel = "samsung SM-S928B",
            androidVersion = "17 (API 37)",
            throwable = IllegalStateException("Test crash"),
        )
        assertTrue(report.contains("App version: 0.00.0 (1)"))
        assertTrue(report.contains("Phone: samsung SM-S928B"))
        assertTrue(report.contains("Android: 17 (API 37)"))
        assertTrue(report.contains("IllegalStateException: Test crash"))
        assertFalse(report.contains("Passport"))
    }

    @Test
    fun saveReadAndClearReportLifecycle() {
        val store = CrashReportStore(tempFolder.root)
        assertNull(store.readPendingReport())
        store.saveReport("sample crash")
        assertTrue(store.readPendingReport() == "sample crash")
        store.clearPendingReport()
        assertNull(store.readPendingReport())
    }
}
