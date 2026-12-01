package io.github.syedmsidsm.smscanner.ui.screens.camera

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaActionSound
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Size
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.Surface
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.files.ScanSession
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.files.ScanSessionStore
import io.github.syedmsidsm.smscanner.data.settings.AppSettings
import io.github.syedmsidsm.smscanner.data.settings.CropScreenMode
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.data.settings.SettingsRepository
import io.github.syedmsidsm.smscanner.domain.scan.CaptureGuidance
import io.github.syedmsidsm.smscanner.domain.scan.CropGeometry
import io.github.syedmsidsm.smscanner.domain.scan.DocAlignerEdgeFinder
import io.github.syedmsidsm.smscanner.domain.scan.EdgeFinder
import io.github.syedmsidsm.smscanner.domain.scan.EdgeResult
import io.github.syedmsidsm.smscanner.domain.scan.GuidanceHint
import io.github.syedmsidsm.smscanner.domain.scan.GuidanceState
import io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation
import io.github.syedmsidsm.smscanner.domain.scan.OpenCvEdgeFinder
import io.github.syedmsidsm.smscanner.domain.scan.PerspectiveWarper
import io.github.syedmsidsm.smscanner.domain.scan.Quad
import io.github.syedmsidsm.smscanner.domain.scan.QuadPoint
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CameraScanMode { BOOK, TO_TEXT, DOCS, ID_CARD, QR_CODE }

private enum class FlashOption { AUTO, ON, OFF, TORCH }
private enum class CameraMenu { FLASH, PHOTO_SIZE, FILTER, SETTINGS }

private val CameraActiveGreen = Color(0xFF1DB97F)
private val CameraBadgeGreen = Color(0xFF0F7A55)
private val CameraAmberDot = Color(0xFFF0A020)

/**
 * Full-screen Camera matching 02 Camera boards 1–4 and SPEC Block 2.
 */
