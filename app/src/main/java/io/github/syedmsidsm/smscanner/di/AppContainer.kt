package io.github.syedmsidsm.smscanner.di

import android.content.Context
import io.github.syedmsidsm.smscanner.data.db.SMscannerDatabase
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.scan.FlavorGoogleScanner
import io.github.syedmsidsm.smscanner.domain.scan.GoogleScanner
import io.github.syedmsidsm.smscanner.domain.security.CrashReportStore

/**
 * Manual dependency container created once in SMscannerApp.onCreate() (SPEC 5.1).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: SMscannerDatabase by lazy { SMscannerDatabase.build(appContext) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val crashReportStore: CrashReportStore by lazy { CrashReportStore(appContext.filesDir) }
    val scanSessionStore: ScanSessionStore by lazy { ScanSessionStore(appContext.filesDir) }
    val googleScanner: GoogleScanner by lazy { FlavorGoogleScanner() }
}
