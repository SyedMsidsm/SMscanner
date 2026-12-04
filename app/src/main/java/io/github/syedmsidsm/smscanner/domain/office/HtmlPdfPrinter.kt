package io.github.syedmsidsm.smscanner.domain.office

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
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
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import io.github.syedmsidsm.smscanner.data.files.ScanSessionPage
import io.github.syedmsidsm.smscanner.data.settings.PageFilter
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.di.AppContainer
import io.github.syedmsidsm.smscanner.work.ReadTextWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * S4-hardened WebView -> Android PdfDocument printer & SMscanner importer
 * for Block 21.2 (Word), 21.3 (Excel), 21.4 (PowerPoint), and 21.5 (Web page to PDF).
 */
object HtmlPdfPrinter {

    private const val TAG = "HtmlPdfPrinter"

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
     * Renders [html] in an invisible, window-attached, S4-hardened WebView (JavaScript OFF,
     * file/content access OFF, no JS interfaces, software layer for reliable Skia PDF drawing)
     * and writes a multi-page vector PDF to [outFile].
     */
    suspend fun renderHtmlToPdfFile(
        context: Context,
        html: String,
        outFile: File,
        pageSize: PageSize = PageSize.A4,
        landscape: Boolean = false,
    ): Boolean = withContext(Dispatchers.Main) {
        val (pagePtW, pagePtH) = pagePoints(pageSize, landscape)
        // Fit within phone window width (<= 1400 px) while staying crisp (115–144 dpi):
        // Portrait A4: 794 * 1.5 = 1191 x 1684; Landscape A4: 1123 * 1.2 = 1348 x 953.
        val zoom = if (landscape) 1.2f else 1.5f
        val cssPageW = (pagePtW * (96f / 72f)).roundToInt().coerceAtLeast(320)
        val cssPageH = (pagePtH * (96f / 72f)).roundToInt().coerceAtLeast(320)
        val viewW = (cssPageW * zoom).roundToInt()
        val pageViewH = (cssPageH * zoom).roundToInt()

        val activity = findActivity(context)
        val hostParent = activity?.window?.decorView?.findViewById<ViewGroup>(android.R.id.content)

        val webView = WebView(activity ?: context).apply {
            applyS4Settings(this, allowJavaScript = false, loadImages = true, officeLayout = true)
            setBackgroundColor(Color.WHITE)
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            // Keep alpha = 1f at index 0 (behind opaque Compose UI) so Chromium actively paints every scrolled page
            alpha = 1f
            isFocusable = false
            isClickable = false
            setInitialScale((zoom * 100f).roundToInt())
        }

        if (hostParent != null) {
            hostParent.addView(webView, 0, FrameLayout.LayoutParams(viewW, pageViewH))
        } else {
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(viewW, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(pageViewH, View.MeasureSpec.EXACTLY),
            )
            webView.layout(0, 0, viewW, pageViewH)
        }

        try {
            val loaded = withTimeout(20_000L) {
                suspendCancellableCoroutine<Boolean> { cont ->
                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (view != null) {
                                view.postVisualStateCallback(1L, object : WebView.VisualStateCallback() {
                                    override fun onComplete(requestId: Long) {
                                        Handler(Looper.getMainLooper()).postDelayed({
                                            if (cont.isActive) cont.resume(true)
                                        }, 200L)
                                    }
                                })
                            } else if (cont.isActive) {
                                cont.resume(true)
                            }
                        }
                    }
                    webView.loadDataWithBaseURL("https://localhost/", html, "text/html", "UTF-8", null)
                    cont.invokeOnCancellation { runCatching { webView.stopLoading() } }
                }
            }
            if (!loaded) return@withContext false