@Composable
fun CameraScreen(
    settings: AppSettings,
    settingsRepository: SettingsRepository,
    scanSessionStore: ScanSessionStore,
    initialSession: ScanSession?,
    volumeShutterTrigger: Int,
    onClose: () -> Unit,
    onOpenSessionPhotos: (String) -> Unit,
    onOpenCrop: (sessionId: String, pageId: String) -> Unit = { _, _ -> },
    retakePageId: String? = null,
    onRetakeDone: (sessionId: String) -> Unit = {},
    onCancelRetake: (sessionId: String) -> Unit = {},
    sharedEdgeFinder: DocAlignerEdgeFinder? = null,
    initialMode: CameraScanMode = CameraScanMode.DOCS,
    onQrScanned: (raw: String, source: String) -> Unit = { _, _ -> },
    onToTextCaptured: (photoFile: File) -> Unit = {},
    onIdCardCaptured: (frontFile: File, backFile: File?) -> Unit = { _, _ -> },
    onBookSpreadsCaptured: (spreadFiles: List<Pair<File, File>>) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Lock screen to portrait while on camera; rotate icons & capture EXIF with device orientation
    DisposableEffect(Unit) {
        val activity = context as? Activity
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var surfaceRotation by remember { mutableIntStateOf(Surface.ROTATION_0) }
    var targetIconRotation by remember { mutableFloatStateOf(0f) }
    val animatedIconRotation by animateFloatAsState(targetValue = targetIconRotation, label = "iconRot")

    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                // ±15° hysteresis deadband around 45°/135°/225°/315° stops landscape/portrait flicker when tilted flat over a book
                when {
                    orientation >= 330 || orientation < 30 -> {
                        surfaceRotation = Surface.ROTATION_0
                        targetIconRotation = 0f
                    }
                    orientation in 60 until 120 -> {
                        surfaceRotation = Surface.ROTATION_270
                        targetIconRotation = -90f
                    }
                    orientation in 150 until 210 -> {
                        surfaceRotation = Surface.ROTATION_180
                        targetIconRotation = 180f
                    }
                    orientation in 240 until 300 -> {
                        surfaceRotation = Surface.ROTATION_90
                        targetIconRotation = 90f
                    }
                }
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
        onDispose { listener.disable() }
    }

    // Camera permission state
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var hasRequestedPermission by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !hasRequestedPermission) {
            hasRequestedPermission = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasCameraPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Reuse pre-warmed app-wide DocAligner singleton so opening Camera never reloads the ONNX model
    val edgeFinder = sharedEdgeFinder ?: remember(context) { DocAlignerEdgeFinder(context.applicationContext) }
    LaunchedEffect(edgeFinder) {
        withContext(Dispatchers.IO) { edgeFinder.warmUp() }
    }
    val qualityAnalyzer = remember { OpenCvEdgeFinder() }
    var activeSessionId by rememberSaveable { mutableStateOf(initialSession?.sessionId) }
    var session by remember { mutableStateOf(initialSession) }
    var lastThumbBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var activeMode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    val activeModeRef = remember { java.util.concurrent.atomic.AtomicReference(activeMode) }
    activeModeRef.set(activeMode)
    var idCardFrontPath by rememberSaveable { mutableStateOf<String?>(null) }
    val qrFiredRef = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    var lastQrScanMs by remember { mutableLongStateOf(0L) }
    var isReadingText by remember { mutableStateOf(false) }

    LaunchedEffect(activeMode) {
        qrFiredRef.set(false)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        qrFiredRef.set(false)
    }

    // Reload session whenever returning to Camera from CropScreen or ReviewScreen (activeSessionId survives back-stack disposal)
    LaunchedEffect(activeSessionId) {
        val id = activeSessionId ?: return@LaunchedEffect
        val reloaded = withContext(Dispatchers.IO) { scanSessionStore.loadSession(id) }
        if (reloaded != null) session = reloaded
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val id = activeSessionId ?: session?.sessionId
        if (id != null) {
            scope.launch {
                val reloaded = withContext(Dispatchers.IO) { scanSessionStore.loadSession(id) }
                if (reloaded != null) session = reloaded
            }
        }
    }

    LaunchedEffect(session?.pages?.lastOrNull()?.let { it.croppedFileName ?: it.fileName }) {
        val s = session
        val last = s?.pages?.lastOrNull()
        lastThumbBitmap = if (s != null && last != null) {
            val displayFile = last.croppedFileName ?: last.fileName
            withContext(Dispatchers.IO) {
                ImageOrientation.decodeThumbnail(scanSessionStore.pageFile(s.sessionId, displayFile), 240)
            }
        } else {
            null
        }
    }

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (activeMode == CameraScanMode.QR_CODE) {
            scope.launch {
                val uri = uris.first()
                val decoded = withContext(Dispatchers.IO) {
                    val tmp = File(context.cacheDir, "qr_import_${System.currentTimeMillis()}.jpg")
                    try {
                        if (ImageOrientation.copyUriToUprightJpeg(context.contentResolver, uri, tmp)) {
                            val bmp = ImageOrientation.decodeThumbnail(tmp, 2000)
                            bmp?.let {
                                try {
                                    io.github.syedmsidsm.smscanner.domain.scantools.QrDecoder.decodeFromBitmap(it)
                                } finally {
                                    it.recycle()
                                }
                            }
                        } else {
                            null
                        }
                    } finally {
                        tmp.delete()
                    }
                }
                if (!decoded.isNullOrBlank()) {
                    onQrScanned(decoded, "from a picture")
                } else {
                    android.widget.Toast.makeText(
                        context,
                        R.string.scan_qr_not_found,
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            return
        }
        scope.launch {
            isCapturing = true
            try {
                var current = session ?: withContext(Dispatchers.IO) { scanSessionStore.createNewSession() }
                activeSessionId = current.sessionId
                for (uri in uris) {
                    val (pageId, destFile) = withContext(Dispatchers.IO) {
                        scanSessionStore.newPageFile(current.sessionId)
                    }
                    val ok = ImageOrientation.copyUriToUprightJpeg(context.contentResolver, uri, destFile)
                    if (ok) {
                        val (normCorners, conf, unsure) = withContext(Dispatchers.IO) {
                            detectNormalizedCorners(edgeFinder, destFile)
                        }
                        current = withContext(Dispatchers.IO) {
                            scanSessionStore.addPage(
                                current,
                                ScanSessionPage(
                                    id = pageId,
                                    fileName = destFile.name,
                                    capturedAt = System.currentTimeMillis(),
                                    blurry = false,
                                    corners = normCorners,
                                    edgeConfidence = conf,
                                    unsure = unsure,
                                ),
                            )
                        }
                    }
                }
                session = current
            } finally {
                isCapturing = false
            }
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris -> importUris(uris) }

    val filesPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        val firstPdf = uris.firstOrNull { uri ->
            val mime = context.contentResolver.getType(uri)
            mime == "application/pdf" || uri.toString().endsWith(".pdf", ignoreCase = true)
        }
        if (firstPdf != null) {
            if (activeMode == CameraScanMode.QR_CODE) {
                scope.launch {
                    val decoded = withContext(Dispatchers.IO) {
                        val tmpPdf = File(context.cacheDir, "qr_pdf_${System.currentTimeMillis()}.pdf")
                        try {
                            context.contentResolver.openInputStream(firstPdf)?.use { input ->
                                tmpPdf.outputStream().use { out -> input.copyTo(out) }
                            }
                            if (!tmpPdf.exists() || tmpPdf.length() == 0L) return@withContext null
                            android.os.ParcelFileDescriptor.open(tmpPdf, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                                android.graphics.pdf.PdfRenderer(pfd).use { renderer ->
                                    val count = renderer.pageCount.coerceAtMost(5)
                                    for (i in 0 until count) {
                                        renderer.openPage(i).use { page ->
                                            val scale = (2000f / maxOf(page.width, page.height).coerceAtLeast(1)).coerceIn(1f, 3f)
                                            val bw = (page.width * scale).roundToInt().coerceAtLeast(200)
                                            val bh = (page.height * scale).roundToInt().coerceAtLeast(200)
                                            val bmp = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888)
                                            try {
                                                android.graphics.Canvas(bmp).drawColor(android.graphics.Color.WHITE)
                                                page.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                                val hit = io.github.syedmsidsm.smscanner.domain.scantools.QrDecoder.decodeFromBitmap(bmp)
                                                if (!hit.isNullOrBlank()) return@withContext hit
                                            } finally {
                                                bmp.recycle()
                                            }
                                        }
                                    }
                                    null
                                }
                            }
                        } catch (_: Exception) {
                            null
                        } finally {
                            tmpPdf.delete()
                        }
                    }
                    if (!decoded.isNullOrBlank()) {
                        onQrScanned(decoded, "from a PDF")
                    } else {
                        android.widget.Toast.makeText(context, R.string.scan_qr_not_found, android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            } else {
                val viewIntent = Intent(
                    context,
                    io.github.syedmsidsm.smscanner.ui.screens.viewer.FileViewerActivity::class.java,
                ).apply {
                    action = Intent.ACTION_VIEW
                    setDataAndType(firstPdf, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(viewIntent)
            }
        } else {
            importUris(uris)
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionOffScreen(
            onClose = onClose,
            onOpenSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                context.startActivity(intent)
            },
            onImportGallery = {
                galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        return
    }

    // Camera controls & state (query camera sizes & load shutter sound off the main thread)
    var availableSizes by remember { mutableStateOf<List<Size>>(emptyList()) }
    var selectedSize by remember { mutableStateOf<Size?>(null) }
    LaunchedEffect(context) {
        val sizes = withContext(Dispatchers.IO) { queryBackCameraPhotoSizes(context) }
        availableSizes = sizes
        if (selectedSize == null) selectedSize = sizes.firstOrNull()
    }
    var flashOption by remember { mutableStateOf(FlashOption.AUTO) }
    var openMenu by remember { mutableStateOf<CameraMenu?>(null) }
    var guidanceHint by remember { mutableStateOf(GuidanceHint.SEARCHING) }
    var liveQuad by remember { mutableStateOf<Quad?>(null) }
    var liveFrameAspect by remember { mutableFloatStateOf(3f / 4f) }
    var steadyProgress by remember { mutableFloatStateOf(0f) }
    var autoCaptureSeq by remember { mutableIntStateOf(0) }
    var lastFrameBlurry by remember { mutableStateOf(false) }
    var focusRingOffset by remember { mutableStateOf<Offset?>(null) }
    var focusRingSeq by remember { mutableLongStateOf(0L) }

    val autoShutterLatest by rememberUpdatedState(settings.autoShutter)
    val isCapturingLatest by rememberUpdatedState(isCapturing)
    val openMenuLatest by rememberUpdatedState(openMenu)

    LaunchedEffect(focusRingSeq) {
        if (focusRingOffset != null) {
            delay(750)
            focusRingOffset = null
        }
    }

    val sound = remember { MediaActionSound() }
    LaunchedEffect(sound) {
        withContext(Dispatchers.IO) { runCatching { sound.load(MediaActionSound.SHUTTER_CLICK) } }
    }
    DisposableEffect(Unit) {
        onDispose { sound.release() }
    }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    // Turn off torch whenever leaving camera (SPEC Block 2 step 5)
    DisposableEffect(Unit) {
        onDispose {
            cameraRef?.cameraControl?.enableTorch(false)
        }
    }

    // Sync flash/torch mode to active CameraX use cases
    LaunchedEffect(flashOption, cameraRef, imageCaptureRef) {
        val cam = cameraRef
        val ic = imageCaptureRef
        if (flashOption == FlashOption.TORCH) {
            ic?.flashMode = ImageCapture.FLASH_MODE_OFF
            cam?.cameraControl?.enableTorch(true)
        } else {
            cam?.cameraControl?.enableTorch(false)
            ic?.flashMode = when (flashOption) {
                FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
                FlashOption.ON -> ImageCapture.FLASH_MODE_ON
                FlashOption.OFF, FlashOption.TORCH -> ImageCapture.FLASH_MODE_OFF
            }
        }
    }

    // Sync targetRotation on device rotation
    LaunchedEffect(surfaceRotation, imageCaptureRef) {
        imageCaptureRef?.targetRotation = surfaceRotation
    }

    // Bind CameraX whenever previewView or selectedSize changes
    LaunchedEffect(previewViewRef, selectedSize) {
        val previewView = previewViewRef ?: return@LaunchedEffect
        val provider = withContext(Dispatchers.IO) {
            ProcessCameraProvider.getInstance(context).get()
        }
        val preview = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build(),
            )
            .build()
            .also { it.surfaceProvider = previewView.surfaceProvider }

        val captureSelector = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .apply {
                selectedSize?.let {
                    setResolutionStrategy(
                        ResolutionStrategy(it, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    )
                }
            }
            .build()

        val imageCapture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setResolutionSelector(captureSelector)
            .setTargetRotation(surfaceRotation)
            .build()

        var lastAnalyzeMs = 0L
        var guidanceState = GuidanceState()
        var smoothedQuad: Quad? = null
        var pendingJumpQuad: Quad? = null
        val imageAnalysis = ImageAnalysis.Builder()
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                    )
                    .build(),
            )
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { analysis ->
                analysis.setAnalyzer(analysisExecutor) { proxy ->
                    try {
                        val now = System.currentTimeMillis()
                        if (now - lastAnalyzeMs >= 50L) {
                            lastAnalyzeMs = now
                            val plane = proxy.planes.firstOrNull()
                            if (plane != null) {
                                if (activeModeRef.get() == CameraScanMode.QR_CODE) {
                                    if (!qrFiredRef.get() && now - lastQrScanMs >= 160L) {
                                        lastQrScanMs = now
                                        val decoded = io.github.syedmsidsm.smscanner.domain.scantools.QrDecoder
                                            .decodeFromRgbaBuffer(plane.buffer, proxy.width, proxy.height, plane.rowStride)
                                        if (!decoded.isNullOrBlank() && qrFiredRef.compareAndSet(false, true)) {
                                            ContextCompat.getMainExecutor(context).execute { onQrScanned(decoded, "camera") }
                                        }
                                    }
                                    return@setAnalyzer
                                }
                                val quality = qualityAnalyzer.analyzeRgbaQuality(
                                    rgbaBuffer = plane.buffer,
                                    width = proxy.width,
                                    height = proxy.height,
                                    rowStride = plane.rowStride,
                                )
                                val edgeRes = edgeFinder.findEdgesRgba(
                                    rgbaBuffer = plane.buffer,
                                    width = proxy.width,
                                    height = proxy.height,
                                    rowStride = plane.rowStride,
                                    rotationDegrees = proxy.imageInfo.rotationDegrees,
                                )
                                val frameAspectUpdate = if (edgeRes.frameWidth > 0 && edgeRes.frameHeight > 0) {
                                    edgeRes.frameWidth.toFloat() / edgeRes.frameHeight.toFloat()
                                } else {
                                    null
                                }
                                val rawQuad = edgeRes.quad
                                val nextSmoothed = when {
                                    rawQuad != null && smoothedQuad != null -> {
                                        val prev = smoothedQuad!!
                                        val maxDelta = maxQuadDelta(prev, rawQuad)
                                        when {
                                            // Deadband: ignore tiny sub-percent noise (slightly wider in Book/landscape for steady spine tracking)
                                            maxDelta < (if (activeMode == CameraScanMode.BOOK) 0.015f else 0.008f) -> {
                                                pendingJumpQuad = null
                                                prev
                                            }
                                            // Reject 1-frame outlier glitches: require 2 consecutive agreeing frames
                                            maxDelta > 0.14f -> {
                                                val cand = pendingJumpQuad
                                                if (cand != null && maxQuadDelta(cand, rawQuad) < 0.08f) {
                                                    pendingJumpQuad = null
                                                    smoothQuad(prev, rawQuad, alpha = 0.35f)
                                                } else {
                                                    pendingJumpQuad = rawQuad
                                                    prev
                                                }
                                            }
                                            else -> {
                                                pendingJumpQuad = null
                                                val alpha = when {
                                                    activeMode == CameraScanMode.BOOK -> 0.18f
                                                    maxDelta > 0.04f -> 0.36f
                                                    else -> 0.22f
                                                }
                                                smoothQuad(prev, rawQuad, alpha = alpha)
                                            }
                                        }
                                    }
                                    rawQuad != null -> {
                                        pendingJumpQuad = null
                                        rawQuad
                                    }
                                    else -> {
                                        pendingJumpQuad = null
                                        smoothedQuad
                                    }
                                }
                                val scaledForGuidance = rawQuad?.let { scaleQuad(it, 1000f, 1000f) }
                                val decision = CaptureGuidance.update(
                                    state = guidanceState,
                                    quad = scaledForGuidance,
                                    frameW = 1000,
                                    frameH = 1000,
                                    nowMs = now,
                                    autoShutterEnabled = autoShutterLatest && !isCapturingLatest && openMenuLatest == null &&
                                        (activeMode == CameraScanMode.DOCS || activeMode == CameraScanMode.TO_TEXT),
                                    quality = quality,
                                    confidence = edgeRes.confidence,
                                )
                                guidanceState = decision.state
                                if (rawQuad == null && decision.state.quad == null) {
                                    smoothedQuad = null
                                    pendingJumpQuad = null
                                } else {
                                    smoothedQuad = nextSmoothed
                                }
                                val uiQuad = smoothedQuad
                                val uiBlurry = quality.sharpness < CaptureGuidance.BLUR_SHARPNESS_THRESHOLD
                                val uiHint = decision.state.hint
                                val uiSteady = decision.steadyProgress
                                val uiCapture = decision.shouldCapture
                                mainHandler.post {
                                    if (frameAspectUpdate != null) liveFrameAspect = frameAspectUpdate
                                    lastFrameBlurry = uiBlurry
                                    liveQuad = uiQuad
                                    guidanceHint = uiHint
                                    steadyProgress = uiSteady
                                    if (uiCapture) autoCaptureSeq++
                                }
                            }
                        }
                    } finally {
                        proxy.close()
                    }
                }
            }

        provider.unbindAll()
        val camera = provider.bindToLifecycle(
            lifecycleOwner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            imageCapture,
            imageAnalysis,
        )
        cameraRef = camera
        imageCaptureRef = imageCapture
    }

    fun takePhoto() {
        val ic = imageCaptureRef ?: return
        if (isCapturing) return
        isCapturing = true
        if (settings.shutterSound) {
            runCatching { sound.play(MediaActionSound.SHUTTER_CLICK) }
        }
        val blurryNow = lastFrameBlurry
        val liveQuadSnapshot = liveQuad
        scope.launch {
            val current = session ?: withContext(Dispatchers.IO) { scanSessionStore.createNewSession() }
            activeSessionId = current.sessionId
            if (session == null) session = current
            val (pageId, destFile) = withContext(Dispatchers.IO) {
                scanSessionStore.newPageFile(current.sessionId)
            }
            val outputOptions = ImageCapture.OutputFileOptions.Builder(destFile).build()
            ic.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        scope.launch {
                            try {
                                ImageOrientation.bakeUprightJpeg(destFile)
                                if (activeMode == CameraScanMode.QR_CODE) {
                                    val decoded = withContext(Dispatchers.IO) {
                                        val bmp = ImageOrientation.decodeThumbnail(destFile, 1400)
                                        try {
                                            bmp?.let { io.github.syedmsidsm.smscanner.domain.scantools.QrDecoder.decodeFromBitmap(it) }
                                        } finally {
                                            bmp?.recycle()
                                            destFile.delete()
                                        }
                                    }
                                    if (!decoded.isNullOrBlank()) {
                                        qrFiredRef.set(true)
                                        onQrScanned(decoded, "camera")
                                    } else {
                                        android.widget.Toast.makeText(context, R.string.scan_qr_not_found, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                    return@launch
                                }
                                if (activeMode == CameraScanMode.TO_TEXT) {
                                    isReadingText = true
                                    val (rawC, _, rawU) = withContext(Dispatchers.IO) {
                                        detectNormalizedCorners(edgeFinder, destFile)
                                    }
                                    val useLive = (rawC == null || rawU) &&
                                        liveQuadSnapshot != null &&
                                        !CropGeometry.isCrossedOrInvalid(liveQuadSnapshot)
                                    val quad = if (useLive) liveQuadSnapshot else CropGeometry.fromNormalizedList(rawC)
                                    val ocrFile = if (quad != null && !CropGeometry.isCrossedOrInvalid(quad) && !CropGeometry.isFullPhoto(quad)) {
                                        val warped = scanSessionStore.croppedPageFile(current.sessionId, pageId)
                                        val ok = withContext(Dispatchers.IO) { PerspectiveWarper.warpToFile(destFile, warped, quad) }
                                        if (ok) warped else destFile
                                    } else {
                                        destFile
                                    }
                                    onToTextCaptured(ocrFile)
                                    return@launch
                                }
                                if (activeMode == CameraScanMode.ID_CARD) {
                                    withContext(Dispatchers.IO) {
                                        io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine
                                            .cropIdCardToGuideFrame(destFile)
                                    }
                                    val prevFront = idCardFrontPath
                                    if (prevFront == null) {
                                        idCardFrontPath = destFile.absolutePath
                                        android.widget.Toast.makeText(context, R.string.camera_id_front_captured, android.widget.Toast.LENGTH_SHORT).show()
                                    } else {
                                        idCardFrontPath = null
                                        onIdCardCaptured(File(prevFront), destFile)
                                    }
                                    return@launch
                                }
                                if (activeMode == CameraScanMode.BOOK) {
                                    val (rawC, _, rawU) = withContext(Dispatchers.IO) {
                                        detectNormalizedCorners(edgeFinder, destFile)
                                    }
                                    val rotatedLive = liveQuadSnapshot?.let { rotateQuadForSurfaceRotation(it, surfaceRotation) }
                                    val useLive = (rawC == null || rawU) &&
                                        rotatedLive != null &&
                                        !CropGeometry.isCrossedOrInvalid(rotatedLive)
                                    val quad = if (useLive) rotatedLive else CropGeometry.fromNormalizedList(rawC)
                                    val spreadFile = if (quad != null && !CropGeometry.isCrossedOrInvalid(quad) && !CropGeometry.isFullPhoto(quad)) {
                                        val warped = scanSessionStore.croppedPageFile(current.sessionId, pageId)
                                        val ok = withContext(Dispatchers.IO) { PerspectiveWarper.warpToFile(destFile, warped, quad) }
                                        if (ok) warped else destFile
                                    } else {
                                        destFile
                                    }
                                    onBookSpreadsCaptured(listOf(destFile to spreadFile))
                                    return@launch
                                }
                                val (rawCorners, rawConf, rawUnsure) = withContext(Dispatchers.IO) {
                                    detectNormalizedCorners(edgeFinder, destFile)
                                }
                                // Fall back to the locked live green outline if post-capture detection missed or was unsure
                                val useLiveFallback = (rawCorners == null || rawUnsure) &&
                                    liveQuadSnapshot != null &&
                                    !CropGeometry.isCrossedOrInvalid(liveQuadSnapshot)
                                val normCorners = if (useLiveFallback) {
                                    CropGeometry.toNormalizedList(liveQuadSnapshot)
                                } else {
                                    rawCorners
                                }
                                val conf = if (useLiveFallback) maxOf(rawConf, EdgeResult.UNSURE_CONFIDENCE_THRESHOLD) else rawConf
                                val unsure = if (useLiveFallback) false else rawUnsure
                                val shouldOpenCrop = when (settings.cropScreen) {
                                    CropScreenMode.AFTER_EVERY_PHOTO -> true
                                    CropScreenMode.ONLY_WHEN_UNSURE -> unsure
                                    CropScreenMode.NEVER -> false
                                }
                                var croppedName: String? = null
                                if (!shouldOpenCrop && settings.autoCrop) {
                                    val foundQuad = CropGeometry.fromNormalizedList(normCorners)
                                    if (foundQuad != null && !CropGeometry.isCrossedOrInvalid(foundQuad)) {
                                        val cropFile = scanSessionStore.croppedPageFile(current.sessionId, pageId)
                                        if (PerspectiveWarper.warpToFile(destFile, cropFile, foundQuad)) {
                                            croppedName = cropFile.name
                                        }
                                    }
                                }
                                val newPage = ScanSessionPage(
                                    id = pageId,
                                    fileName = destFile.name,
                                    capturedAt = System.currentTimeMillis(),
                                    blurry = blurryNow,
                                    corners = normCorners,
                                    edgeConfidence = conf,
                                    unsure = unsure,
                                    croppedFileName = croppedName,
                                    filter = settings.startFilter,
                                )
                                val updated = withContext(Dispatchers.IO) {
                                    if (retakePageId != null) {
                                        scanSessionStore.replacePage(current, retakePageId, newPage)
                                    } else {
                                        scanSessionStore.addPage(current, newPage)
                                    }
                                }
                                session = updated
                                if (shouldOpenCrop) {
                                    onOpenCrop(updated.sessionId, pageId)
                                } else if (retakePageId != null) {
                                    onRetakeDone(updated.sessionId)
                                }
                            } finally {
                                isCapturing = false
                            }
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        destFile.delete()
                        isCapturing = false
                    }
                },
            )
        }
    }

    // Hardware volume-key shutter trigger (SPEC Block 2 step 6)
    LaunchedEffect(volumeShutterTrigger) {
        if (volumeShutterTrigger > 0 && settings.volumeKeysShoot) {
            takePhoto()
        }
    }

    // Auto-shutter trigger when steady & sharp (SPEC Block 3 step 6)
    LaunchedEffect(autoCaptureSeq) {
        if (autoCaptureSeq > 0 && settings.autoShutter && openMenu == null) {
            takePhoto()
        }
    }

    fun requestExit() {
        val activeSession = session
        if (retakePageId != null && activeSession != null) {
            onCancelRetake(activeSession.sessionId)
            return
        }
        val count = activeSession?.pages?.size ?: 0
        if (count > 0) {
            showDiscardDialog = true
        } else {
            onClose()
        }
    }

    BackHandler {
        when {
            openMenu != null -> openMenu = null
            else -> requestExit()
        }
    }

    val pages = session?.pages.orEmpty()
    val hasBlurryPage = pages.any { it.blurry }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar (76 dp, OKEN order: Flash · Photo size · Filter · Grid · Settings)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .background(Color.Black)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TopBarIconButton(
                    contentDesc = stringResource(R.string.camera_cd_flash),
                    active = openMenu == CameraMenu.FLASH || flashOption == FlashOption.TORCH,
                    rotation = animatedIconRotation,
                    onClick = { openMenu = if (openMenu == CameraMenu.FLASH) null else CameraMenu.FLASH },
                ) { tint -> FlashIcon(option = flashOption, tint = tint) }

                TopBarIconButton(
                    contentDesc = stringResource(R.string.camera_cd_photo_size),
                    active = openMenu == CameraMenu.PHOTO_SIZE,
                    rotation = animatedIconRotation,
                    onClick = { openMenu = if (openMenu == CameraMenu.PHOTO_SIZE) null else CameraMenu.PHOTO_SIZE },
                ) { tint ->
                    Box(
                        modifier = Modifier
                            .border(1.8.dp, tint, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = selectedSize?.let { formatShortMp(it) } ?: "4:3",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = tint,
                            ),
                        )
                    }
                }

                TopBarIconButton(
                    contentDesc = stringResource(R.string.camera_cd_filter),
                    active = openMenu == CameraMenu.FILTER,
                    rotation = animatedIconRotation,
                    onClick = { openMenu = if (openMenu == CameraMenu.FILTER) null else CameraMenu.FILTER },
                ) { tint -> FilterIcon(tint = tint) }

                TopBarIconButton(
                    contentDesc = stringResource(R.string.camera_cd_grid),
                    active = settings.cameraGridOn,
                    rotation = animatedIconRotation,
                    onClick = {
                        openMenu = null
                        scope.launch { settingsRepository.setCameraGridOn(!settings.cameraGridOn) }
                    },
                ) { tint -> GridIcon(tint = tint) }

                TopBarIconButton(
                    contentDesc = stringResource(R.string.camera_cd_settings),
                    active = openMenu == CameraMenu.SETTINGS,
                    rotation = animatedIconRotation,
                    onClick = { openMenu = if (openMenu == CameraMenu.SETTINGS) null else CameraMenu.SETTINGS },
                ) { tint -> SettingsIcon(tint = tint) }
            }

            // Viewfinder area (3:4 preview + grid overlay + tap-to-focus + quality hint)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(3f / 4f),
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                // TextureView (COMPATIBLE) composes smoothly with Compose transitions without black-hole flicker
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                @SuppressLint("ClickableViewAccessibility")
                                setOnTouchListener { v, event ->
                                    if (event.action == MotionEvent.ACTION_UP) {
                                        if (openMenu != null) {
                                            openMenu = null
                                        } else {
                                            val point = meteringPointFactory.createPoint(event.x, event.y)
                                            val action = FocusMeteringAction.Builder(point).build()
                                            cameraRef?.cameraControl?.startFocusAndMetering(action)
                                            focusRingOffset = Offset(event.x, event.y)
                                            focusRingSeq = System.currentTimeMillis()
                                        }
                                        v.performClick()
                                    }
                                    true
                                }
                                previewViewRef = this
                            }
                        },
                    )

                    if (settings.cameraGridOn) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 1.dp.toPx()
                            val lineColor = Color.White.copy(alpha = 0.45f)
                            drawLine(lineColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), stroke)
                            drawLine(lineColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), stroke)
                            drawLine(lineColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), stroke)
                            drawLine(lineColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), stroke)
                        }
                    }

                    // Live 120 Hz interpolated green page outline (Docs, To Text & Book modes)
                    if (activeMode == CameraScanMode.DOCS || activeMode == CameraScanMode.TO_TEXT || activeMode == CameraScanMode.BOOK) {
                        val isLandscapeHeld = surfaceRotation == Surface.ROTATION_90 || surfaceRotation == Surface.ROTATION_270
                        liveQuad?.let { q ->
                            val animSpec = tween<Offset>(durationMillis = 90)
                            val animTl by animateOffsetAsState(Offset(q.tl.x, q.tl.y), animationSpec = animSpec, label = "tl")
                            val animTr by animateOffsetAsState(Offset(q.tr.x, q.tr.y), animationSpec = animSpec, label = "tr")
                            val animBr by animateOffsetAsState(Offset(q.br.x, q.br.y), animationSpec = animSpec, label = "br")
                            val animBl by animateOffsetAsState(Offset(q.bl.x, q.bl.y), animationSpec = animSpec, label = "bl")
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val viewAspect = size.width / size.height.coerceAtLeast(1f)
                                val frameAspect = liveFrameAspect.coerceAtLeast(0.1f)
                                val scaleX: Float
                                val scaleY: Float
                                val offX: Float
                                val offY: Float
                                if (frameAspect > viewAspect) {
                                    scaleY = size.height
                                    scaleX = size.height * frameAspect
                                    offX = (size.width - scaleX) * 0.5f
                                    offY = 0f
                                } else {
                                    scaleX = size.width
                                    scaleY = size.width / frameAspect
                                    offX = 0f
                                    offY = (size.height - scaleY) * 0.5f
                                }
                                fun mapPt(p: Offset) = Offset(offX + p.x * scaleX, offY + p.y * scaleY)
                                val pts = listOf(mapPt(animTl), mapPt(animTr), mapPt(animBr), mapPt(animBl))
                                val path = Path().apply {
                                    moveTo(pts[0].x, pts[0].y)
                                    lineTo(pts[1].x, pts[1].y)
                                    lineTo(pts[2].x, pts[2].y)
                                    lineTo(pts[3].x, pts[3].y)
                                    close()
                                }
                                drawPath(path, color = Color(0x2633D69B))
                                drawPath(
                                    path,
                                    color = Color(0xFF33D69B),
                                    style = Stroke(width = 2.5.dp.toPx(), join = StrokeJoin.Round),
                                )
                                for (p in pts) {
                                    drawCircle(color = Color(0xFF33D69B), radius = 4.5.dp.toPx(), center = p)
                                }
                                // In Book mode, draw the dashed green spine line right down the middle of the detected book quad
                                if (activeMode == CameraScanMode.BOOK) {
                                    val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                                    val (s1, s2) = if (isLandscapeHeld) {
                                        Offset((pts[0].x + pts[3].x) * 0.5f, (pts[0].y + pts[3].y) * 0.5f) to
                                            Offset((pts[1].x + pts[2].x) * 0.5f, (pts[1].y + pts[2].y) * 0.5f)
                                    } else {
                                        Offset((pts[0].x + pts[1].x) * 0.5f, (pts[0].y + pts[1].y) * 0.5f) to
                                            Offset((pts[3].x + pts[2].x) * 0.5f, (pts[3].y + pts[2].y) * 0.5f)
                                    }
                                    drawLine(
                                        color = Color(0xFF33D69B),
                                        start = s1,
                                        end = s2,
                                        strokeWidth = 3.dp.toPx(),
                                        pathEffect = dash,
                                    )
                                }
                            }
                        }
                    }

                    // Dedicated framing guide for ID Card (ISO ID-1 85.6:54) with darkened mask
                    if (activeMode == CameraScanMode.ID_CARD) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cardW = size.width * io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine.ID_CARD_GUIDE_WIDTH_FRAC
                            val cardH = cardW / io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine.ID_CARD_ASPECT
                            val left = (size.width - cardW) * 0.5f
                            val top = (size.height - cardH) * 0.5f
                            val mask = Color.Black.copy(alpha = 0.58f)
                            drawRect(mask, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, top))
                            drawRect(mask, Offset(0f, top + cardH), androidx.compose.ui.geometry.Size(size.width, size.height - (top + cardH)))
                            drawRect(mask, Offset(0f, top), androidx.compose.ui.geometry.Size(left, cardH))
                            drawRect(mask, Offset(left + cardW, top), androidx.compose.ui.geometry.Size(size.width - (left + cardW), cardH))
                            drawRect(
                                color = Color(0xFF33D69B),
                                topLeft = Offset(left, top),
                                size = androidx.compose.ui.geometry.Size(cardW, cardH),
                                style = Stroke(width = 2.5.dp.toPx()),
                            )
                        }
                    }

                    // Fallback dashed centre spine guide for Book mode when no book edges are locked yet
                    if (activeMode == CameraScanMode.BOOK && liveQuad == null) {
                        val isLandscapeHeld = surfaceRotation == Surface.ROTATION_90 || surfaceRotation == Surface.ROTATION_270
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                            if (isLandscapeHeld) {
                                val cy = size.height * 0.5f
                                drawLine(
                                    color = Color(0xB333D69B),
                                    start = Offset(size.width * 0.06f, cy),
                                    end = Offset(size.width * 0.94f, cy),
                                    strokeWidth = 2.5.dp.toPx(),
                                    pathEffect = dash,
                                )
                            } else {
                                val cx = size.width * 0.5f
                                drawLine(
                                    color = Color(0xB333D69B),
                                    start = Offset(cx, size.height * 0.06f),
                                    end = Offset(cx, size.height * 0.94f),
                                    strokeWidth = 2.5.dp.toPx(),
                                    pathEffect = dash,
                                )
                            }
                        }
                    }

                    // Dedicated square viewfinder frame for QR Code mode
                    if (activeMode == CameraScanMode.QR_CODE) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val boxSide = size.width * 0.64f
                            val left = (size.width - boxSide) * 0.5f
                            val top = (size.height - boxSide) * 0.5f
                            drawRect(
                                color = Color(0xFF33D69B),
                                topLeft = Offset(left, top),
                                size = androidx.compose.ui.geometry.Size(boxSide, boxSide),
                                style = Stroke(width = 2.5.dp.toPx()),
                            )
                        }
                    }

                    focusRingOffset?.let { pos ->
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = CameraActiveGreen,
                                radius = 28.dp.toPx(),
                                center = pos,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }

                    // Live guidance & quality hint pill (mode-specific for ID Card, Book, QR Code; Block 3 for Docs/To Text)
                    val hintText = when {
                        isReadingText -> stringResource(R.string.camera_hint_reading_text)
                        activeMode == CameraScanMode.ID_CARD -> if (idCardFrontPath == null) {
                            stringResource(R.string.camera_hint_id_front)
                        } else {
                            stringResource(R.string.camera_hint_id_back)
                        }
                        activeMode == CameraScanMode.BOOK -> stringResource(R.string.camera_hint_book_spine)
                        activeMode == CameraScanMode.QR_CODE -> stringResource(R.string.camera_hint_qr_point)
                        else -> when (guidanceHint) {
                            GuidanceHint.TOO_DARK -> stringResource(R.string.camera_hint_too_dark)
                            GuidanceHint.GLARE -> stringResource(R.string.camera_hint_glare)
                            GuidanceHint.BLURRY -> stringResource(R.string.camera_hint_blurry)
                            GuidanceHint.SEARCHING -> stringResource(R.string.camera_hint_searching)
                            GuidanceHint.MOVE_CLOSER -> stringResource(R.string.camera_hint_move_closer)
                            GuidanceHint.MOVE_FARTHER -> stringResource(R.string.camera_hint_move_farther)
                            GuidanceHint.HOLD_STILL -> stringResource(R.string.camera_hint_hold_still)
                            GuidanceHint.CAPTURING -> stringResource(R.string.camera_hint_capturing)
                            GuidanceHint.NONE -> null
                        }
                    }
                    if (activeMode == CameraScanMode.QR_CODE && openMenu == null) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 52.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
                                    .border(1.dp, CameraActiveGreen, RoundedCornerShape(16.dp))
                                    .clickable {
                                        galleryPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                BasicText(
                                    text = stringResource(R.string.scan_qr_from_photo),
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CameraActiveGreen,
                                    ),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
                                    .border(1.dp, CameraActiveGreen, RoundedCornerShape(16.dp))
                                    .clickable {
                                        filesPicker.launch(arrayOf("image/*", "application/pdf"))
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            ) {
                                BasicText(
                                    text = stringResource(R.string.scan_qr_from_file),
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CameraActiveGreen,
                                    ),
                                )
                            }
                        }
                    }

                    if (hintText != null && openMenu == null) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 14.dp)
                                .rotate(animatedIconRotation)
                                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            BasicText(
                                text = hintText,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 13.sp,
                                    color = Color.White,
                                ),
                            )
                        }
                    }
                }
            }

            // Mode strip (36 dp): all 5 modes active in Block 19 (Book · To Text · Docs · ID Card · QR Code)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .background(Color.Black)
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val modes = listOf(
                    CameraScanMode.BOOK to stringResource(R.string.camera_mode_book),
                    CameraScanMode.TO_TEXT to stringResource(R.string.camera_mode_to_text),
                    CameraScanMode.DOCS to stringResource(R.string.camera_mode_docs),
                    CameraScanMode.ID_CARD to stringResource(R.string.camera_mode_id_card),
                    CameraScanMode.QR_CODE to stringResource(R.string.camera_mode_qr_code),
                )
                for ((modeItem, label) in modes) {
                    val isSel = activeMode == modeItem
                    BasicText(
                        text = label,
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            color = if (isSel) CameraActiveGreen else Color(0xFF8E8E8E),
                        ),
                        modifier = Modifier
                            .clickable {
                                activeMode = modeItem
                                idCardFrontPath = null
                                qrFiredRef.set(false)
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    )
                }
            }

            // Bottom bar (84 dp): Box keeps the shutter dead-center regardless of left/right widths
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .background(Color.Black)
                    .padding(horizontal = 20.dp),
            ) {
                // Left button: ✕ before first photo, ← after first photo
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(52.dp)
                        .clickable(role = Role.Button) { requestExit() },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    val leftCd = stringResource(if (pages.isEmpty()) R.string.camera_cd_close else R.string.camera_cd_back)
                    BasicText(
                        text = if (pages.isEmpty()) "✕" else "←",
                        modifier = Modifier
                            .rotate(animatedIconRotation)
                            .semantics { contentDescription = leftCd },
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 24.sp,
                            color = Color.White,
                        ),
                    )
                }

                // Center 64 dp Shutter button with 0.8s green auto-shutter progress ring (SPEC Block 3 step 6)
                val shutterCd = stringResource(R.string.camera_cd_shutter)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(74.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (steadyProgress > 0.01f && settings.autoShutter) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = Color(0xFF33D69B),
                                startAngle = -90f,
                                sweepAngle = 360f * steadyProgress.coerceIn(0f, 1f),
                                useCenter = false,
                                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(3.dp, Color.White, CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(if (isCapturing) Color(0xFFBDBDBD) else Color.White)
                            .semantics { contentDescription = shutterCd }
                            .clickable(enabled = !isCapturing, role = Role.Button) { takePhoto() },
                    )
                }

                // Right slot: Import / Import Files before first photo, or last-page thumbnail + count + ›
                if (pages.isEmpty()) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .rotate(animatedIconRotation)
                                .clickable(role = Role.Button) {
                                    galleryPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BasicText(
                                text = "🖼",
                                style = TextStyle(fontSize = 20.sp, color = Color.White),
                            )
                            BasicText(
                                text = stringResource(R.string.camera_import),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 10.sp,
                                    color = Color(0xFFD0D0D0),
                                ),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .rotate(animatedIconRotation)
                                .clickable(role = Role.Button) { filesPicker.launch(arrayOf("image/*", "application/pdf")) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BasicText(
                                text = "📁",
                                style = TextStyle(fontSize = 20.sp, color = Color.White),
                            )
                            BasicText(
                                text = stringResource(R.string.camera_import_files),
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 10.sp,
                                    color = Color(0xFFD0D0D0),
                                ),
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clickable(role = Role.Button) {
                                val s = session
                                if (activeMode == CameraScanMode.BOOK && s != null && s.pages.isNotEmpty()) {
                                    val files = s.pages.map { p ->
                                        val orig = scanSessionStore.pageFile(s.sessionId, p.fileName)
                                        val disp = scanSessionStore.pageFile(s.sessionId, p.croppedFileName ?: p.fileName)
                                        orig to disp
                                    }
                                    onBookSpreadsCaptured(files)
                                } else {
                                    s?.sessionId?.let(onOpenSessionPhotos)
                                }
                            },
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 46.dp, height = 58.dp)
                                .rotate(animatedIconRotation),
                        ) {
                            val bmp = lastThumbBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(1.dp, Color.White.copy(alpha = 0.7f)),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF2A2A2A))
                                        .border(1.dp, Color.White.copy(alpha = 0.7f)),
                                )
                            }
                            // Count badge (#0F7A55)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .background(CameraBadgeGreen, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                BasicText(
                                    text = pages.size.toString(),
                                    style = TextStyle(
                                        fontFamily = HoloFonts.Roboto,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color.White,
                                    ),
                                )
                            }
                            // Amber blur indicator dot (#F0A020)
                            if (hasBlurryPage) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(3.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(CameraAmberDot),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        BasicText(
                            text = "›",
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 28.sp,
                                color = Color.White,
                            ),
                        )
                    }
                }
            }
        }

        // Floating top-bar menus (tap scrim outside to close)
        if (openMenu != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 76.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { openMenu = null },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { /* consume clicks inside menu */ },
                ) {
                    when (openMenu) {
                        CameraMenu.FLASH -> FlashMenuStrip(
                            selected = flashOption,
                            onSelect = {
                                flashOption = it
                                openMenu = null
                            },
                        )
                        CameraMenu.PHOTO_SIZE -> PhotoSizeMenu(
                            sizes = availableSizes,
                            selected = selectedSize,
                            onSelect = {
                                selectedSize = it
                                openMenu = null
                            },
                        )
                        CameraMenu.FILTER -> FilterMenuStrip(
                            selected = settings.startFilter,
                            onSelect = { filter ->
                                scope.launch { settingsRepository.setStartFilter(filter) }
                                openMenu = null
                            },
                        )
                        CameraMenu.SETTINGS -> CameraSettingsPanel(
                            settings = settings,
                            onToggleAutoShutter = { v -> scope.launch { settingsRepository.setAutoShutter(v) } },
                            onToggleAutoCrop = { v -> scope.launch { settingsRepository.setAutoCrop(v) } },
                            onSelectCropMode = { m -> scope.launch { settingsRepository.setCropScreen(m) } },
                            onToggleMute = { muted -> scope.launch { settingsRepository.setShutterSound(!muted) } },
                        )
                        null -> Unit
                    }
                }
            }
        }

        // Discard N pages? dialog (07 Everyday board 16)
        if (showDiscardDialog) {
            val count = pages.size
            HoloDialog(
                title = stringResource(R.string.camera_discard_title, count),
                onDismissRequest = { showDiscardDialog = false },
                negativeText = stringResource(R.string.camera_discard_keep),
                onNegative = { showDiscardDialog = false },
                positiveText = stringResource(R.string.camera_discard_confirm),
                onPositive = {
                    showDiscardDialog = false
                    val id = session?.sessionId
                    scope.launch {
                        if (id != null) {
                            withContext(Dispatchers.IO) { scanSessionStore.discardSession(id) }
                        }
                        onClose()
                    }
                },
            ) {
                BasicText(
                    text = stringResource(R.string.camera_discard_body),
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
    }
}

@Composable
private fun TopBarIconButton(
    contentDesc: String,
    active: Boolean,
    rotation: Float,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val tint = if (active) CameraActiveGreen else Color.White
    Box(
        modifier = Modifier
            .size(56.dp)
            .semantics { contentDescription = contentDesc }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = Modifier.rotate(rotation)) {
            icon(tint)
        }
    }
}

