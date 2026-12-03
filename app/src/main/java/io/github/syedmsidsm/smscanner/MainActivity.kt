package io.github.syedmsidsm.smscanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.syedmsidsm.smscanner.data.db.DocumentEntity
import io.github.syedmsidsm.smscanner.data.files.ScanSession
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.settings.RelockAfter
import io.github.syedmsidsm.smscanner.data.settings.ScannerChoice
import io.github.syedmsidsm.smscanner.domain.security.AppLockState
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.ui.MainViewModel
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import io.github.syedmsidsm.smscanner.ui.screens.benchmark.BenchmarkScreen
import io.github.syedmsidsm.smscanner.ui.screens.camera.CameraScanMode
import io.github.syedmsidsm.smscanner.ui.screens.camera.CameraScreen
import io.github.syedmsidsm.smscanner.ui.screens.scantools.BookSplitScreen
import io.github.syedmsidsm.smscanner.ui.screens.scantools.CollageScreen
import io.github.syedmsidsm.smscanner.ui.screens.scantools.IdCardResultScreen
import io.github.syedmsidsm.smscanner.ui.screens.scantools.QrHistoryScreen
import io.github.syedmsidsm.smscanner.ui.screens.scantools.QrResultScreen
import io.github.syedmsidsm.smscanner.ui.screens.camera.SessionPhotosScreen
import io.github.syedmsidsm.smscanner.ui.screens.crop.CropScreen
import io.github.syedmsidsm.smscanner.ui.screens.document.DocumentScreen
import io.github.syedmsidsm.smscanner.ui.screens.document.PageViewerScreen
import io.github.syedmsidsm.smscanner.ui.screens.editor.PageEditorExternalResult
import io.github.syedmsidsm.smscanner.ui.screens.editor.PageEditorScreen
import io.github.syedmsidsm.smscanner.ui.screens.review.ReviewScreen
import io.github.syedmsidsm.smscanner.ui.screens.crash.CrashReportDialog
import io.github.syedmsidsm.smscanner.ui.screens.home.HomeScreen
import io.github.syedmsidsm.smscanner.ui.screens.home.ManageTagsScreen
import io.github.syedmsidsm.smscanner.ui.screens.home.RecycleBinScreen
import io.github.syedmsidsm.smscanner.ui.screens.lock.AppLockSettingsScreen
import io.github.syedmsidsm.smscanner.ui.screens.lock.LockScreenOverlay
import io.github.syedmsidsm.smscanner.ui.screens.lock.RecoveryCodeScreen
import io.github.syedmsidsm.smscanner.ui.screens.lock.SetPinScreen
import io.github.syedmsidsm.smscanner.ui.screens.lookbook.LookBookScreen
import io.github.syedmsidsm.smscanner.ui.screens.opening.OpeningScreen
import io.github.syedmsidsm.smscanner.ui.screens.settings.AboutScreen
import io.github.syedmsidsm.smscanner.ui.screens.settings.AutoBackupScreen
import io.github.syedmsidsm.smscanner.ui.screens.settings.BackupSettingsScreen
import io.github.syedmsidsm.smscanner.ui.screens.settings.CameraSettingsScreen
import io.github.syedmsidsm.smscanner.ui.screens.settings.DocumentsSettingsScreen
import io.github.syedmsidsm.smscanner.ui.screens.settings.OnlineUpdatesScreen
import io.github.syedmsidsm.smscanner.ui.screens.settings.ReadingSettingsScreen
import io.github.syedmsidsm.smscanner.ui.screens.settings.SettingsHomeScreen
import io.github.syedmsidsm.smscanner.ui.screens.text.TextViewScreen
import io.github.syedmsidsm.smscanner.ui.screens.tools.ToolsScreen
import io.github.syedmsidsm.smscanner.ui.screens.welcome.WelcomeScreen
import io.github.syedmsidsm.smscanner.work.UpdateCheckWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory((application as SMscannerApp).container)
    }

    private var isOnCameraScreen = false
    private val volumeShutterSeq = mutableIntStateOf(0)
    private var lastBackgroundAtMs = 0L
    private val appLockRequired = mutableStateOf(true)
    private val pendingOpenDocumentId = mutableStateOf<String?>(null)
    private val pendingMergeDocIds = mutableStateOf<List<String>>(emptyList())
    private val pendingCameraMode = mutableStateOf(CameraScanMode.DOCS)
    private val activeQrRaw = mutableStateOf<String?>(null)
    private val showQrHistoryOverlay = mutableStateOf(false)
    private val activeIdCardFiles = mutableStateOf<Pair<java.io.File, java.io.File?>?>(null)
    private val activeBookSpreads = mutableStateOf<List<android.graphics.Bitmap>?>(null)
    private val activeCollageBitmaps = mutableStateOf<List<android.graphics.Bitmap>?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_OPEN_DOCUMENT_ID)?.takeIf { it.isNotBlank() }?.let {
            pendingOpenDocumentId.value = it
        }
    }

    override fun onStop() {
        super.onStop()
        lastBackgroundAtMs = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        val settings = viewModel.uiState.value.settings
        if (settings.lockOn && lastBackgroundAtMs > 0L) {
            val elapsed = System.currentTimeMillis() - lastBackgroundAtMs
            val threshold = when (settings.relockAfter) {
                RelockAfter.IMMEDIATELY -> 0L
                RelockAfter.ONE_MINUTE -> 60_000L
                RelockAfter.FIVE_MINUTES -> 300_000L
            }
            if (elapsed >= threshold) {
                appLockRequired.value = true
            }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* If denied, SMscanner shows an in-app update banner on Home in Block 12 */ }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (isOnCameraScreen &&
            viewModel.uiState.value.settings.volumeKeysShoot &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)
        ) {
            volumeShutterSeq.intValue++
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        intent?.getStringExtra(EXTRA_OPEN_DOCUMENT_ID)?.takeIf { it.isNotBlank() }?.let {
            pendingOpenDocumentId.value = it
        }
        splash.setKeepOnScreenCondition { !viewModel.uiState.value.loaded }

        val container = (application as SMscannerApp).container

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            if (!state.loaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0C0C0C)),
                )
                return@setContent
            }

            HoloTheme(appTheme = state.settings.theme) {
                val navController = rememberNavController()
                val scope = rememberCoroutineScope()
                val openDocId = pendingOpenDocumentId.value
                LaunchedEffect(openDocId, state.settings.firstRunDone) {
                    if (!openDocId.isNullOrBlank() && state.settings.firstRunDone) {
                        pendingOpenDocumentId.value = null
                        navController.navigate("document/$openDocId") {
                            launchSingleTop = true
                        }
                    }
                }
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                isOnCameraScreen = currentRoute == ROUTE_CAMERA

                // Keep system bar icon contrast matched to active Holo theme (camera/crop stay dark)
                val isDarkUi = HoloTheme.colors.isDark || currentRoute == ROUTE_CAMERA || currentRoute?.startsWith("crop/") == true
                val hostView = LocalView.current
                LaunchedEffect(isDarkUi) {
                    val controller = WindowCompat.getInsetsController(window, hostView)
                    controller.isAppearanceLightStatusBars = !isDarkUi
                    controller.isAppearanceLightNavigationBars = !isDarkUi
                }

                // S8: FLAG_SECURE blanks recent-apps preview and blocks screenshots when Hide in recent apps is on
                val secureFlag = state.settings.lockOn && state.settings.hideInRecents
                LaunchedEffect(secureFlag) {
                    if (secureFlag) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                val lockState by container.appLockStore.state.collectAsStateWithLifecycle(initialValue = AppLockState())
                LaunchedEffect(state.settings.updateCheck, container.updateChecker.isSupported) {
                    if (container.updateChecker.isSupported) {
                        UpdateCheckWorker.schedule(this@MainActivity, state.settings.updateCheck)
                    }
                }
                LaunchedEffect(intent?.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES, false)) {
                    if (container.updateChecker.isSupported &&
                        intent?.getBooleanExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES, false) == true
                    ) {
                        intent?.removeExtra(UpdateCheckWorker.EXTRA_OPEN_UPDATES)
                        navController.navigate(ROUTE_SETTINGS_ONLINE)
                    }
                }
                var pendingLockedDoc by remember { mutableStateOf<DocumentEntity?>(null) }
                var pendingUnlockAction by remember { mutableStateOf<(() -> Unit)?>(null) }
                var pendingRecoveryCode by remember { mutableStateOf<String?>(null) }
                var setPinIsChanging by remember { mutableStateOf(false) }

                var pendingResumeSession by remember { mutableStateOf<ScanSession?>(null) }
                var pendingRetakePageId by remember { mutableStateOf<String?>(null) }
                var pendingTargetDocId by remember { mutableStateOf<String?>(null) }
                var pendingReplaceDocPages by remember { mutableStateOf(false) }
                val startDestination = if (state.settings.firstRunDone) ROUTE_HOME else ROUTE_OPENING

                val googleScannerLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.StartIntentSenderForResult(),
                ) { activityResult ->
                    val uris = container.googleScanner.extractPageUris(
                        activityResult.resultCode,
                        activityResult.data,
                    )
                    if (uris.isNotEmpty()) {
                        scope.launch {
                            var session = withContext(Dispatchers.IO) {
                                container.scanSessionStore.createNewSession()
                            }
                            for (uri in uris) {
                                val (pageId, destFile) = withContext(Dispatchers.IO) {
                                    container.scanSessionStore.newPageFile(session.sessionId)
                                }
                                val ok = ImageOrientation.copyUriToUprightJpeg(contentResolver, uri, destFile)
                                if (ok) {
                                    session = withContext(Dispatchers.IO) {
                                        container.scanSessionStore.addPage(
                                            session,
                                            ScanSessionPage(
                                                id = pageId,
                                                fileName = destFile.name,
                                                capturedAt = System.currentTimeMillis(),
                                                blurry = false,
                                                corners = listOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
                                                edgeConfidence = 1f,
                                                unsure = false,
                                            ),
                                        )
                                    }
                                }
                            }
                            viewModel.refreshUnfinishedSession()
                            if (BuildConfig.DEBUG) {
                                navController.navigate(ROUTE_SESSION_PHOTOS)
                            }
                        }
                    }
                }

                var pendingEditorSessionId by remember { mutableStateOf<String?>(null) }
                var pendingEditorPageId by remember { mutableStateOf<String?>(null) }
                var pendingEditorIsRetake by remember { mutableStateOf(false) }
                var pendingEditorResult by remember { mutableStateOf<PageEditorExternalResult?>(null) }
                var editorResultSeq by remember { mutableIntStateOf(0) }
                val editorTempSessions = remember { mutableListOf<String>() }
                var activeBookOrigFiles by remember { mutableStateOf<List<File>>(emptyList()) }
                var pendingBookCropSessionId by remember { mutableStateOf<String?>(null) }
                var pendingBookCropIndex by remember { mutableIntStateOf(-1) }
                var hiddenBookSpreadsForCrop by remember { mutableStateOf<List<android.graphics.Bitmap>?>(null) }

                // Block 20 Translate flow state (GitHub flavor only)
                var translateOrigDoc by remember { mutableStateOf<io.github.syedmsidsm.smscanner.data.db.DocumentEntity?>(null) }
                var translateOrigPages by remember { mutableStateOf<List<io.github.syedmsidsm.smscanner.data.db.PageEntity>>(emptyList()) }
                var translateSourceLang by remember { mutableStateOf(io.github.syedmsidsm.smscanner.domain.translate.TranslateLang.ENGLISH) }
                var translateTargetLang by remember { mutableStateOf<io.github.syedmsidsm.smscanner.domain.translate.TranslateLang?>(null) }
                var translateMissingPacks by remember { mutableStateOf<List<io.github.syedmsidsm.smscanner.domain.translate.TranslateLang>>(emptyList()) }
                var translateDownloadingPacks by remember { mutableStateOf(false) }
                var translateRunning by remember { mutableStateOf(false) }
                var translateDonePages by remember { mutableIntStateOf(0) }
                var translateJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

                fun clearTranslateState() {
                    translateJob?.cancel()
                    translateJob = null
                    translateRunning = false
                    translateDownloadingPacks = false
                    translateMissingPacks = emptyList()
                    translateTargetLang = null
                    translateOrigDoc = null
                    translateOrigPages = emptyList()
                }

                fun runTranslationNow(
                    origDoc: io.github.syedmsidsm.smscanner.data.db.DocumentEntity,
                    origPages: List<io.github.syedmsidsm.smscanner.data.db.PageEntity>,
                    srcLang: io.github.syedmsidsm.smscanner.domain.translate.TranslateLang,
                    dstLang: io.github.syedmsidsm.smscanner.domain.translate.TranslateLang,
                ) {
                    translateRunning = true
                    translateDonePages = 0
                    translateJob = scope.launch {
                        try {
                            val res = io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine.translatePages(
                                pages = origPages.map { it.ocrText.orEmpty() },
                                source = srcLang,
                                target = dstLang,
                                translator = container.translator,
                                onProgress = { done, _ -> translateDonePages = done },
                            )
                            res.fold(
                                onSuccess = { translatedList ->
                                    val newDocId = io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
                                        .saveTranslationDocument(
                                            context = this@MainActivity,
                                            container = container,
                                            origDoc = origDoc,
                                            origPages = origPages,
                                            translatedTexts = translatedList,
                                            sourceLang = srcLang,
                                            targetLang = dstLang,
                                        )
                                    clearTranslateState()
                                    navController.navigate("text_view/$newDocId")
                                },
                                onFailure = {
                                    clearTranslateState()
                                    android.widget.Toast.makeText(
                                        this@MainActivity,
                                        R.string.translate_failed_toast,
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            )
                        } catch (_: kotlinx.coroutines.CancellationException) {
                            clearTranslateState()
                        }
                    }
                }

                fun startTranslateForDoc(docId: String) {
                    if (!container.translator.isAvailable) return
                    scope.launch {
                        val loaded = withContext(Dispatchers.IO) {
                            val d = container.database.documentDao().getById(docId)
                            val ps = if (d != null) container.database.pageDao().getPages(docId) else emptyList()
                            d to ps
                        }
                        val doc = loaded.first ?: return@launch
                        var pages = loaded.second
                        val isTranslation = io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
                            .parseTranslationMeta(doc.sourceName) != null
                        // Self-heal stale hallucinated OCR before detecting source language
                        if (!isTranslation && pages.any {
                                io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator
                                    .looksLikeHallucinatedOcr(it.ocrText.orEmpty())
                            }
                        ) {
                            pages = withContext(Dispatchers.IO) {
                                val settings = container.settingsRepository.settings.first()
                                val langs = settings.ocrLanguages.ifEmpty {
                                    setOf(io.github.syedmsidsm.smscanner.data.settings.OcrLanguage.ENGLISH)
                                }
                                val pageDao = container.database.pageDao()
                                for (p in pages) {
                                    if (!io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator
                                            .looksLikeHallucinatedOcr(p.ocrText.orEmpty())
                                    ) continue
                                    val rf = container.fileStore.resolve(p.renderedPath)
                                    val bmp = if (rf.exists()) {
                                        io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation.decodeThumbnail(rf, 2000)
                                    } else {
                                        null
                                    }
                                    if (bmp != null) {
                                        try {
                                            val res = runCatching { container.ocrCoordinator.recognize(bmp, langs) }.getOrNull()
                                            if (res != null && res.text.isNotBlank()) {
                                                val clean = res.text.trim()
                                                val detLang = io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator
                                                    .detectStoredLangCode(clean, langs)
                                                pageDao.updateOcr(p.id, clean, detLang, "DONE", p.ocrWordsPath)
                                            }
                                        } finally {
                                            bmp.recycle()
                                        }
                                    }
                                }
                                container.documentRepository.rebuildSearchIndex(docId)
                                pageDao.getPages(docId)
                            }
                        }
                        val combinedText = pages.joinToString("\n") { it.ocrText.orEmpty() }
                        if (combinedText.isBlank()) {
                            android.widget.Toast.makeText(
                                this@MainActivity,
                                R.string.translate_no_text_toast,
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                            return@launch
                        }
                        translateSourceLang = io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
                            .detectSourceLanguage(pages.map { it.ocrLangs }, combinedText)
                        translateTargetLang = null
                        translateMissingPacks = emptyList()
                        translateOrigPages = pages
                        translateOrigDoc = doc
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    enterTransition = { fadeIn(animationSpec = tween(160)) },
                    exitTransition = { fadeOut(animationSpec = tween(120)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(160)) },
                    popExitTransition = { fadeOut(animationSpec = tween(120)) },
                ) {
                    composable(ROUTE_OPENING) {
                        OpeningScreen(
                            onFinished = {
                                navController.navigate(ROUTE_WELCOME) {
                                    popUpTo(ROUTE_OPENING) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(ROUTE_WELCOME) {
                        WelcomeScreen(
                            onSkip = { updateCheck ->
                                viewModel.completeFirstRun(updateCheck)
                                navController.navigate(ROUTE_HOME) {
                                    popUpTo(ROUTE_WELCOME) { inclusive = true }
                                }
                            },
                            onFinish = { updateCheck ->
                                viewModel.completeFirstRun(updateCheck)
                                if (BuildConfig.IS_GITHUB_FLAVOR && updateCheck) {
                                    requestNotificationPermissionIfNeeded()
                                }
                                navController.navigate(ROUTE_HOME) {
                                    popUpTo(ROUTE_WELCOME) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            documentRepository = container.documentRepository,
                            fileStore = container.fileStore,
                            onOpenDebugLookBook = {
                                if (BuildConfig.DEBUG) {
                                    navController.navigate(ROUTE_LOOKBOOK)
                                }
                            },
                            onOpenCamera = {
                                pendingResumeSession = null
                                pendingTargetDocId = null
                                pendingReplaceDocPages = false
                                if (state.settings.scanner == ScannerChoice.GOOGLE && container.googleScanner.isAvailable) {
                                    container.googleScanner.buildStartIntentSender(
                                        activity = this@MainActivity,
                                        onReady = { sender ->
                                            googleScannerLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                        },
                                        onError = {
                                            navController.navigate(ROUTE_CAMERA)
                                        },
                                    )
                                } else {
                                    navController.navigate(ROUTE_CAMERA)
                                }
                            },
                            onImportGalleryUris = { uris ->
                                scope.launch {
                                    var session = withContext(Dispatchers.IO) {
                                        container.scanSessionStore.createNewSession()
                                    }
                                    for (uri in uris) {
                                        val (pageId, destFile) = withContext(Dispatchers.IO) {
                                            container.scanSessionStore.newPageFile(session.sessionId)
                                        }
                                        val ok = ImageOrientation.copyUriToUprightJpeg(contentResolver, uri, destFile)
                                        if (ok) {
                                            session = withContext(Dispatchers.IO) {
                                                container.scanSessionStore.addPage(
                                                    session,
                                                    ScanSessionPage(
                                                        id = pageId,
                                                        fileName = destFile.name,
                                                        capturedAt = System.currentTimeMillis(),
                                                        blurry = false,
                                                        corners = listOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
                                                        edgeConfidence = 1f,
                                                        unsure = false,
                                                        filter = state.settings.startFilter,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                    if (session.pages.isNotEmpty()) {
                                        pendingTargetDocId = null
                                        pendingReplaceDocPages = false
                                        navController.navigate("review/${session.sessionId}")
                                    }
                                }
                            },
                            onOpenDocument = { docId ->
                                scope.launch {
                                    val doc = withContext(Dispatchers.IO) {
                                        container.database.documentDao().getById(docId)
                                    }
                                    if (doc?.kind == "EXPORT_FILE") {
                                        val mime = doc.sourceName.orEmpty().substringBefore('|')
                                        if (mime == "text/markdown") {
                                            navController.navigate("text_view/$docId")
                                        } else {
                                            io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor
                                                .openExportedDocInExternalApp(this@MainActivity, container, doc)
                                        }
                                        return@launch
                                    }
                                    val isTranslation = io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
                                        .parseTranslationMeta(doc?.sourceName) != null
                                    if (isTranslation) {
                                        navController.navigate("text_view/$docId")
                                    } else {
                                        navController.navigate("document/$docId")
                                    }
                                }
                            },
                            onOpenManageTags = {
                                navController.navigate(ROUTE_MANAGE_TAGS)
                            },
                            onOpenRecycleBin = {
                                navController.navigate(ROUTE_RECYCLE_BIN)
                            },
                            onOpenSettings = {
                                navController.navigate(ROUTE_SETTINGS)
                            },
                            onFixAutoBackup = {
                                navController.navigate(ROUTE_SETTINGS_AUTO_BACKUP)
                            },
                            onRetryDriveCopy = {
                                scope.launch {
                                    container.settingsRepository.clearDriveCopyFailure()
                                    if (state.settings.driveCopy) {
                                        io.github.syedmsidsm.smscanner.work.DriveCopyWorker.enqueueUpload(
                                            context = applicationContext,
                                            backupUri = null,
                                            fileName = null,
                                            wifiOnly = false,
                                            isManual = true,
                                        )
                                        android.widget.Toast.makeText(
                                            this@MainActivity,
                                            getString(R.string.drive_upload_queued),
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    } else {
                                        navController.navigate(ROUTE_SETTINGS_BACKUP)
                                    }
                                }
                            },
                            onToggleDocumentLock = { targetDoc ->
                                if (!lockState.hasPin) {
                                    setPinIsChanging = false
                                    navController.navigate(ROUTE_SET_PIN)
                                } else if (targetDoc.locked == 0) {
                                    scope.launch { container.documentRepository.setDocumentLocked(targetDoc.id, true) }
                                } else {
                                    pendingLockedDoc = targetDoc
                                    pendingUnlockAction = {
                                        scope.launch { container.documentRepository.setDocumentLocked(targetDoc.id, false) }
                                    }
                                }
                            },
                            onOpenLockedDocument = { targetDoc ->
                                if (!lockState.hasPin) {
                                    navController.navigate("document/${targetDoc.id}")
                                } else {
                                    pendingLockedDoc = targetDoc
                                    pendingUnlockAction = {
                                        navController.navigate("document/${targetDoc.id}")
                                    }
                                }
                            },
                            onOpenTools = {
                                pendingMergeDocIds.value = emptyList()
                                navController.navigate(ROUTE_TOOLS) {
                                    launchSingleTop = true
                                }
                            },
                            onMergeSelected = { docIds ->
                                pendingMergeDocIds.value = docIds
                                navController.navigate(ROUTE_TOOLS) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                    composable(ROUTE_TOOLS) {
                        val initialMerge = remember {
                            val ids = pendingMergeDocIds.value
                            pendingMergeDocIds.value = emptyList()
                            ids
                        }
                        ToolsScreen(
                            container = container,
                            initialMergeDocIds = initialMerge,
                            onOpenDocsTab = {
                                navController.popBackStack(ROUTE_HOME, inclusive = false)
                            },
                            onOpenSettings = {
                                navController.navigate(ROUTE_SETTINGS)
                            },
                            onOpenCamera = {
                                pendingResumeSession = null
                                pendingTargetDocId = null
                                pendingReplaceDocPages = false
                                pendingCameraMode.value = CameraScanMode.DOCS
                                navController.navigate(ROUTE_CAMERA)
                            },
                            onOpenCameraWithMode = { mode ->
                                pendingResumeSession = null
                                pendingTargetDocId = null
                                pendingReplaceDocPages = false
                                pendingCameraMode.value = mode
                                navController.navigate(ROUTE_CAMERA)
                            },
                            onOpenCollageGallery = { uris ->
                                scope.launch {
                                    val bmps = withContext(Dispatchers.IO) {
                                        uris.mapNotNull { uri ->
                                            val tmp = java.io.File(cacheDir, "col_${System.nanoTime()}.jpg")
                                            try {
                                                if (ImageOrientation.copyUriToUprightJpeg(contentResolver, uri, tmp)) {
                                                    ImageOrientation.decodeThumbnail(tmp, 1200)
                                                } else {
                                                    null
                                                }
                                            } finally {
                                                tmp.delete()
                                            }
                                        }
                                    }
                                    if (bmps.isNotEmpty()) {
                                        activeCollageBitmaps.value = bmps
                                    }
                                }
                            },
                            onTranslateDocument = { docId ->
                                startTranslateForDoc(docId)
                            },
                            onOpenDocument = { docId ->
                                scope.launch {
                                    val doc = withContext(Dispatchers.IO) {
                                        container.database.documentDao().getById(docId)
                                    }
                                    if (doc?.kind == "EXPORT_FILE") {
                                        val mime = doc.sourceName.orEmpty().substringBefore('|')
                                        if (mime == "text/markdown") {
                                            navController.navigate("text_view/$docId")
                                        } else {
                                            io.github.syedmsidsm.smscanner.domain.convertfrom.PdfPageExtractor
                                                .openExportedDocInExternalApp(this@MainActivity, container, doc)
                                        }
                                        return@launch
                                    }
                                    val isTranslation = io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
                                        .parseTranslationMeta(doc?.sourceName) != null
                                    if (isTranslation) {
                                        navController.navigate("text_view/$docId")
                                    } else {
                                        navController.navigate("document/$docId")
                                    }
                                }
                            },
                            onOpenPageEditor = { docId ->
                                navController.navigate("page_editor/$docId")
                            },
                        )
                    }
                    composable(ROUTE_SETTINGS) {
                        SettingsHomeScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            onBack = { navController.popBackStack() },
                            onOpenCamera = { navController.navigate(ROUTE_SETTINGS_CAMERA) },
                            onOpenReading = { navController.navigate(ROUTE_SETTINGS_READING) },
                            onOpenDocuments = { navController.navigate(ROUTE_SETTINGS_DOCUMENTS) },
                            onOpenBackup = { navController.navigate(ROUTE_SETTINGS_BACKUP) },
                            onOpenAppLock = { navController.navigate(ROUTE_SETTINGS_APPLOCK) },
                            updateSupported = container.updateChecker.isSupported,
                            onOpenOnlineUpdates = { navController.navigate(ROUTE_SETTINGS_ONLINE) },
                            onOpenAbout = { navController.navigate(ROUTE_ABOUT) },
                        )
                    }
                    composable(ROUTE_SETTINGS_ONLINE) {
                        OnlineUpdatesScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            updateChecker = container.updateChecker,
                            translator = container.translator,
                            onOpenBackupSettings = { navController.navigate(ROUTE_SETTINGS_BACKUP) },
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(ROUTE_SETTINGS_APPLOCK) {
                        AppLockSettingsScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            appLockStore = container.appLockStore,
                            onBack = { navController.popBackStack() },
                            onOpenSetPin = { changing ->
                                setPinIsChanging = changing
                                navController.navigate(ROUTE_SET_PIN)
                            },
                            onShowRecoveryCode = { code ->
                                pendingRecoveryCode = code
                                navController.navigate(ROUTE_RECOVERY_CODE)
                            },
                        )
                    }
                    composable(ROUTE_SET_PIN) {
                        SetPinScreen(
                            isChanging = setPinIsChanging,
                            appLockStore = container.appLockStore,
                            settingsRepository = container.settingsRepository,
                            onBack = { navController.popBackStack() },
                            onPinSaved = { code ->
                                appLockRequired.value = false
                                if (code != null) {
                                    pendingRecoveryCode = code
                                    navController.navigate(ROUTE_RECOVERY_CODE) {
                                        popUpTo(ROUTE_SET_PIN) { inclusive = true }
                                    }
                                } else {
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                    composable(ROUTE_RECOVERY_CODE) {
                        val code = pendingRecoveryCode.orEmpty()
                        RecoveryCodeScreen(
                            code = code,
                            onDone = {
                                pendingRecoveryCode = null
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(ROUTE_SETTINGS_BACKUP) {
                        BackupSettingsScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            backupManager = container.backupManager,
                            driveCopy = container.driveCopy,
                            onBack = { navController.popBackStack() },
                            onOpenAutoBackup = { navController.navigate(ROUTE_SETTINGS_AUTO_BACKUP) },
                        )
                    }
                    composable(ROUTE_SETTINGS_AUTO_BACKUP) {
                        AutoBackupScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(ROUTE_SETTINGS_CAMERA) {
                        CameraSettingsScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            googleScannerAvailable = container.googleScanner.isAvailable,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(ROUTE_SETTINGS_READING) {
                        ReadingSettingsScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(ROUTE_SETTINGS_DOCUMENTS) {
                        DocumentsSettingsScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(ROUTE_ABOUT) {
                        AboutScreen(
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(ROUTE_MANAGE_TAGS) {
                        ManageTagsScreen(
                            documentRepository = container.documentRepository,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(ROUTE_RECYCLE_BIN) {
                        RecycleBinScreen(
                            documentRepository = container.documentRepository,
                            fileStore = container.fileStore,
                            onBack = { navController.popBackStack() },
                            onOpenDocument = { docId -> navController.navigate("document/$docId") },
                        )
                    }
                    composable(ROUTE_CAMERA) {
                        CameraScreen(
                            settings = state.settings,
                            settingsRepository = container.settingsRepository,
                            scanSessionStore = container.scanSessionStore,
                            initialSession = pendingResumeSession,
                            volumeShutterTrigger = volumeShutterSeq.intValue,
                            retakePageId = pendingRetakePageId,
                            sharedEdgeFinder = container.edgeFinder,
                            onClose = {
                                pendingResumeSession = null
                                pendingRetakePageId = null
                                viewModel.refreshUnfinishedSession()
                                navController.popBackStack()
                            },
                            onOpenSessionPhotos = { sid ->
                                pendingRetakePageId = null
                                val editorPageId = pendingEditorPageId
                                if (pendingEditorSessionId == sid && editorPageId != null) {
                                    pendingEditorSessionId = null
                                    pendingEditorPageId = null
                                    pendingEditorIsRetake = false
                                    pendingResumeSession = null
                                    scope.launch {
                                        val loaded = withContext(Dispatchers.IO) {
                                            container.scanSessionStore.loadSession(sid)
                                        }
                                        val captured = loaded?.pages?.firstOrNull()
                                        val filePath = captured?.let {
                                            container.scanSessionStore.pageFile(sid, it.fileName).absolutePath
                                        }
                                        if (filePath != null) {
                                            editorResultSeq++
                                            pendingEditorResult = PageEditorExternalResult(
                                                pageId = editorPageId,
                                                cropQuad = captured.corners,
                                                croppedPreviewPath = captured.croppedFileName?.let {
                                                    container.scanSessionStore.pageFile(sid, it).absolutePath
                                                },
                                                retakeFilePath = filePath,
                                                seq = editorResultSeq,
                                            )
                                        }
                                        navController.popBackStack(ROUTE_PAGE_EDITOR, inclusive = false)
                                    }
                                } else {
                                    navController.navigate("review/$sid")
                                }
                            },
                            onOpenCrop = { sid, pid ->
                                navController.navigate("crop/$sid/$pid")
                            },
                            onRetakeDone = { sid ->
                                pendingRetakePageId = null
                                val editorPageId = pendingEditorPageId
                                if (pendingEditorSessionId == sid && editorPageId != null) {
                                    pendingEditorSessionId = null
                                    pendingEditorPageId = null
                                    pendingEditorIsRetake = false
                                    pendingResumeSession = null
                                    scope.launch {
                                        val loaded = withContext(Dispatchers.IO) {
                                            container.scanSessionStore.loadSession(sid)
                                        }
                                        val captured = loaded?.pages?.firstOrNull()
                                        val filePath = captured?.let {
                                            container.scanSessionStore.pageFile(sid, it.fileName).absolutePath
                                        }
                                        if (filePath != null) {
                                            editorResultSeq++
                                            pendingEditorResult = PageEditorExternalResult(
                                                pageId = editorPageId,
                                                cropQuad = captured.corners,
                                                croppedPreviewPath = captured.croppedFileName?.let {
                                                    container.scanSessionStore.pageFile(sid, it).absolutePath
                                                },
                                                retakeFilePath = filePath,
                                                seq = editorResultSeq,
                                            )
                                        }
                                        navController.popBackStack(ROUTE_PAGE_EDITOR, inclusive = false)
                                    }
                                } else {
                                    navController.navigate("review/$sid")
                                }
                            },
                            onCancelRetake = { sid ->
                                pendingRetakePageId = null
                                if (pendingEditorSessionId == sid) {
                                    pendingEditorSessionId = null
                                    pendingEditorPageId = null
                                    pendingEditorIsRetake = false
                                    pendingResumeSession = null
                                    scope.launch(Dispatchers.IO) {
                                        container.scanSessionStore.discardSession(sid)
                                    }
                                    navController.popBackStack(ROUTE_PAGE_EDITOR, inclusive = false)
                                } else {
                                    navController.navigate("review/$sid")
                                }
                            },
                            initialMode = pendingCameraMode.value,
                            onQrScanned = { raw, src ->
                                scope.launch(Dispatchers.IO) {
                                    container.qrHistoryStore.record(raw, src)
                                }
                                activeQrRaw.value = raw
                                navController.popBackStack()
                            },
                            onToTextCaptured = { photoFile ->
                                scope.launch {
                                    val newDocId = io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine
                                        .saveToTextDocument(this@MainActivity, container, photoFile)
                                    navController.popBackStack()
                                    navController.navigate("text_view/$newDocId")
                                }
                            },
                            onIdCardCaptured = { front, back ->
                                activeIdCardFiles.value = front to back
                                navController.popBackStack()
                            },
                            onBookSpreadsCaptured = { spreadPairs ->
                                scope.launch {
                                    val bmps = withContext(Dispatchers.IO) {
                                        spreadPairs.mapNotNull { (_, disp) -> ImageOrientation.decodeThumbnail(disp, 1600) }
                                    }
                                    if (bmps.isNotEmpty()) {
                                        activeBookOrigFiles = spreadPairs.map { it.first }
                                        activeBookSpreads.value = bmps
                                        navController.popBackStack()
                                    }
                                }
                            },
                        )
                    }
                    composable(ROUTE_CROP) { entry ->
                        val sid = entry.arguments?.getString("sessionId").orEmpty()
                        val pid = entry.arguments?.getString("pageId").orEmpty()
                        CropScreen(
                            sessionId = sid,
                            pageId = pid,
                            cropScreenMode = state.settings.cropScreen,
                            scanSessionStore = container.scanSessionStore,
                            onRetakeOrDiscard = {
                                if (pendingBookCropSessionId == sid) {
                                    pendingBookCropSessionId = null
                                    pendingBookCropIndex = -1
                                    activeBookSpreads.value = hiddenBookSpreadsForCrop
                                    hiddenBookSpreadsForCrop = null
                                    scope.launch(Dispatchers.IO) { container.scanSessionStore.discardSession(sid) }
                                }
                                navController.popBackStack()
                            },
                            onContinue = { openReview ->
                                val wasRetake = pendingRetakePageId != null
                                pendingRetakePageId = null
                                val editorPageId = pendingEditorPageId
                                val wasEditorRetake = pendingEditorIsRetake
                                if (pendingBookCropSessionId == sid) {
                                    val cropIdx = pendingBookCropIndex
                                    val prevSpreads = hiddenBookSpreadsForCrop.orEmpty()
                                    pendingBookCropSessionId = null
                                    pendingBookCropIndex = -1
                                    hiddenBookSpreadsForCrop = null
                                    scope.launch {
                                        val croppedBmp = withContext(Dispatchers.IO) {
                                            val loaded = container.scanSessionStore.loadSession(sid)
                                            val p = loaded?.pages?.firstOrNull { it.id == pid } ?: loaded?.pages?.firstOrNull()
                                            val f = p?.let { container.scanSessionStore.pageFile(sid, it.croppedFileName ?: it.fileName) }
                                            val bmp = f?.let { ImageOrientation.decodeThumbnail(it, 1600) }
                                            container.scanSessionStore.discardSession(sid)
                                            bmp
                                        }
                                        val updated = prevSpreads.toMutableList()
                                        if (croppedBmp != null && cropIdx in updated.indices) {
                                            updated[cropIdx] = croppedBmp
                                        }
                                        activeBookSpreads.value = updated.ifEmpty { null }
                                        navController.popBackStack()
                                    }
                                } else if (pendingEditorSessionId == sid && editorPageId != null) {
                                    pendingEditorSessionId = null
                                    pendingEditorPageId = null
                                    pendingEditorIsRetake = false
                                    pendingResumeSession = null
                                    scope.launch {
                                        val loaded = withContext(Dispatchers.IO) {
                                            container.scanSessionStore.loadSession(sid)
                                        }
                                        val p = loaded?.pages?.firstOrNull { it.id == pid } ?: loaded?.pages?.firstOrNull()
                                        val croppedPath = p?.croppedFileName?.let {
                                            container.scanSessionStore.pageFile(sid, it).absolutePath
                                        }
                                        val retakePath = if (wasEditorRetake && p != null) {
                                            container.scanSessionStore.pageFile(sid, p.fileName).absolutePath
                                        } else {
                                            null
                                        }
                                        if (p != null) {
                                            editorResultSeq++
                                            pendingEditorResult = PageEditorExternalResult(
                                                pageId = editorPageId,
                                                cropQuad = p.corners,
                                                croppedPreviewPath = croppedPath,
                                                retakeFilePath = retakePath,
                                                seq = editorResultSeq,
                                            )
                                        }
                                        navController.popBackStack(ROUTE_PAGE_EDITOR, inclusive = false)
                                    }
                                } else if (openReview || wasRetake) {
                                    navController.navigate("review/$sid") {
                                        popUpTo(ROUTE_CROP) { inclusive = true }
                                    }
                                } else {
                                    navController.popBackStack()
                                }
                            },
                        )
                    }
                    composable(ROUTE_REVIEW) { entry ->
                        val sid = entry.arguments?.getString("sessionId").orEmpty()
                        fun openCameraForSession() {
                            if (!navController.popBackStack(ROUTE_CAMERA, inclusive = false)) {
                                scope.launch {
                                    pendingResumeSession = withContext(Dispatchers.IO) {
                                        container.scanSessionStore.loadSession(sid)
                                    }
                                    navController.navigate(ROUTE_CAMERA) {
                                        popUpTo(ROUTE_HOME) { inclusive = false }
                                    }
                                }
                            }
                        }
                        ReviewScreen(
                            sessionId = sid,
                            settings = state.settings,
                            scanSessionStore = container.scanSessionStore,
                            addPagesUseCase = container.addPagesUseCase,
                            targetDocumentId = pendingTargetDocId,
                            replaceExistingPages = pendingReplaceDocPages,
                            onBackToCamera = {
                                pendingRetakePageId = null
                                if (pendingReplaceDocPages && pendingTargetDocId != null) {
                                    // Exiting edit mode on an existing document discards the temp edit session and returns to Document
                                    val backDocId = pendingTargetDocId!!
                                    pendingTargetDocId = null
                                    pendingReplaceDocPages = false
                                    scope.launch(Dispatchers.IO) {
                                        container.scanSessionStore.discardSession(sid)
                                    }
                                    if (!navController.popBackStack("document/$backDocId", inclusive = false)) {
                                        navController.popBackStack()
                                    }
                                } else {
                                    openCameraForSession()
                                }
                            },
                            onAddPages = {
                                pendingRetakePageId = null
                                openCameraForSession()
                            },
                            onRetakePage = { pageId ->
                                pendingRetakePageId = pageId
                                openCameraForSession()
                            },
                            onOpenCrop = { cropSid, pid ->
                                navController.navigate("crop/$cropSid/$pid")
                            },
                            onDoneSaved = { savedDocId ->
                                pendingRetakePageId = null
                                pendingResumeSession = null
                                pendingTargetDocId = null
                                pendingReplaceDocPages = false
                                viewModel.refreshUnfinishedSession()
                                navController.navigate("document/$savedDocId") {
                                    popUpTo(ROUTE_HOME) { inclusive = false }
                                }
                            },
                        )
                    }
                    composable(ROUTE_DOCUMENT) { entry ->
                        val docId = entry.arguments?.getString("docId").orEmpty()
                        DocumentScreen(
                            docId = docId,
                            documentRepository = container.documentRepository,
                            fileStore = container.fileStore,
                            onBack = { navController.popBackStack(ROUTE_HOME, inclusive = false) },
                            onAddPages = { targetId ->
                                pendingResumeSession = null
                                pendingRetakePageId = null
                                pendingTargetDocId = targetId
                                pendingReplaceDocPages = false
                                navController.navigate(ROUTE_CAMERA)
                            },
                            onEditDocument = { targetId ->
                                navController.navigate("page_editor/$targetId")
                            },
                            onOpenDocument = { targetId ->
                                navController.navigate("document/$targetId")
                            },
                            onOpenCollage = { targetId ->
                                scope.launch {
                                    val bmps = withContext(Dispatchers.IO) {
                                        container.database.pageDao().getPages(targetId).take(6).mapNotNull { p ->
                                            ImageOrientation.decodeThumbnail(container.fileStore.resolve(p.renderedPath), 1200)
                                        }
                                    }
                                    if (bmps.isNotEmpty()) {
                                        activeCollageBitmaps.value = bmps
                                    }
                                }
                            },
                            onOpenTextView = { targetId ->
                                navController.navigate("text_view/$targetId")
                            },
                            onOpenPageViewer = { targetId, pageIndex ->
                                navController.navigate("page_viewer/$targetId/$pageIndex")
                            },
                        )
                    }
                    composable(ROUTE_PAGE_EDITOR) { entry ->
                        val docId = entry.arguments?.getString("docId").orEmpty()
                        PageEditorScreen(
                            docId = docId,
                            documentRepository = container.documentRepository,
                            fileStore = container.fileStore,
                            externalResult = pendingEditorResult,
                            onConsumeExternalResult = { pendingEditorResult = null },
                            onRequestCrop = { pageId, sourceImagePath, currentQuad ->
                                scope.launch {
                                    val (sid, tempPid) = withContext(Dispatchers.IO) {
                                        val session = container.scanSessionStore.createNewSession()
                                        val (pid, dest) = container.scanSessionStore.newPageFile(session.sessionId)
                                        java.io.File(sourceImagePath).copyTo(dest, overwrite = true)
                                        container.scanSessionStore.addPage(
                                            session,
                                            ScanSessionPage(
                                                id = pid,
                                                fileName = dest.name,
                                                capturedAt = System.currentTimeMillis(),
                                                blurry = false,
                                                corners = currentQuad ?: listOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
                                                edgeConfidence = 1f,
                                                unsure = false,
                                                filter = state.settings.startFilter,
                                            ),
                                        )
                                        session.sessionId to pid
                                    }
                                    editorTempSessions += sid
                                    pendingEditorSessionId = sid
                                    pendingEditorPageId = pageId
                                    pendingEditorIsRetake = false
                                    navController.navigate("crop/$sid/$tempPid")
                                }
                            },
                            onRequestRetake = { pageId ->
                                scope.launch {
                                    val (session, tempPid) = withContext(Dispatchers.IO) {
                                        val s = container.scanSessionStore.createNewSession()
                                        val (pid, dest) = container.scanSessionStore.newPageFile(s.sessionId)
                                        val updated = container.scanSessionStore.addPage(
                                            s,
                                            ScanSessionPage(
                                                id = pid,
                                                fileName = dest.name,
                                                capturedAt = System.currentTimeMillis(),
                                                blurry = false,
                                                corners = listOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
                                                edgeConfidence = 1f,
                                                unsure = false,
                                                filter = state.settings.startFilter,
                                            ),
                                        )
                                        updated to pid
                                    }
                                    editorTempSessions += session.sessionId
                                    pendingEditorSessionId = session.sessionId
                                    pendingEditorPageId = pageId
                                    pendingEditorIsRetake = true
                                    pendingResumeSession = session
                                    pendingRetakePageId = tempPid
                                    navController.navigate(ROUTE_CAMERA)
                                }
                            },
                            onRequestAddPages = {
                                pendingResumeSession = null
                                pendingRetakePageId = null
                                pendingTargetDocId = docId
                                pendingReplaceDocPages = false
                                navController.navigate(ROUTE_CAMERA)
                            },
                            onClose = {
                                val toClean = editorTempSessions.toList()
                                editorTempSessions.clear()
                                pendingEditorSessionId = null
                                pendingEditorPageId = null
                                pendingEditorIsRetake = false
                                pendingEditorResult = null
                                if (toClean.isNotEmpty()) {
                                    scope.launch(Dispatchers.IO) {
                                        toClean.forEach { container.scanSessionStore.discardSession(it) }
                                        withContext(Dispatchers.Main) {
                                            viewModel.refreshUnfinishedSession()
                                        }
                                    }
                                }
                                navController.popBackStack()
                            },
                        )
                    }
                    composable(ROUTE_TEXT_VIEW) { entry ->
                        val docId = entry.arguments?.getString("docId").orEmpty()
                        TextViewScreen(
                            docId = docId,
                            settings = state.settings,
                            documentRepository = container.documentRepository,
                            fileStore = container.fileStore,
                            canTranslate = container.translator.isAvailable,
                            onTranslateDocument = { targetId -> startTranslateForDoc(targetId) },
                            onOpenOriginalDocument = { origId -> navController.navigate("text_view/$origId") },
                            onBack = { navController.popBackStack() },
                            onOpenPageViewer = { targetId, pageIndex ->
                                navController.navigate("page_viewer/$targetId/$pageIndex")
                            },
                        )
                    }
                    composable(ROUTE_PAGE_VIEWER) { entry ->
                        val docId = entry.arguments?.getString("docId").orEmpty()
                        val pageIdx = entry.arguments?.getString("pageIndex")?.toIntOrNull() ?: 0
                        PageViewerScreen(
                            docId = docId,
                            initialPageIndex = pageIdx,
                            documentRepository = container.documentRepository,
                            fileStore = container.fileStore,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    if (BuildConfig.DEBUG) {
                        composable(ROUTE_SESSION_PHOTOS) {
                            SessionPhotosScreen(
                                scanSessionStore = container.scanSessionStore,
                                onBack = { navController.popBackStack() },
                                onSessionDiscarded = {
                                    pendingResumeSession = null
                                    viewModel.refreshUnfinishedSession()
                                    navController.popBackStack(ROUTE_HOME, inclusive = false)
                                },
                                onEditCrop = { sid, pid ->
                                    navController.navigate("crop/$sid/$pid")
                                },
                            )
                        }
                        composable(ROUTE_LOOKBOOK) {
                            LookBookScreen(
                                onClose = { navController.popBackStack() },
                                onOpenBenchmark = { navController.navigate(ROUTE_BENCHMARK) },
                                onTriggerTestCrash = {
                                    throw IllegalStateException("SMscanner debug test crash")
                                },
                            )
                        }
                        composable(ROUTE_BENCHMARK) {
                            BenchmarkScreen(
                                onClose = { navController.popBackStack() },
                                onExportCsv = { csv -> sharePlainText(getString(R.string.benchmark_csv_subject), csv) },
                            )
                        }
                    }
                }

                val pendingCrash = state.pendingCrashReport
                val unfinished = state.unfinishedSession
                if (pendingCrash != null) {
                    CrashReportDialog(
                        onDismiss = { viewModel.dismissCrashReport() },
                        onSend = {
                            viewModel.dismissCrashReport()
                            shareCrashReport(pendingCrash)
                        },
                    )
                } else if (state.showUnfinishedPrompt && unfinished != null && currentRoute == ROUTE_HOME) {
                    HoloDialog(
                        title = stringResource(R.string.unfinished_scan_title),
                        onDismissRequest = { viewModel.dismissUnfinishedPrompt() },
                        negativeText = stringResource(R.string.unfinished_scan_discard),
                        onNegative = { viewModel.discardUnfinishedSession() },
                        positiveText = stringResource(R.string.unfinished_scan_continue),
                        onPositive = {
                            pendingResumeSession = unfinished
                            viewModel.dismissUnfinishedPrompt()
                            navController.navigate(ROUTE_CAMERA)
                        },
                    ) {
                        BasicText(
                            text = stringResource(R.string.unfinished_scan_body, unfinished.pages.size),
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = HoloTheme.colors.text,
                            ),
                        )
                    }
                }
                val docToUnlock = pendingLockedDoc
                val showAppLockGate = state.settings.lockOn && lockState.hasPin && appLockRequired.value &&
                    currentRoute != ROUTE_OPENING && currentRoute != ROUTE_WELCOME &&
                    currentRoute != ROUTE_SET_PIN && currentRoute != ROUTE_RECOVERY_CODE

                if (showAppLockGate) {
                    LockScreenOverlay(
                        subtitle = null,
                        allowFingerprint = state.settings.fingerprint,
                        appLockStore = container.appLockStore,
                        onUnlocked = { appLockRequired.value = false },
                        onForgotPinVerified = {
                            appLockRequired.value = false
                            setPinIsChanging = true
                            navController.navigate(ROUTE_SET_PIN)
                        },
                    )
                } else if (docToUnlock != null) {
                    LockScreenOverlay(
                        subtitle = stringResource(R.string.lock_unlock_doc, docToUnlock.name),
                        allowFingerprint = state.settings.fingerprint,
                        appLockStore = container.appLockStore,
                        onUnlocked = {
                            val act = pendingUnlockAction
                            pendingLockedDoc = null
                            pendingUnlockAction = null
                            act?.invoke()
                        },
                        onForgotPinVerified = {
                            pendingLockedDoc = null
                            pendingUnlockAction = null
                            setPinIsChanging = true
                            navController.navigate(ROUTE_SET_PIN)
                        },
                        onCancelDocUnlock = {
                            pendingLockedDoc = null
                            pendingUnlockAction = null
                        },
                    )
                }

                // Block 19 Scan tools result overlays (QR Result, QR History, ID Card, Book Split, Collage)
                var qrHistoryVersion by remember { mutableIntStateOf(0) }
                val qrHistoryList = remember(qrHistoryVersion, showQrHistoryOverlay.value, activeQrRaw.value) {
                    container.qrHistoryStore.list()
                }

                if (showQrHistoryOverlay.value) {
                    QrHistoryScreen(
                        entries = qrHistoryList,
                        onBack = { showQrHistoryOverlay.value = false },
                        onOpenEntry = { entry ->
                            showQrHistoryOverlay.value = false
                            activeQrRaw.value = entry.raw
                        },
                        onDeleteEntry = { id ->
                            container.qrHistoryStore.delete(id)
                            qrHistoryVersion++
                        },
                        onClearAll = {
                            container.qrHistoryStore.clearAll()
                            qrHistoryVersion++
                        },
                    )
                } else if (activeQrRaw.value != null) {
                    QrResultScreen(
                        rawContent = activeQrRaw.value!!,
                        historyCount = qrHistoryList.size,
                        onBack = { activeQrRaw.value = null },
                        onScanAnother = {
                            activeQrRaw.value = null
                            pendingCameraMode.value = CameraScanMode.QR_CODE
                            navController.navigate(ROUTE_CAMERA)
                        },
                        onOpenHistory = { showQrHistoryOverlay.value = true },
                    )
                }

                val idFiles = activeIdCardFiles.value
                if (idFiles != null) {
                    val frontBmp = remember(idFiles.first) { ImageOrientation.decodeThumbnail(idFiles.first, 1400) }
                    val backBmp = remember(idFiles.second) { idFiles.second?.let { ImageOrientation.decodeThumbnail(it, 1400) } }
                    if (frontBmp != null) {
                        IdCardResultScreen(
                            frontBitmap = frontBmp,
                            backBitmap = backBmp,
                            onBack = { activeIdCardFiles.value = null },
                            onRetakeBack = {
                                activeIdCardFiles.value = null
                                pendingCameraMode.value = CameraScanMode.ID_CARD
                                navController.navigate(ROUTE_CAMERA)
                            },
                            onSave = { onePage ->
                                scope.launch {
                                    val bmps = if (onePage) {
                                        listOf(
                                            io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine
                                                .renderIdCardOnePageA4(frontBmp, backBmp),
                                        )
                                    } else {
                                        listOfNotNull(frontBmp, backBmp)
                                    }
                                    val dateStr = java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.US).format(java.util.Date())
                                    val docId = io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine
                                        .saveBitmapsAsDocument(
                                            context = this@MainActivity,
                                            container = container,
                                            bitmaps = bmps,
                                            docName = "ID Card $dateStr",
                                            kind = "ID_CARD",
                                            autoTagName = "ID Card",
                                        )
                                    activeIdCardFiles.value = null
                                    navController.navigate("document/$docId")
                                }
                            },
                        )
                    }
                }

                val bookSpreads = activeBookSpreads.value
                if (bookSpreads != null && bookSpreads.isNotEmpty()) {
                    BookSplitScreen(
                        spreads = bookSpreads,
                        onBack = {
                            activeBookSpreads.value = null
                            activeBookOrigFiles = emptyList()
                        },
                        onCropSpread = { idx, currentBmp ->
                            scope.launch {
                                val (sid, pid) = withContext(Dispatchers.IO) {
                                    val tempSession = container.scanSessionStore.createNewSession()
                                    val (pageId, destFile) = container.scanSessionStore.newPageFile(tempSession.sessionId)
                                    val origFile = activeBookOrigFiles.getOrNull(idx)
                                    if (origFile != null && origFile.exists()) {
                                        origFile.copyTo(destFile, overwrite = true)
                                    } else {
                                        java.io.FileOutputStream(destFile).use {
                                            currentBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 94, it)
                                        }
                                    }
                                    val edgeRes = ImageOrientation.decodeThumbnail(destFile, 1000)?.let { thumb ->
                                        try {
                                            val r = container.edgeFinder.findEdges(thumb, workLongSide = 1000)
                                            val q = r.quad
                                            if (q != null) {
                                                val w = thumb.width.toFloat().coerceAtLeast(1f)
                                                val h = thumb.height.toFloat().coerceAtLeast(1f)
                                                listOf(
                                                    (q.tl.x / w).coerceIn(0f, 1f), (q.tl.y / h).coerceIn(0f, 1f),
                                                    (q.tr.x / w).coerceIn(0f, 1f), (q.tr.y / h).coerceIn(0f, 1f),
                                                    (q.br.x / w).coerceIn(0f, 1f), (q.br.y / h).coerceIn(0f, 1f),
                                                    (q.bl.x / w).coerceIn(0f, 1f), (q.bl.y / h).coerceIn(0f, 1f),
                                                )
                                            } else {
                                                null
                                            }
                                        } finally {
                                            thumb.recycle()
                                        }
                                    }
                                    container.scanSessionStore.addPage(
                                        tempSession,
                                        io.github.syedmsidsm.smscanner.data.files.ScanSessionPage(
                                            id = pageId,
                                            fileName = destFile.name,
                                            capturedAt = System.currentTimeMillis(),
                                            blurry = false,
                                            corners = edgeRes,
                                            edgeConfidence = if (edgeRes != null) 0.9f else 0f,
                                            unsure = edgeRes == null,
                                        ),
                                    )
                                    tempSession.sessionId to pageId
                                }
                                hiddenBookSpreadsForCrop = bookSpreads
                                pendingBookCropSessionId = sid
                                pendingBookCropIndex = idx
                                activeBookSpreads.value = null
                                navController.navigate("crop/$sid/$pid")
                            }
                        },
                        onContinue = { adjustedSpreads, folds, rtl ->
                            scope.launch {
                                val pages = withContext(Dispatchers.IO) {
                                    adjustedSpreads.flatMapIndexed { idx, spread ->
                                        val (p1, p2) = io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine
                                            .splitBookSpread(spread, folds.getOrElse(idx) { 0.5f }, rtl)
                                        listOf(p1, p2)
                                    }
                                }
                                val dateStr = java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.US).format(java.util.Date())
                                val docId = io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine
                                    .saveBitmapsAsDocument(
                                        context = this@MainActivity,
                                        container = container,
                                        bitmaps = pages,
                                        docName = "Book $dateStr",
                                        kind = "BOOK",
                                    )
                                activeBookSpreads.value = null
                                navController.navigate("document/$docId")
                            }
                        },
                    )
                }

                val collageBmps = activeCollageBitmaps.value
                if (collageBmps != null && collageBmps.isNotEmpty()) {
                    CollageScreen(
                        initialBitmaps = collageBmps,
                        onBack = { activeCollageBitmaps.value = null },
                        onMakeCollage = { renderedBmp, pageSize ->
                            scope.launch {
                                val dateStr = java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.US).format(java.util.Date())
                                val docId = io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine
                                    .saveBitmapsAsDocument(
                                        context = this@MainActivity,
                                        container = container,
                                        bitmaps = listOf(renderedBmp),
                                        docName = "Collage $dateStr",
                                        kind = "COLLAGE",
                                        pageSizeOverride = pageSize,
                                    )
                                activeCollageBitmaps.value = null
                                navController.navigate("document/$docId")
                            }
                        },
                    )
                }

                // Block 20 Translate dialogs (Translate to -> Download pack -> Translating progress)
                val tDoc = translateOrigDoc
                val tTarget = translateTargetLang
                if (tDoc != null && translateRunning && tTarget != null) {
                    io.github.syedmsidsm.smscanner.ui.screens.translate.TranslatingProgressDialog(
                        sourceLang = translateSourceLang,
                        targetLang = tTarget,
                        donePages = translateDonePages,
                        totalPages = translateOrigPages.size,
                        onCancel = { clearTranslateState() },
                    )
                } else if (tDoc != null && translateMissingPacks.isNotEmpty() && tTarget != null) {
                    io.github.syedmsidsm.smscanner.ui.screens.translate.DownloadLanguagePackDialog(
                        missingLanguages = translateMissingPacks,
                        wifiOnly = state.settings.translateWifiOnly,
                        isDownloading = translateDownloadingPacks,
                        onWifiOnlyChange = { wifi ->
                            scope.launch { container.settingsRepository.setTranslateWifiOnly(wifi) }
                        },
                        onDismiss = { clearTranslateState() },
                        onConfirmDownload = {
                            translateDownloadingPacks = true
                            val packsToGet = translateMissingPacks
                            translateJob?.cancel()
                            translateJob = scope.launch {
                                try {
                                    var allOk = true
                                    for (lang in packsToGet) {
                                        val r = container.translator.downloadLanguage(lang, wifiOnly = state.settings.translateWifiOnly)
                                        if (r.isFailure) {
                                            allOk = false
                                            break
                                        }
                                    }
                                    translateDownloadingPacks = false
                                    if (allOk) {
                                        translateMissingPacks = emptyList()
                                        runTranslationNow(tDoc, translateOrigPages, translateSourceLang, tTarget)
                                    } else {
                                        android.widget.Toast.makeText(
                                            this@MainActivity,
                                            R.string.translate_dl_failed,
                                            android.widget.Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                } catch (_: kotlinx.coroutines.CancellationException) {
                                    translateDownloadingPacks = false
                                }
                            }
                        },
                    )
                } else if (tDoc != null) {
                    io.github.syedmsidsm.smscanner.ui.screens.translate.TranslateToDialog(
                        sourceLang = translateSourceLang,
                        pageCount = translateOrigPages.size,
                        onSourceLangChange = { translateSourceLang = it },
                        onDismiss = { clearTranslateState() },
                        onTranslate = { chosenTarget ->
                            translateTargetLang = chosenTarget
                            scope.launch {
                                val downloaded = container.translator.downloadedLanguages()
                                val missing = io.github.syedmsidsm.smscanner.domain.translate.TranslationEngine
                                    .requiredPacks(translateSourceLang, chosenTarget)
                                    .filterNot { it in downloaded }
                                if (missing.isNotEmpty()) {
                                    translateMissingPacks = missing
                                } else {
                                    runTranslationNow(tDoc, translateOrigPages, translateSourceLang, chosenTarget)
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun shareCrashReport(reportText: String) {
        sharePlainText(getString(R.string.crash_share_subject), reportText)
    }

    private fun sharePlainText(subject: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(sendIntent, subject))
    }

    companion object {
        const val EXTRA_OPEN_DOCUMENT_ID = "open_document_id"
        private const val ROUTE_OPENING = "opening"
        private const val ROUTE_WELCOME = "welcome"
        private const val ROUTE_HOME = "home"
        private const val ROUTE_TOOLS = "tools"
        private const val ROUTE_CAMERA = "camera"
        private const val ROUTE_CROP = "crop/{sessionId}/{pageId}"
        private const val ROUTE_REVIEW = "review/{sessionId}"
        private const val ROUTE_DOCUMENT = "document/{docId}"
        private const val ROUTE_PAGE_EDITOR = "page_editor/{docId}"
        private const val ROUTE_TEXT_VIEW = "text_view/{docId}"
        private const val ROUTE_PAGE_VIEWER = "page_viewer/{docId}/{pageIndex}"
        private const val ROUTE_MANAGE_TAGS = "manage_tags"
        private const val ROUTE_RECYCLE_BIN = "recycle_bin"
        private const val ROUTE_SETTINGS = "settings"
        private const val ROUTE_SETTINGS_CAMERA = "settings/camera"
        private const val ROUTE_SETTINGS_READING = "settings/reading"
        private const val ROUTE_SETTINGS_DOCUMENTS = "settings/documents"
        private const val ROUTE_SETTINGS_BACKUP = "settings/backup"
        private const val ROUTE_SETTINGS_AUTO_BACKUP = "settings/backup/auto"
        private const val ROUTE_SETTINGS_APPLOCK = "settings/applock"
        private const val ROUTE_SETTINGS_ONLINE = "settings/online"
        private const val ROUTE_SET_PIN = "lock/set_pin"
        private const val ROUTE_RECOVERY_CODE = "lock/recovery_code"
        private const val ROUTE_ABOUT = "settings/about"
        private const val ROUTE_SESSION_PHOTOS = "session_photos"
        private const val ROUTE_LOOKBOOK = "lookbook"
        private const val ROUTE_BENCHMARK = "benchmark"
    }
}
