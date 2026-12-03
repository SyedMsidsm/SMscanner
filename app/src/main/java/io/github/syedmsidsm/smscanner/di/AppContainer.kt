package io.github.syedmsidsm.smscanner.di

import android.content.Context
import io.github.syedmsidsm.smscanner.data.db.SMscannerDatabase
import io.github.syedmsidsm.smscanner.data.files.FileStore
import io.github.syedmsidsm.smscanner.data.files.MediaStoreMirrorBackend
import io.github.syedmsidsm.smscanner.data.files.MirrorStore
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.data.repo.AddPagesUseCase
import io.github.syedmsidsm.smscanner.data.repo.DocumentRepository
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.backup.BackupManager
import io.github.syedmsidsm.smscanner.domain.drive.DriveCopy
import io.github.syedmsidsm.smscanner.domain.drive.FlavorDriveCopy
import io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator
import io.github.syedmsidsm.smscanner.domain.scan.DocAlignerEdgeFinder
import io.github.syedmsidsm.smscanner.domain.scan.FlavorGoogleScanner
import io.github.syedmsidsm.smscanner.domain.scan.GoogleScanner
import io.github.syedmsidsm.smscanner.domain.security.AppLockStore
import io.github.syedmsidsm.smscanner.domain.security.CrashReportStore
import io.github.syedmsidsm.smscanner.domain.translate.DocumentTranslator
import io.github.syedmsidsm.smscanner.domain.translate.FlavorTranslator
import io.github.syedmsidsm.smscanner.domain.update.FlavorUpdateChecker
import io.github.syedmsidsm.smscanner.domain.update.UpdateChecker

/**
 * Manual dependency container created once in SMscannerApp.onCreate() (SPEC 5.1).
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: SMscannerDatabase by lazy { SMscannerDatabase.build(appContext) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val crashReportStore: CrashReportStore by lazy { CrashReportStore(appContext.filesDir) }
    val appLockStore: AppLockStore by lazy { AppLockStore(appContext) }
    val scanSessionStore: ScanSessionStore by lazy { ScanSessionStore(appContext.filesDir) }
    val fileStore: FileStore by lazy { FileStore(appContext.filesDir, appContext.cacheDir) }
    val mirrorStore: MirrorStore by lazy { MirrorStore(MediaStoreMirrorBackend(appContext)) }
    val addPagesUseCase: AddPagesUseCase by lazy { AddPagesUseCase(database, fileStore, scanSessionStore) }
    val documentRepository: DocumentRepository by lazy {
        DocumentRepository(appContext, database, fileStore, mirrorStore, settingsRepository)
    }
    val edgeFinder: DocAlignerEdgeFinder by lazy { DocAlignerEdgeFinder(appContext) }
    val ocrCoordinator: OcrCoordinator by lazy { OcrCoordinator(appContext) }
    val backupManager: BackupManager by lazy {
        BackupManager(appContext, database, fileStore, documentRepository, settingsRepository)
    }
    val googleScanner: GoogleScanner by lazy { FlavorGoogleScanner() }
    val updateChecker: UpdateChecker by lazy { FlavorUpdateChecker(appContext) }
    val driveCopy: DriveCopy by lazy { FlavorDriveCopy(appContext) }
    val translator: DocumentTranslator by lazy { FlavorTranslator(appContext) }
    val qrHistoryStore: io.github.syedmsidsm.smscanner.domain.scantools.QrHistoryStore by lazy {
        io.github.syedmsidsm.smscanner.domain.scantools.QrHistoryStore(appContext.filesDir)
    }
    val workflowRepository: io.github.syedmsidsm.smscanner.domain.workflows.WorkflowRepository by lazy {
        io.github.syedmsidsm.smscanner.domain.workflows.WorkflowRepository(database.workflowDao())
    }
}