@Composable
private fun FlashIcon(option: FlashOption, tint: Color) {
    Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(26.dp)) {
            val w = size.width
            val h = size.height
            val sw = 2.dp.toPx()
            if (option == FlashOption.TORCH) {
                // Torch beam + handle
                drawCircle(tint, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.45f), style = Stroke(sw))
                val rays = listOf(
                    Offset(w * 0.5f, h * 0.08f) to Offset(w * 0.5f, h * 0.18f),
                    Offset(w * 0.5f, h * 0.72f) to Offset(w * 0.5f, h * 0.84f),
                    Offset(w * 0.14f, h * 0.45f) to Offset(w * 0.24f, h * 0.45f),
                    Offset(w * 0.76f, h * 0.45f) to Offset(w * 0.86f, h * 0.45f),
                    Offset(w * 0.23f, h * 0.20f) to Offset(w * 0.31f, h * 0.28f),
                    Offset(w * 0.69f, h * 0.28f) to Offset(w * 0.77f, h * 0.20f),
                )
                for ((a, b) in rays) drawLine(tint, a, b, strokeWidth = sw, cap = StrokeCap.Round)
            } else {
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.10f)
                    lineTo(w * 0.24f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.40f, h * 0.90f)
                    lineTo(w * 0.76f, h * 0.44f)
                    lineTo(w * 0.52f, h * 0.44f)
                    close()
                }
                drawPath(bolt, color = tint, style = Stroke(width = sw, join = StrokeJoin.Round))
                if (option == FlashOption.OFF) {
                    drawLine(tint, Offset(w * 0.14f, h * 0.14f), Offset(w * 0.86f, h * 0.86f), strokeWidth = sw, cap = StrokeCap.Round)
                }
            }
        }
        if (option == FlashOption.AUTO) {
            BasicText(
                text = "A",
                modifier = Modifier.align(Alignment.BottomEnd),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = tint,
                ),
            )
        }
    }
}

