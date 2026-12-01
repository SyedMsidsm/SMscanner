package io.github.syedmsidsm.smscanner.domain.office

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.work.PdfRebuildWorker
import io.github.syedmsidsm.smscanner.work.ReadTextWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Off-screen S4-hardened WebView -> Android PdfDocument printer & SMscanner importer
 * for Block 21.2 (Word), 21.3 (Excel), 21.4 (PowerPoint), and 21.5 (Web page to PDF).
 */
object HtmlPdfPrinter {

    /** Returns PDF page size in PostScript points (72 dpi). */
    fun pagePoints(pageSize: PageSize, landscape: Boolean): Pair<Int, Int> {
        val (w, h) = when (pageSize) {
            PageSize.LETTER -> 612 to 792
            PageSize.LEGAL -> 612 to 1008
            PageSize.A5 -> 420 to 595
            else -> 595 to 842 // A4
        }
        return if (landscape) h to w else w to h
    }

    /**
     * Renders [html] in an off-screen S4-hardened WebView (JavaScript OFF, file/content access OFF,
     * no JS interfaces) and writes a multi-page vector PDF to [outFile].
     */
    suspend fun renderHtmlToPdfFile(
        context: Context,
        html: String,
        outFile: File,
        pageSize: PageSize = PageSize.A4,
        landscape: Boolean = false,
    ): Boolean = withContext(Dispatchers.Main) {
        val (pagePtW, pagePtH) = pagePoints(pageSize, landscape)
        // Lay out WebView at 96 dpi equivalent (794 x 1123 for A4 portrait)
        val viewW = (pagePtW * (96f / 72f)).roundToInt().coerceAtLeast(320)
        val pageViewH = (pagePtH * (96f / 72f)).roundToInt().coerceAtLeast(320)

        val webView = WebView(context).apply {
            applyS4Settings(this, allowJavaScript = false, loadImages = true)
            setBackgroundColor(Color.WHITE)
            measure(
                View.MeasureSpec.makeMeasureSpec(viewW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(pageViewH, View.MeasureSpec.AT_MOST),
            )
            layout(0, 0, viewW, pageViewH)
        }

        try {
            val loaded = withTimeout(15_000L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                        override fun onPageFinished(view: WebView?, url: String?) {
                            // Give Chromium one short layout pass to compute full contentHeight
                            Handler(Looper.getMainLooper()).postDelayed({
                                if (cont.isActive) cont.resume(true)
                            }, 280L)
                        }
                    }
                    webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    cont.invokeOnCancellation { runCatching { webView.stopLoading() } }
                }
            }
            if (!loaded) return@withContext false

            val contentCssH = (webView.contentHeight * webView.scale).roundToInt().coerceAtLeast(pageViewH)
            val totalHeight = contentCssH.coerceAtMost(pageViewH * 60) // S2 guard: cap at 60 pages
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(viewW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(totalHeight, View.MeasureSpec.EXACTLY),
            )
            webView.layout(0, 0, viewW, totalHeight)
            renderLaidOutWebViewToPdf(webView, outFile, pagePtW, pagePtH, viewW, pageViewH, totalHeight)
        } finally {
            runCatching {
                webView.stopLoading()
                webView.destroy()
            }
        }
    }

    /**
     * Prints an already-loaded live preview [webView] (Block 21.5 Web page to PDF) directly to [outFile].
     */
    suspend fun renderLiveWebViewToPdfFile(
        webView: WebView,
        outFile: File,
        pageSize: PageSize = PageSize.A4,
        landscape: Boolean = false,
    ): Boolean = withContext(Dispatchers.Main) {
        val (pagePtW, pagePtH) = pagePoints(pageSize, landscape)
        val viewW = webView.width.coerceAtLeast(360)
        val pageViewH = (viewW * (pagePtH.toFloat() / pagePtW.toFloat())).roundToInt().coerceAtLeast(360)
        val contentH = (webView.contentHeight * webView.scale).roundToInt().coerceAtLeast(pageViewH)
        val totalHeight = contentH.coerceAtMost(pageViewH * 40)
        renderLaidOutWebViewToPdf(webView, outFile, pagePtW, pagePtH, viewW, pageViewH, totalHeight)
    }

    private fun renderLaidOutWebViewToPdf(
        webView: WebView,
        outFile: File,
        pagePtW: Int,
        pagePtH: Int,
        viewW: Int,
        pageViewH: Int,
        totalHeight: Int,
    ): Boolean {
        val pageCount = ceil(totalHeight.toDouble() / pageViewH.toDouble()).toInt().coerceIn(1, 60)
        val scale = pagePtW.toFloat() / viewW.toFloat()
        val pdf = PdfDocument()
        try {
            for (i in 0 until pageCount) {
                val info = PdfDocument.PageInfo.Builder(pagePtW, pagePtH, i + 1).create()
                val page = pdf.startPage(info)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                canvas.save()
                canvas.scale(scale, scale)
                canvas.translate(0f, -(i * pageViewH).toFloat())
                webView.draw(canvas)
                canvas.restore()
                pdf.finishPage(page)
            }
            outFile.parentFile?.mkdirs()
            FileOutputStream(outFile).use { pdf.writeTo(it) }
            return outFile.exists() && outFile.length() > 0L
        } finally {
            pdf.close()
        }
    }

    /**
     * Applies SPEC rule S4 WebView hardening:
     * - File & content access OFF
     * - No JS interfaces
     * - JavaScript OFF for Office docs; ON only for Web page to PDF (21.5)
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun applyS4Settings(webView: WebView, allowJavaScript: Boolean, loadImages: Boolean) {
        webView.settings.apply {
            javaScriptEnabled = allowJavaScript
            allowFileAccess = false
            allowContentAccess = false
            @Suppress("DEPRECATION")
            allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION")
            allowUniversalAccessFromFileURLs = false
            loadsImagesAutomatically = loadImages
            blockNetworkImage = !loadImages
            domStorageEnabled = allowJavaScript
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            cacheMode = WebSettings.LOAD_DEFAULT
        }
    }

    /**
     * Imports a generated PDF file into SMscanner as a new document (rendering crisp pages via
     * Android PdfRenderer) and also saves a copy in Documents/SMscanner/.
     */
    suspend fun importGeneratedPdfAsDocument(
        context: Context,
        container: AppContainer,
        pdfFile: File,
        docName: String,
        pageSize: PageSize,
        runOcr: Boolean = false,
    ): String? = withContext(Dispatchers.IO) {
        if (!pdfFile.exists() || pdfFile.length() == 0L) return@withContext null

        // Also save the crisp vector PDF to Documents/SMscanner/ (collision-safe)
        runCatching { copyPdfToDocumentsFolder(context, pdfFile, docName) }

        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val now = System.currentTimeMillis()
        val settings = container.settingsRepository.settings.first().copy(pageSize = pageSize)
        var session = container.scanSessionStore.createNewSession(now).copy(docName = docName)
        val pages = mutableListOf<ScanSessionPage>()

        try {
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount.coerceAtMost(60)
                for (i in 0 until count) {
                    renderer.openPage(i).use { p ->
                        val scale = (1654f / maxOf(p.width, p.height).coerceAtLeast(1)).coerceIn(1f, 2.5f)
                        val bw = (p.width * scale).roundToInt().coerceAtLeast(100)
                        val bh = (p.height * scale).roundToInt().coerceAtLeast(100)
                        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                        try {
                            Canvas(bmp).drawColor(Color.WHITE)
                            p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val (pid, dest) = container.scanSessionStore.newPageFile(session.sessionId)
                            FileOutputStream(dest).use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                            pages.add(
                                ScanSessionPage(
                                    id = pid,
                                    fileName = dest.name,
                                    capturedAt = now,
                                    blurry = false,
                                    corners = null,
                                    edgeConfidence = 1f,
                                    unsure = false,
                                    croppedFileName = null,
                                    rotationDeg = 0,
                                    filter = PageFilter.ORIGINAL,
                                    blurryDismissed = true,
                                ),
                            )
                        } finally {
                            bmp.recycle()
                        }
                    }
                }
            }
        } finally {
            pfd.close()
        }

        if (pages.isEmpty()) {
            container.scanSessionStore.discardSession(session.sessionId)
            return@withContext null
        }

        session = session.copy(pages = pages)
        container.scanSessionStore.saveSession(session)
        val docId = container.addPagesUseCase.saveSession(
            session = session,
            settings = settings,
            kind = "IMPORT_PDF",
            sourceName = "$docName.pdf",
        )
        container.scanSessionStore.discardSession(session.sessionId)

        // Replace exported PDF with the original crisp vector PDF from WebView
        val exportPdf = container.fileStore.pdfFile(docId)
        exportPdf.parentFile?.mkdirs()
        pdfFile.copyTo(exportPdf, overwrite = true)
        container.database.documentDao().markPdfBuilt(docId, System.currentTimeMillis())

        if (runOcr) {
            ReadTextWorker.enqueue(context.applicationContext, docId)
        }
        docId
    }

    private fun copyPdfToDocumentsFolder(context: Context, pdfFile: File, baseName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val safeName = baseName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().ifEmpty { "Converted" }
        val fileName = "${safeName}_${System.currentTimeMillis() % 100_000}.pdf"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOCUMENTS}/SMscanner")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Files.getContentUri("external"), values) ?: return
        context.contentResolver.openOutputStream(uri)?.use { out ->
            pdfFile.inputStream().use { it.copyTo(out) }
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
    }
}