            // webView.contentHeight is in CSS px; at setInitialScale(zoom*100), 1 CSS px = zoom physical px.
            // Do NOT multiply by display density (3.5x on S24 Ultra) which caused 3x extra blank pages!
            @Suppress("DEPRECATION")
            val effectiveScale = webView.scale.takeIf { it in 0.5f..4f } ?: zoom
            val rawContentH = (webView.contentHeight * effectiveScale).roundToInt().coerceAtLeast(pageViewH)
            // Trim tiny <= 24px rounding spillover so a 1-page doc never spawns an empty 2nd page
            val trimmedContentH = if (rawContentH > pageViewH && (rawContentH % pageViewH) in 1..24) {
                rawContentH - (rawContentH % pageViewH)
            } else {
                rawContentH
            }
            val totalHeight = trimmedContentH.coerceAtMost(pageViewH * 60) // S2 guard: cap at 60 pages
            val pageCount = ceil(totalHeight.toDouble() / pageViewH.toDouble()).toInt().coerceIn(1, 60)
            val pdfScale = pagePtW.toFloat() / viewW.toFloat()

            val pdf = PdfDocument()
            try {
                for (i in 0 until pageCount) {
                    val pageTop = i * pageViewH
                    val pageSliceH = min(pageViewH, totalHeight - pageTop).coerceAtLeast(1)
                    webView.scrollTo(0, pageTop)
                    webView.invalidate()
                    awaitVisualState(webView, (i + 10).toLong())

                    val info = PdfDocument.PageInfo.Builder(pagePtW, pagePtH, i + 1).create()
                    val page = pdf.startPage(info)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    canvas.save()
                    canvas.scale(pdfScale, pdfScale)
                    canvas.clipRect(0f, 0f, viewW.toFloat(), pageSliceH.toFloat())
                    // Direct webView.draw(canvas) draws in document coordinates (not shifted by -scrollY),
                    // so translating by -pageTop places document Y = pageTop at canvas Y = 0.
                    canvas.translate(0f, -pageTop.toFloat())
                    webView.draw(canvas)
                    canvas.restore()
                    pdf.finishPage(page)
                }
                withContext(Dispatchers.IO) {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { pdf.writeTo(it) }
                }
                outFile.exists() && outFile.length() > 0L
            } finally {
                pdf.close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "renderHtmlToPdfFile failed: ${e.javaClass.simpleName}")
            false
        } finally {
            runCatching {
                webView.stopLoading()
                hostParent?.removeView(webView)
                webView.destroy()
            }
        }
    }

    /**
     * Prints an already-loaded live preview [webView] (Block 21.5 Web page to PDF) directly to [outFile]
     * by scrolling through the full document in viewport-sized strips onto crisp PDF pages.
     */
    suspend fun renderLiveWebViewToPdfFile(
        webView: WebView,
        outFile: File,
        pageSize: PageSize = PageSize.A4,
        landscape: Boolean = false,
        includeBackgrounds: Boolean = true,
    ): Boolean = withContext(Dispatchers.Main) {
        val (pagePtW, pagePtH) = pagePoints(pageSize, landscape)
        val viewW = webView.width.coerceAtLeast(360)
        val viewportH = webView.height.coerceAtLeast(200)
        val pageViewH = (viewW * (pagePtH.toFloat() / pagePtW.toFloat())).roundToInt().coerceAtLeast(360)

        val origScrollX = webView.scrollX
        val origScrollY = webView.scrollY
        val origLayerType = webView.layerType

        try {
            // Prepare page for clean multi-page printing: unpin fixed/sticky headers so they don't repeat
            // on every slice, and apply clean white print CSS when backgrounds/pictures are unticked.
            injectPrintPrepCss(webView, includeBackgrounds)
            delay(100L)

            val density = webView.resources.displayMetrics.density.coerceAtLeast(1f)
            val jsCssHeight = queryDocumentScrollHeightCss(webView)
            @Suppress("DEPRECATION")
            val contentH = when {
                jsCssHeight > 0 -> (jsCssHeight * density).roundToInt()
                else -> (webView.contentHeight * maxOf(webView.scale, density)).roundToInt()
            }.coerceAtLeast(viewportH)

            val totalHeight = contentH.coerceAtMost(pageViewH * 40)
            val pageCount = ceil(totalHeight.toDouble() / pageViewH.toDouble()).toInt().coerceIn(1, 40)
            val pdfScale = pagePtW.toFloat() / viewW.toFloat()

            webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            delay(80L)

            val pdf = PdfDocument()
            try {
                for (i in 0 until pageCount) {
                    val pageTop = i * pageViewH
                    val pageBottom = min(pageTop + pageViewH, totalHeight)
                    val info = PdfDocument.PageInfo.Builder(pagePtW, pagePtH, i + 1).create()
                    val page = pdf.startPage(info)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    var sliceTop = pageTop
                    while (sliceTop < pageBottom) {
                        val sliceH = min(viewportH, pageBottom - sliceTop)
                        val yOnPage = (sliceTop - pageTop).toFloat()

                        webView.scrollTo(0, sliceTop)
                        webView.invalidate()
                        awaitVisualState(webView, (i * 100 + sliceTop).toLong())

                        canvas.save()
                        canvas.scale(pdfScale, pdfScale)
                        canvas.clipRect(0f, yOnPage, viewW.toFloat(), yOnPage + sliceH.toFloat())
                        // Direct webView.draw(canvas) draws in document coordinates; shift sliceTop -> yOnPage
                        canvas.translate(0f, yOnPage - sliceTop.toFloat())
                        webView.draw(canvas)
                        canvas.restore()

                        sliceTop += sliceH
                    }
                    pdf.finishPage(page)
                }
                withContext(Dispatchers.IO) {
                    outFile.parentFile?.mkdirs()
                    FileOutputStream(outFile).use { pdf.writeTo(it) }
                }
                outFile.exists() && outFile.length() > 0L
            } finally {
                pdf.close()
            }
        } catch (e: Exception) {
            Log.e(TAG, "renderLiveWebViewToPdfFile failed: ${e.javaClass.simpleName}")
            false
        } finally {
            runCatching {
                removePrintPrepCss(webView)
                webView.setLayerType(origLayerType, null)
                webView.scrollTo(origScrollX, origScrollY)
            }
        }
    }

    private suspend fun injectPrintPrepCss(webView: WebView, includeBackgrounds: Boolean) {
        val extraCss = if (!includeBackgrounds) {
            "html,body,main,article,section,div{background:#ffffff !important;background-image:none !important;color:#111111 !important;box-shadow:none !important;} img,picture,video,canvas,iframe{display:none !important;}"
        } else {
            ""
        }
        val js = """
            (function(){
              try {
                var s = document.getElementById('__smscanner_print_style');
                if (!s) {
                  s = document.createElement('style');
                  s.id = '__smscanner_print_style';
                  document.head.appendChild(s);
                }
                s.textContent = '* { transition: none !important; animation: none !important; } $extraCss';
                var all = document.querySelectorAll('*');
                for (var i = 0; i < all.length; i++) {
                  var cs = window.getComputedStyle(all[i]);
                  if (cs.position === 'fixed' || cs.position === 'sticky') {
                    all[i].setAttribute('data-sm-orig-pos', all[i].style.position || '');
                    all[i].style.setProperty('position', 'static', 'important');
                  }
                }
              } catch(e) {}
              return true;
            })();
        """.trimIndent()
        runCatching {
            withTimeout(1_500L) {
                suspendCancellableCoroutine<Unit> { cont ->
                    webView.evaluateJavascript(js) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            }
        }
    }

    private fun removePrintPrepCss(webView: WebView) {
        val js = """
            (function(){
              try {
                var s = document.getElementById('__smscanner_print_style');
                if (s) s.remove();
                var pinned = document.querySelectorAll('[data-sm-orig-pos]');
                for (var i = 0; i < pinned.length; i++) {
                  var orig = pinned[i].getAttribute('data-sm-orig-pos');
                  if (orig) pinned[i].style.position = orig; else pinned[i].style.removeProperty('position');
                  pinned[i].removeAttribute('data-sm-orig-pos');
                }
              } catch(e) {}
            })();
        """.trimIndent()
        runCatching { webView.evaluateJavascript(js, null) }
    }

    private suspend fun awaitVisualState(webView: WebView, requestId: Long) {
        runCatching {
            withTimeout(150L) {
                suspendCancellableCoroutine<Unit> { cont ->
                    webView.postVisualStateCallback(requestId, object : WebView.VisualStateCallback() {
                        override fun onComplete(id: Long) {
                            if (cont.isActive) cont.resume(Unit)
                        }
                    })
                }
            }
        }
        delay(40L)
    }

    private suspend fun queryDocumentScrollHeightCss(webView: WebView): Int =
        runCatching {
            withTimeout(2_000L) {
                suspendCancellableCoroutine<Int> { cont ->
                    webView.evaluateJavascript(
                        "(function(){return Math.max(document.body?document.body.scrollHeight:0,document.documentElement?document.documentElement.scrollHeight:0);})()",
                    ) { result ->
                        val parsed = result?.trim()?.trim('"')?.toDoubleOrNull()?.roundToInt() ?: 0
                        if (cont.isActive) cont.resume(parsed)
                    }
                }
            }
        }.getOrDefault(0)

    private fun findActivity(context: Context): Activity? {
        var ctx: Context? = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    /**
     * Applies SPEC rule S4 WebView hardening:
     * - File & content access OFF
     * - No JS interfaces
     * - JavaScript OFF for Office docs; ON only for Web page to PDF (21.5)
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun applyS4Settings(
        webView: WebView,
        allowJavaScript: Boolean,
        loadImages: Boolean,
        officeLayout: Boolean = false,
    ) {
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
            useWideViewPort = !officeLayout
            loadWithOverviewMode = !officeLayout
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
                        val scale = (2200f / maxOf(p.width, p.height).coerceAtLeast(1)).coerceIn(1f, 3.0f)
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
            settings = settings.copy(readText = runOcr || settings.readText),
            kind = "IMPORT_PDF",
            sourceName = "$docName.pdf",
        )
        container.scanSessionStore.discardSession(session.sessionId)

        // Replace exported PDF with the original crisp vector/optimized PDF
        val exportPdf = container.fileStore.pdfFile(docId)
        exportPdf.parentFile?.mkdirs()
        pdfFile.copyTo(exportPdf, overwrite = true)
        container.database.documentDao().markPdfBuilt(docId, System.currentTimeMillis())

        // Populate page text directly from any embedded PDF text layer (e.g. Make searchable,
        // Word/Excel/PPT/Web to PDF, Compress, Repair) so pages are immediately DONE instead of
        // hanging on "Reading text…", and enqueue ReadTextWorker for any image-only pages left PENDING.
        val pageDao = container.database.pageDao()
        val savedPages = pageDao.getPages(docId)
        var anyEmbeddedText = false
        var anyNeedsOcr = false
        runCatching {
            com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context.applicationContext)
            com.tom_roush.pdfbox.pdmodel.PDDocument.load(pdfFile).use { pd ->
                for ((idx, pageEntity) in savedPages.withIndex()) {
                    val pageNum = idx + 1
                    val extracted = if (pageNum <= pd.numberOfPages) {
                        runCatching {
                            com.tom_roush.pdfbox.text.PDFTextStripper().apply {
                                startPage = pageNum
                                endPage = pageNum
                            }.getText(pd).trim()
                        }.getOrDefault("")
                    } else {
                        ""
                    }
                    if (extracted.count { it.isLetterOrDigit() } >= 6) {
                        val langCode = io.github.syedmsidsm.smscanner.domain.ocr.OcrCoordinator
                            .detectStoredLangCode(extracted, settings.ocrLanguages)
                        pageDao.updateOcr(pageEntity.id, extracted, langCode, "DONE", null)
                        anyEmbeddedText = true
                    } else {
                        anyNeedsOcr = true
                    }
                }
            }
        }.onFailure {
            anyNeedsOcr = true
        }
        if (anyEmbeddedText) {
            container.documentRepository.rebuildSearchIndex(docId)
        }
        if (anyNeedsOcr && (runOcr || settings.readText)) {
            ReadTextWorker.enqueue(
                context = context.applicationContext,
                docId = docId,
                keepExisting = true,
                ignoreSetting = runOcr,
            )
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