@Composable
private fun FilterIcon(tint: Color) {
    Canvas(modifier = Modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        val sw = 2.dp.toPx()
        val r = w * 0.24f
        drawCircle(tint, radius = r, center = Offset(w * 0.50f, h * 0.33f), style = Stroke(sw))
        drawCircle(tint, radius = r, center = Offset(w * 0.34f, h * 0.64f), style = Stroke(sw))
        drawCircle(tint, radius = r, center = Offset(w * 0.66f, h * 0.64f), style = Stroke(sw))
    }
}

@Composable
private fun GridIcon(tint: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val sw = 1.9.dp.toPx()
        drawRoundRect(tint, topLeft = Offset(1.dp.toPx(), 1.dp.toPx()), size = ComposeSize(w - 2.dp.toPx(), h - 2.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(sw))
        drawLine(tint, Offset(w / 3f, 1.dp.toPx()), Offset(w / 3f, h - 1.dp.toPx()), strokeWidth = sw)
        drawLine(tint, Offset(w * 2f / 3f, 1.dp.toPx()), Offset(w * 2f / 3f, h - 1.dp.toPx()), strokeWidth = sw)
        drawLine(tint, Offset(1.dp.toPx(), h / 3f), Offset(w - 1.dp.toPx(), h / 3f), strokeWidth = sw)
        drawLine(tint, Offset(1.dp.toPx(), h * 2f / 3f), Offset(w - 1.dp.toPx(), h * 2f / 3f), strokeWidth = sw)
    }
}

@Composable
private fun SettingsIcon(tint: Color) {
    Canvas(modifier = Modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        val sw = 2.dp.toPx()
        // 3 horizontal slider bars with knobs (clean Holo camera settings icon)
        val ys = listOf(h * 0.25f, h * 0.50f, h * 0.75f)
        val ks = listOf(w * 0.65f, w * 0.35f, w * 0.60f)
        for (i in 0..2) {
            drawLine(tint, Offset(w * 0.12f, ys[i]), Offset(w * 0.88f, ys[i]), strokeWidth = sw, cap = StrokeCap.Round)
            drawCircle(Color.Black, radius = 3.5.dp.toPx(), center = Offset(ks[i], ys[i]))
            drawCircle(tint, radius = 3.5.dp.toPx(), center = Offset(ks[i], ys[i]), style = Stroke(sw))
        }
    }
}

@Composable
private fun FlashMenuStrip(
    selected: FlashOption,
    onSelect: (FlashOption) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xEE141414))
            .border(1.dp, Color(0xFF2A2A2A))
            .padding(vertical = 12.dp, horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        val items = listOf(
            FlashOption.AUTO to R.string.camera_flash_auto,
            FlashOption.ON to R.string.camera_flash_on,
            FlashOption.OFF to R.string.camera_flash_off,
            FlashOption.TORCH to R.string.camera_flash_torch,
        )
        for ((opt, labelRes) in items) {
            val isSel = opt == selected
            Box(
                modifier = Modifier
                    .clickable(role = Role.Button) { onSelect(opt) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                BasicText(
                    text = stringResource(labelRes),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 13.sp,
                        color = if (isSel) CameraActiveGreen else Color.White,
                    ),
                )
            }
        }
    }
}

@Composable
private fun PhotoSizeMenu(
    sizes: List<Size>,
    selected: Size?,
    onSelect: (Size) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF5141414))
            .border(1.dp, Color(0xFF2A2A2A))
            .padding(vertical = 6.dp),
    ) {
        for (sz in sizes) {
            val isSel = sz == selected
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onSelect(sz) }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = formatFullPhotoSize(sz),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = if (isSel) FontWeight.Medium else FontWeight.Normal,
                        fontSize = 14.sp,
                        color = if (isSel) CameraActiveGreen else Color.White,
                    ),
                )
                if (isSel) {
                    BasicText(
                        text = "✓",
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = CameraActiveGreen,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterMenuStrip(
    selected: PageFilter,
    onSelect: (PageFilter) -> Unit,
) {
    val filters = listOf(
        PageFilter.NO_SHADOW to R.string.camera_filter_no_shadow,
        PageFilter.ORIGINAL to R.string.camera_filter_original,
        PageFilter.LIGHTEN to R.string.camera_filter_lighten,
        PageFilter.MAGIC_COLOR to R.string.camera_filter_magic_color,
        PageFilter.GRAYSCALE to R.string.camera_filter_grayscale,
        PageFilter.BW to R.string.camera_filter_bw,
        PageFilter.ECO to R.string.camera_filter_eco,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xEE141414))
            .border(1.dp, Color(0xFF2A2A2A))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for ((filter, labelRes) in filters) {
            val isSel = filter == selected
            Column(
                modifier = Modifier
                    .border(1.dp, if (isSel) CameraActiveGreen else Color(0xFF3A3A3A))
                    .background(if (isSel) Color(0xFF10281F) else Color(0xFF1E1E1E))
                    .clickable(role = Role.Button) { onSelect(filter) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BasicText(
                    text = stringResource(labelRes),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 13.sp,
                        color = if (isSel) CameraActiveGreen else Color.White,
                    ),
                )
                if (filter == PageFilter.NO_SHADOW) {
                    BasicText(
                        text = stringResource(R.string.camera_filter_beta),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 10.sp,
                            color = CameraAmberDot,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraSettingsPanel(
    settings: AppSettings,
    onToggleAutoShutter: (Boolean) -> Unit,
    onToggleAutoCrop: (Boolean) -> Unit,
    onSelectCropMode: (CropScreenMode) -> Unit,
    onToggleMute: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xF5141414))
            .border(1.dp, Color(0xFF2A2A2A))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CameraSettingCheckRow(
            title = stringResource(R.string.camera_setting_auto_shutter),
            checked = settings.autoShutter,
            onCheckedChange = onToggleAutoShutter,
        )
        CameraSettingCheckRow(
            title = stringResource(R.string.camera_setting_auto_crop),
            checked = settings.autoCrop,
            onCheckedChange = onToggleAutoCrop,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            BasicText(
                text = stringResource(R.string.camera_setting_crop_screen),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 14.sp,
                    color = Color.White,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val modes = listOf(
                    CropScreenMode.ONLY_WHEN_UNSURE to R.string.crop_mode_unsure,
                    CropScreenMode.AFTER_EVERY_PHOTO to R.string.crop_mode_every,
                    CropScreenMode.NEVER to R.string.crop_mode_never,
                )
                for ((mode, labelRes) in modes) {
                    val isSel = settings.cropScreen == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, if (isSel) CameraActiveGreen else Color(0xFF3A3A3A))
                            .background(if (isSel) Color(0xFF10281F) else Color(0xFF1C1C1C))
                            .clickable(role = Role.Button) { onSelectCropMode(mode) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = stringResource(labelRes),
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 11.5.sp,
                                textAlign = TextAlign.Center,
                                color = if (isSel) CameraActiveGreen else Color(0xFFD0D0D0),
                            ),
                        )
                    }
                }
            }
        }
        CameraSettingCheckRow(
            title = stringResource(R.string.camera_setting_mute),
            checked = !settings.shutterSound,
            onCheckedChange = onToggleMute,
        )
        BasicText(
            text = stringResource(R.string.camera_setting_also_in),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 12.sp,
                color = Color(0xFFA0A0A0),
            ),
        )
    }
}

@Composable
private fun CameraSettingCheckRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = title,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 15.sp,
                color = Color.White,
            ),
        )
        HoloCheckbox(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun CameraPermissionOffScreen(
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onImportGallery: () -> Unit,
) {
    val c = HoloTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val closeCd = stringResource(R.string.camera_cd_close)
            BasicText(
                text = "✕",
                modifier = Modifier
                    .semantics { contentDescription = closeCd }
                    .clickable(role = Role.Button, onClick = onClose)
                    .padding(8.dp),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 22.sp,
                    color = c.textStrong,
                ),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BasicText(
                text = stringResource(R.string.camera_perm_title),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontWeight = FontWeight.Light,
                    fontSize = 24.sp,
                    color = c.accent,
                    textAlign = TextAlign.Center,
                ),
            )
            Spacer(modifier = Modifier.height(14.dp))
            BasicText(
                text = stringResource(R.string.camera_perm_body),
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = c.text,
                    textAlign = TextAlign.Center,
                ),
            )
            Spacer(modifier = Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(c.accent)
                    .clickable(role = Role.Button, onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.camera_perm_open_settings),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                        color = c.textOnGreen,
                    ),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .border(1.dp, c.dividerStrong)
                    .clickable(role = Role.Button, onClick = onImportGallery),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(R.string.camera_perm_import_gallery),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.8.sp,
                        color = c.textStrong,
                    ),
                )
            }
        }
    }
}

private fun queryBackCameraPhotoSizes(context: Context): List<Size> {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return emptyList()
    return runCatching {
        val backId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        } ?: return emptyList()
        val map = manager.getCameraCharacteristics(backId)
            .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return emptyList()
        val raw = map.getOutputSizes(ImageFormat.JPEG).orEmpty()
        raw.filter { sz ->
            val longSide = maxOf(sz.width, sz.height)
            val shortSide = minOf(sz.width, sz.height)
            val ratio = longSide.toFloat() / shortSide.coerceAtLeast(1).toFloat()
            longSide >= 1600 && shortSide >= 1200 && abs(ratio - 4f / 3f) < 0.08f
        }
            .distinctBy { "${it.width}x${it.height}" }
            .sortedByDescending { it.width.toLong() * it.height.toLong() }
            .take(6)
    }.getOrDefault(emptyList())
}

private fun formatShortMp(size: Size): String {
    val mp = (size.width.toDouble() * size.height.toDouble()) / 1_000_000.0
    return if (mp >= 10.0) "${mp.roundToInt()}M" else String.format(Locale.US, "%.1fM", mp)
}

private fun formatFullPhotoSize(size: Size): String =
    "${formatShortMp(size)} (${size.width}x${size.height})"

private fun smoothQuad(prev: Quad, next: Quad, alpha: Float): Quad {
    fun lerp(a: Float, b: Float) = a + (b - a) * alpha
    return Quad(
        tl = QuadPoint(lerp(prev.tl.x, next.tl.x), lerp(prev.tl.y, next.tl.y)),
        tr = QuadPoint(lerp(prev.tr.x, next.tr.x), lerp(prev.tr.y, next.tr.y)),
        br = QuadPoint(lerp(prev.br.x, next.br.x), lerp(prev.br.y, next.br.y)),
        bl = QuadPoint(lerp(prev.bl.x, next.bl.x), lerp(prev.bl.y, next.bl.y)),
    )
}

private fun maxQuadDelta(a: Quad, b: Quad): Float {
    fun dist(p1: QuadPoint, p2: QuadPoint) = kotlin.math.hypot((p1.x - p2.x).toDouble(), (p1.y - p2.y).toDouble()).toFloat()
    return maxOf(dist(a.tl, b.tl), dist(a.tr, b.tr), dist(a.br, b.br), dist(a.bl, b.bl))
}

private fun scaleQuad(q: Quad, w: Float, h: Float): Quad = Quad(
    tl = QuadPoint(q.tl.x * w, q.tl.y * h),
    tr = QuadPoint(q.tr.x * w, q.tr.y * h),
    br = QuadPoint(q.br.x * w, q.br.y * h),
    bl = QuadPoint(q.bl.x * w, q.bl.y * h),
)

private fun detectNormalizedCorners(
    edgeFinder: EdgeFinder,
    file: java.io.File,
): Triple<List<Float>?, Float, Boolean> {
    val bmp = ImageOrientation.decodeThumbnail(file, maxSidePx = 1000) ?: return Triple(null, 0f, true)
    try {
        val res = edgeFinder.findEdges(bmp, workLongSide = 1000)
        val q = res.quad ?: return Triple(null, res.confidence, true)
        val w = bmp.width.toFloat().coerceAtLeast(1f)
        val h = bmp.height.toFloat().coerceAtLeast(1f)
        val norm = listOf(
            (q.tl.x / w).coerceIn(0f, 1f),
            (q.tl.y / h).coerceIn(0f, 1f),
            (q.tr.x / w).coerceIn(0f, 1f),
            (q.tr.y / h).coerceIn(0f, 1f),
            (q.br.x / w).coerceIn(0f, 1f),
            (q.br.y / h).coerceIn(0f, 1f),
            (q.bl.x / w).coerceIn(0f, 1f),
            (q.bl.y / h).coerceIn(0f, 1f),
        )
        return Triple(norm, res.confidence, res.isUnsure)
    } finally {
        bmp.recycle()
    }
}

/**
 * Rotates a normalized portrait preview [Quad] into the orientation of the upright baked JPEG
 * when the phone is held sideways (landscape) or upside down.
 */
private fun rotateQuadForSurfaceRotation(q: Quad, surfaceRotation: Int): Quad {
    fun rot(p: QuadPoint): QuadPoint = when (surfaceRotation) {
        Surface.ROTATION_90 -> QuadPoint((1f - p.y).coerceIn(0f, 1f), p.x.coerceIn(0f, 1f))
        Surface.ROTATION_270 -> QuadPoint(p.y.coerceIn(0f, 1f), (1f - p.x).coerceIn(0f, 1f))
        Surface.ROTATION_180 -> QuadPoint((1f - p.x).coerceIn(0f, 1f), (1f - p.y).coerceIn(0f, 1f))
        else -> p
    }
    return when (surfaceRotation) {
        Surface.ROTATION_90 -> Quad(tl = rot(q.bl), tr = rot(q.tl), br = rot(q.tr), bl = rot(q.br))
        Surface.ROTATION_270 -> Quad(tl = rot(q.tr), tr = rot(q.br), br = rot(q.bl), bl = rot(q.tl))
        Surface.ROTATION_180 -> Quad(tl = rot(q.br), tr = rot(q.bl), br = rot(q.tl), bl = rot(q.tr))
        else -> q
    }
}
