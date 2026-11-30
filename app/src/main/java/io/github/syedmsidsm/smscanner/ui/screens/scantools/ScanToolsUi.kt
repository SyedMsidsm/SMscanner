package io.github.syedmsidsm.smscanner.ui.screens.scantools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.PageSize
import io.github.syedmsidsm.smscanner.domain.scantools.QrHistoryStore
import io.github.syedmsidsm.smscanner.domain.scantools.QrParser
import io.github.syedmsidsm.smscanner.domain.scantools.ScanToolsEngine
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val ScanGreen = Color(0xFF33D69B)
private val ScanAmber = Color(0xFFE5A43B)

/**
 * Boards 6 & 7 (08 Tool screens): QR code result screen (Link, Wi-Fi, Phone, Email, SMS,
 * Location, Contact, Plain text). Links NEVER open without an explicit tap (SPEC Block 19.2).
 */
@Composable
fun QrResultScreen(
    rawContent: String,
    historyCount: Int,
    onBack: () -> Unit,
    onScanAnother: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = HoloTheme.colors
    val parsed = remember(rawContent) { QrParser.parse(rawContent) }
    var showWifiPw by remember(rawContent) { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    fun copyToClipboard(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }

    fun shareText(text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.page)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(c.actionBar)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(40.dp).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
            }
            BasicText(
                text = stringResource(R.string.scan_qr_title),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.textStrong),
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            Box(
                modifier = Modifier.size(40.dp).clickable(onClick = onOpenHistory),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("↺", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = c.textStrong))
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            // Content card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (c.isDark) Color(0xFF151515) else Color(0xFFF5F5F5))
                    .border(1.dp, c.divider)
                    .padding(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val kindLabel = when (parsed.kind) {
                        QrParser.Kind.LINK -> stringResource(R.string.scan_qr_kind_website)
                        QrParser.Kind.WIFI -> stringResource(R.string.scan_qr_kind_wifi)
                        QrParser.Kind.PHONE -> stringResource(R.string.scan_qr_kind_phone)
                        QrParser.Kind.EMAIL -> stringResource(R.string.scan_qr_kind_email)
                        QrParser.Kind.SMS -> stringResource(R.string.scan_qr_kind_sms)
                        QrParser.Kind.LOCATION -> stringResource(R.string.scan_qr_kind_location)
                        QrParser.Kind.CONTACT -> stringResource(R.string.scan_qr_kind_contact)
                        QrParser.Kind.TEXT -> stringResource(R.string.scan_qr_kind_text)
                    }
                    BasicText(
                        text = kindLabel,
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = c.secondaryText,
                        ),
                    )
                    BasicText(
                        text = when (parsed) {
                            is QrParser.ParsedQr.Wifi -> parsed.ssid
                            is QrParser.ParsedQr.Link -> parsed.url
                            else -> parsed.summary
                        },
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 17.sp, color = c.textStrong),
                    )
                    if (parsed is QrParser.ParsedQr.Wifi) {
                        BasicText(
                            text = stringResource(R.string.scan_qr_wifi_sec, parsed.security),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                        )
                    } else if (parsed is QrParser.ParsedQr.Contact) {
                        if (parsed.phone.isNotBlank()) {
                            BasicText(parsed.phone, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.secondaryText))
                        }
                        if (parsed.email.isNotBlank()) {
                            BasicText(parsed.email, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.secondaryText))
                        }
                    }
                }
            }

            // Link safety warning
            if (parsed is QrParser.ParsedQr.Link) {
                Spacer(modifier = Modifier.height(12.dp))
                BasicText(
                    text = stringResource(R.string.scan_qr_link_warn),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = ScanAmber),
                )
            }

            // Wi-Fi password row (hidden until SHOW)
            if (parsed is QrParser.ParsedQr.Wifi && parsed.password.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = stringResource(R.string.scan_qr_wifi_password),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                        )
                        BasicText(
                            text = if (showWifiPw) parsed.password else "•".repeat(parsed.password.length.coerceAtMost(14)),
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.secondaryText),
                        )
                    }
                    BasicText(
                        text = if (showWifiPw) "HIDE" else "SHOW",
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ScanGreen),
                        modifier = Modifier.clickable { showWifiPw = !showWifiPw }.padding(8.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary + secondary actions by kind
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (parsed) {
                    is QrParser.ParsedQr.Link -> {
                        QrPrimaryButton(stringResource(R.string.scan_qr_open_link)) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(parsed.url))) }
                        }
                        QrTextAction(stringResource(R.string.scan_qr_copy)) { copyToClipboard("Link", parsed.url) }
                        QrTextAction(stringResource(R.string.scan_qr_share)) { shareText(parsed.url) }
                    }
                    is QrParser.ParsedQr.Wifi -> {
                        QrPrimaryButton(stringResource(R.string.scan_qr_wifi_join)) {
                            if (parsed.password.isNotEmpty()) copyToClipboard("Wi-Fi password", parsed.password)
                            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                        }
                        if (parsed.password.isNotEmpty()) {
                            QrTextAction(stringResource(R.string.scan_qr_wifi_copy_pw)) {
                                copyToClipboard("Wi-Fi password", parsed.password)
                            }
                        }
                    }
                    is QrParser.ParsedQr.Phone -> {
                        QrPrimaryButton(stringResource(R.string.scan_qr_call)) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${parsed.number}"))) }
                        }
                        QrTextAction(stringResource(R.string.scan_qr_copy)) { copyToClipboard("Phone", parsed.number) }
                    }
                    is QrParser.ParsedQr.Email -> {
                        QrPrimaryButton(stringResource(R.string.scan_qr_email)) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${parsed.address}"))) }
                        }
                        QrTextAction(stringResource(R.string.scan_qr_copy)) { copyToClipboard("Email", parsed.address) }
                    }
                    is QrParser.ParsedQr.Sms -> {
                        QrPrimaryButton(stringResource(R.string.scan_qr_sms)) {
                            val i = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${parsed.number}")).apply {
                                if (parsed.body.isNotEmpty()) putExtra("sms_body", parsed.body)
                            }
                            runCatching { context.startActivity(i) }
                        }
                        QrTextAction(stringResource(R.string.scan_qr_copy)) { copyToClipboard("SMS", parsed.number) }
                    }
                    is QrParser.ParsedQr.Location -> {
                        QrPrimaryButton(stringResource(R.string.scan_qr_map)) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${parsed.lat},${parsed.lon}"))) }
                        }
                        QrTextAction(stringResource(R.string.scan_qr_copy)) { copyToClipboard("Location", parsed.summary) }
                    }
                    is QrParser.ParsedQr.Contact -> {
                        QrPrimaryButton(stringResource(R.string.scan_qr_contact)) {
                            val i = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                                type = ContactsContract.RawContacts.CONTENT_TYPE
                                if (parsed.name.isNotBlank()) putExtra(ContactsContract.Intents.Insert.NAME, parsed.name)
                                if (parsed.phone.isNotBlank()) putExtra(ContactsContract.Intents.Insert.PHONE, parsed.phone)
                                if (parsed.email.isNotBlank()) putExtra(ContactsContract.Intents.Insert.EMAIL, parsed.email)
                            }
                            runCatching { context.startActivity(i) }
                        }
                        QrTextAction(stringResource(R.string.scan_qr_copy)) { copyToClipboard("Contact", parsed.raw) }
                    }
                    is QrParser.ParsedQr.PlainText -> {
                        QrPrimaryButton(stringResource(R.string.scan_qr_copy)) { copyToClipboard("QR text", parsed.raw) }
                        QrTextAction(stringResource(R.string.scan_qr_share)) { shareText(parsed.raw) }
                    }
                }
            }

            if (parsed is QrParser.ParsedQr.Wifi) {
                Spacer(modifier = Modifier.height(10.dp))
                BasicText(
                    text = stringResource(R.string.scan_qr_wifi_note),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            BasicText(
                text = stringResource(R.string.scan_qr_also),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ScanGreen),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(ScanGreen))

            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onScanAnother).padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = stringResource(R.string.scan_qr_scan_another),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    modifier = Modifier.weight(1f),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenHistory).padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(
                        text = stringResource(R.string.scan_qr_history_title),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                    )
                    BasicText(
                        text = stringResource(R.string.scan_qr_history_sub, historyCount),
                        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                    )
                }
                BasicText("›", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.secondaryText))
            }
        }
    }
}

/**
 * Board 8 (08 Tool screens): QR history list (SPEC Block 19.2).
 */
@Composable
fun QrHistoryScreen(
    entries: List<QrHistoryStore.QrHistoryEntry>,
    onBack: () -> Unit,
    onOpenEntry: (QrHistoryStore.QrHistoryEntry) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    val c = HoloTheme.colors
    var confirmClear by remember { mutableStateOf(false) }
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()) }

    BackHandler(onBack = onBack)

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
                .background(c.actionBar)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(40.dp).clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                BasicText(
                    text = stringResource(R.string.scan_qr_history_title),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 19.sp, color = c.textStrong),
                )
                BasicText(
                    text = stringResource(R.string.scan_qr_history_count, entries.size),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                )
            }
            if (entries.isNotEmpty()) {
                BasicText(
                    text = stringResource(R.string.scan_qr_clear_action),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF6B6B)),
                    modifier = Modifier.clickable { confirmClear = true }.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

        BasicText(
            text = stringResource(R.string.scan_qr_history_hint),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                BasicText(
                    text = stringResource(R.string.scan_qr_history_empty),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText),
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(entries, key = { it.id }) { item ->
                    val parsed = remember(item.raw) { QrParser.parse(item.raw) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEntry(item) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = parsed.summary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            BasicText(
                                text = "${parsed.kind.name} · ${fmt.format(Date(item.scannedAt))} · ${item.source}",
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                            )
                        }
                        Box(
                            modifier = Modifier.size(36.dp).clickable { onDeleteEntry(item.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText("✕", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.secondaryText))
                        }
                    }
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
                }
            }
        }
    }

    if (confirmClear) {
        HoloDialog(
            title = stringResource(R.string.scan_qr_clear_title, entries.size),
            onDismissRequest = { confirmClear = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { confirmClear = false },
            positiveText = stringResource(R.string.scan_qr_clear_action),
            onPositive = {
                confirmClear = false
                onClearAll()
            },
        ) {
            BasicText(
                text = stringResource(R.string.scan_qr_history_hint),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, color = c.textStrong),
            )
        }
    }
}

/**
 * Board 9 (08 Tool screens): ID Card Result screen (85.6 x 54 mm on A4, ONE PAGE | TWO PAGES).
 */
@Composable
fun IdCardResultScreen(
    frontBitmap: Bitmap,
    backBitmap: Bitmap?,
    onBack: () -> Unit,
    onRetakeBack: () -> Unit,
    onSave: (onePage: Boolean) -> Unit,
) {
    val c = HoloTheme.colors
    var onePage by remember { mutableStateOf(true) }
    val combinedPreview = remember(frontBitmap, backBitmap) {
        ScanToolsEngine.renderIdCardOnePageA4(frontBitmap, backBitmap, outWidth = 720, outHeight = 1018)
    }

    BackHandler(onBack = onBack)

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
                .background(c.actionBar)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(40.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
            }
            Column(modifier = Modifier.padding(start = 4.dp)) {
                BasicText(stringResource(R.string.scan_id_title), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 19.sp, color = c.textStrong))
                BasicText(stringResource(R.string.scan_id_sub), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText))
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(14.dp))
            Image(
                bitmap = (if (onePage) combinedPreview else frontBitmap).asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(300.dp)
                    .aspectRatio(0.707f)
                    .background(Color.White)
                    .border(1.dp, c.divider),
            )
            Spacer(modifier = Modifier.height(10.dp))
            BasicText(
                text = stringResource(R.string.scan_id_caption),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(modifier = Modifier.fillMaxWidth().height(46.dp)) {
                ScanTab(stringResource(R.string.scan_id_one_page), onePage, Modifier.weight(1f)) { onePage = true }
                ScanTab(stringResource(R.string.scan_id_two_pages), !onePage, Modifier.weight(1f)) { onePage = false }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            BasicText(
                text = stringResource(R.string.scan_id_note),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, color = c.secondaryText),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRetakeBack)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = stringResource(R.string.scan_id_retake_back),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 16.sp, color = c.textStrong),
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
        }

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar)
                .clickable { onSave(onePage) },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText("✓  ${stringResource(R.string.scan_id_save)}", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ScanGreen))
        }
    }
}

/**
 * Board 10 (08 Tool screens): Book split at the fold (draggable vertical fold line + LTR/RTL).
 */
@Composable
fun BookSplitScreen(
    spreads: List<Bitmap>,
    onBack: () -> Unit,
    onCropSpread: (index: Int, currentBitmap: Bitmap) -> Unit,
    onContinue: (adjustedSpreads: List<Bitmap>, folds: List<Float>, rightToLeft: Boolean) -> Unit,
) {
    val c = HoloTheme.colors
    val density = LocalDensity.current
    var currentIdx by remember { mutableIntStateOf(0) }
    var workingSpreads by remember(spreads) { mutableStateOf(spreads) }
    var folds by remember(spreads) {
        mutableStateOf(spreads.map { ScanToolsEngine.detectBookFoldFraction(it) })
    }
    var rightToLeft by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var areaSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }

    BackHandler(onBack = onBack)

    val spread = workingSpreads.getOrNull(currentIdx) ?: return
    val currentFold = folds.getOrElse(currentIdx) { 0.5f }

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
                .background(c.actionBar)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(40.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                BasicText(stringResource(R.string.scan_book_title), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 19.sp, color = c.textStrong))
                BasicText(
                    text = stringResource(R.string.scan_book_sub, currentIdx + 1, workingSpreads.size),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                )
            }
            BasicText(
                text = stringResource(R.string.scan_book_crop),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ScanGreen),
                modifier = Modifier
                    .clickable(enabled = !isSaving) { onCropSpread(currentIdx, spread) }
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
            BasicText(
                text = stringResource(R.string.scan_book_rotate),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ScanGreen),
                modifier = Modifier
                    .clickable(enabled = !isSaving) {
                        val rotated = ScanToolsEngine.rotateBitmap90(spread)
                        workingSpreads = workingSpreads.toMutableList().also { it[currentIdx] = rotated }
                        folds = folds.toMutableList().also { it[currentIdx] = ScanToolsEngine.detectBookFoldFraction(rotated) }
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
            if (workingSpreads.size > 1) {
                BasicText(
                    text = "‹",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = if (currentIdx > 0) c.textStrong else c.secondaryText),
                    modifier = Modifier.clickable(enabled = currentIdx > 0) { currentIdx-- }.padding(10.dp),
                )
                BasicText(
                    text = "›",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 22.sp, color = if (currentIdx < workingSpreads.lastIndex) c.textStrong else c.secondaryText),
                    modifier = Modifier.clickable(enabled = currentIdx < workingSpreads.lastIndex) { currentIdx++ }.padding(10.dp),
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

        // Full-fit spread + 1:1 tap-or-drag green fold line (works identically for landscape & portrait spreads)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF1F1C18))
                .onSizeChanged { areaSize = it },
            contentAlignment = Alignment.Center,
        ) {
            val padPx = with(density) { 16.dp.toPx() }
            val availW = (areaSize.width.toFloat() - 2f * padPx).coerceAtLeast(1f)
            val availH = (areaSize.height.toFloat() - 2f * padPx).coerceAtLeast(1f)
            val imgAspect = spread.width.toFloat() / spread.height.coerceAtLeast(1).toFloat()
            val availAspect = availW / availH
            val dispW: Float
            val dispH: Float
            if (imgAspect > availAspect) {
                dispW = availW
                dispH = availW / imgAspect
            } else {
                dispH = availH
                dispW = availH * imgAspect
            }
            val leftOff = (areaSize.width.toFloat() - dispW) * 0.5f
            val topOff = (areaSize.height.toFloat() - dispH) * 0.5f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(currentIdx, spread, areaSize) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            fun setFoldFromX(px: Float) {
                                val next = ((px - leftOff) / dispW.coerceAtLeast(1f)).coerceIn(0.15f, 0.85f)
                                folds = folds.toMutableList().also { it[currentIdx] = next }
                            }
                            down.consume()
                            setFoldFromX(down.position.x)
                            drag(down.id) { change ->
                                change.consume()
                                setFoldFromX(change.position.x)
                            }
                        }
                    },
            ) {
                Image(
                    bitmap = spread.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                )
                // Dashed vertical green fold line + border around spread
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val foldX = leftOff + dispW * currentFold
                    drawLine(
                        color = ScanGreen,
                        start = Offset(foldX, topOff),
                        end = Offset(foldX, topOff + dispH),
                        strokeWidth = 3.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    )
                }
                // Draggable circular green grip handle on the fold line
                val handleRadiusPx = with(density) { 18.dp.toPx() }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (leftOff + dispW * currentFold - handleRadiusPx).roundToInt(),
                                (topOff + dispH * 0.5f - handleRadiusPx).roundToInt(),
                            )
                        }
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ScanGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText("⋮⋮", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A0A0A)))
                }
                // Page A & B badges centered on the left and right halves of the spread
                val badgeHalfPx = with(density) { 15.dp.toPx() }
                val leftBadge = if (rightToLeft) "2" else "1"
                val rightBadge = if (rightToLeft) "1" else "2"
                val badgeY = (topOff + dispH - with(density) { 42.dp.toPx() }).roundToInt()
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (leftOff + dispW * currentFold * 0.5f - badgeHalfPx).roundToInt(),
                                badgeY,
                            )
                        }
                        .size(30.dp)
                        .background(ScanGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(leftBadge, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A0A0A)))
                }
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (leftOff + dispW * (currentFold + (1f - currentFold) * 0.5f) - badgeHalfPx).roundToInt(),
                                badgeY,
                            )
                        }
                        .size(30.dp)
                        .background(ScanGreen),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(rightBadge, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0A0A0A)))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth().height(46.dp)) {
            ScanTab(stringResource(R.string.scan_book_ltr), !rightToLeft, Modifier.weight(1f)) { rightToLeft = false }
            ScanTab(stringResource(R.string.scan_book_rtl), rightToLeft, Modifier.weight(1f)) { rightToLeft = true }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

        BasicText(
            text = stringResource(R.string.scan_book_hint),
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar)
                .clickable(enabled = !isSaving) {
                    isSaving = true
                    onContinue(workingSpreads, folds, rightToLeft)
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = if (isSaving) "…" else "✓  ${stringResource(R.string.scan_book_continue, workingSpreads.size * 2)}",
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ScanGreen),
            )
        }
    }
}

/**
 * Board 11 (08 Tool screens): Customizable Collage builder
 * (5 layouts, portrait/landscape, 3 spacings, rounded corners, background color,
 *  and per-slot tap-to-select, drag-to-pan, zoom, rotate, fit/fill, swap, add/remove photos).
 */
@Composable
fun CollageScreen(
    initialBitmaps: List<Bitmap>,
    onBack: () -> Unit,
    onMakeCollage: (Bitmap, PageSize) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = HoloTheme.colors
    var orderedBitmaps by remember(initialBitmaps) { mutableStateOf(initialBitmaps) }
    var transforms by remember(initialBitmaps) {
        mutableStateOf(List(initialBitmaps.size) { ScanToolsEngine.CollageSlotTransform() })
    }
    var layout by remember(initialBitmaps.size) {
        mutableStateOf(
            when {
                initialBitmaps.size <= 2 -> ScanToolsEngine.CollageLayout.TWO_STACKED
                initialBitmaps.size == 3 -> ScanToolsEngine.CollageLayout.ONE_BIG_TWO_SMALL
                initialBitmaps.size <= 4 -> ScanToolsEngine.CollageLayout.FOUR_GRID
                else -> ScanToolsEngine.CollageLayout.SIX_GRID
            },
        )
    }
    var spacing by remember { mutableStateOf(ScanToolsEngine.CollageSpacing.THIN) }
    var pageSize by remember { mutableStateOf(PageSize.A4) }
    var landscape by remember { mutableStateOf(false) }
    var roundedCorners by remember { mutableStateOf(false) }
    var bgColorInt by remember { mutableIntStateOf(android.graphics.Color.WHITE) }
    var selectedSlot by remember { mutableIntStateOf(0) }
    var swapMode by remember { mutableStateOf(false) }
    var showPageSizeDialog by remember { mutableStateOf(false) }
    var previewSizePx by remember { mutableStateOf(Pair(1f, 1f)) }

    BackHandler(onBack = onBack)

    val addPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val added = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        val tmp = java.io.File(context.cacheDir, "collage_add_${System.nanoTime()}.jpg")
                        try {
                            if (io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation.copyUriToUprightJpeg(context.contentResolver, uri, tmp)) {
                                io.github.syedmsidsm.smscanner.domain.scan.ImageOrientation.decodeThumbnail(tmp, 1200)
                            } else {
                                null
                            }
                        } finally {
                            tmp.delete()
                        }
                    }
                }
                if (added.isNotEmpty()) {
                    orderedBitmaps = orderedBitmaps + added
                    transforms = transforms + List(added.size) { ScanToolsEngine.CollageSlotTransform() }
                }
            }
        }
    }

    fun updateSlotTransform(idx: Int, block: (ScanToolsEngine.CollageSlotTransform) -> ScanToolsEngine.CollageSlotTransform) {
        if (idx !in orderedBitmaps.indices) return
        val cur = transforms.toMutableList()
        while (cur.size < orderedBitmaps.size) cur.add(ScanToolsEngine.CollageSlotTransform())
        cur[idx] = block(cur[idx])
        transforms = cur
    }

    fun swapSlots(a: Int, b: Int) {
        if (a == b || a !in orderedBitmaps.indices || b !in orderedBitmaps.indices) return
        val bmps = orderedBitmaps.toMutableList()
        val tmpB = bmps[a]; bmps[a] = bmps[b]; bmps[b] = tmpB
        orderedBitmaps = bmps

        val ts = transforms.toMutableList()
        while (ts.size < bmps.size) ts.add(ScanToolsEngine.CollageSlotTransform())
        val tmpT = ts[a]; ts[a] = ts[b]; ts[b] = tmpT
        transforms = ts
    }

    val safeSelected = selectedSlot.coerceIn(0, (orderedBitmaps.size - 1).coerceAtLeast(0))
    val activeTransform = transforms.getOrElse(safeSelected) { ScanToolsEngine.CollageSlotTransform() }
    val slotRects = remember(layout, spacing) { ScanToolsEngine.collageSlotRects(layout, spacing) }
    val previewBmp = remember(orderedBitmaps, transforms, layout, spacing, bgColorInt, roundedCorners, landscape) {
        ScanToolsEngine.renderCollageBitmap(
            bitmaps = orderedBitmaps,
            layout = layout,
            spacing = spacing,
            transforms = transforms,
            backgroundColor = bgColorInt,
            roundedCorners = roundedCorners,
            landscape = landscape,
            outWidth = 600,
            outHeight = 848,
        )
    }

    val bgOptions = remember {
        listOf(
            android.graphics.Color.WHITE to Color.White,
            0xFFF7F2E7.toInt() to Color(0xFFF7F2E7),
            0xFFE5E5E5.toInt() to Color(0xFFE5E5E5),
            0xFF2B2B2B.toInt() to Color(0xFF2B2B2B),
            android.graphics.Color.BLACK to Color.Black,
        )
    }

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
                .background(c.actionBar)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.size(40.dp).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
                BasicText("‹", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 26.sp, color = c.textStrong))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                BasicText(stringResource(R.string.scan_collage_title), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 19.sp, color = c.textStrong))
                BasicText(stringResource(R.string.scan_collage_sub, orderedBitmaps.size), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText))
            }
            BasicText(
                text = stringResource(R.string.scan_collage_add_photo),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ScanGreen),
                modifier = Modifier
                    .clickable {
                        addPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            // Interactive collage preview: tap any slot to select/swap, drag to pan selected slot
            val aspect = if (landscape) 1.414f else 0.707f
            Box(
                modifier = Modifier
                    .height(if (landscape) 200.dp else 255.dp)
                    .aspectRatio(aspect)
                    .background(Color(bgColorInt))
                    .border(1.dp, c.divider)
                    .onSizeChanged { previewSizePx = it.width.toFloat().coerceAtLeast(1f) to it.height.toFloat().coerceAtLeast(1f) }
                    .pointerInput(slotRects, orderedBitmaps.size, swapMode, safeSelected) {
                        detectTapGestures { pos ->
                            val nx = pos.x / previewSizePx.first
                            val ny = pos.y / previewSizePx.second
                            val hit = slotRects.indexOfFirst { r -> nx in r.left..r.right && ny in r.top..r.bottom }
                            if (hit in orderedBitmaps.indices) {
                                if (swapMode && hit != safeSelected) {
                                    swapSlots(safeSelected, hit)
                                    selectedSlot = hit
                                    swapMode = false
                                } else {
                                    selectedSlot = hit
                                }
                            }
                        }
                    }
                    .pointerInput(safeSelected, slotRects) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val r = slotRects.getOrNull(safeSelected) ?: return@detectDragGestures
                            val slotW = (r.width() * previewSizePx.first).coerceAtLeast(1f)
                            val slotH = (r.height() * previewSizePx.second).coerceAtLeast(1f)
                            updateSlotTransform(safeSelected) { cur ->
                                cur.copy(
                                    panX = (cur.panX + dragAmount.x / slotW).coerceIn(-1f, 1f),
                                    panY = (cur.panY + dragAmount.y / slotH).coerceIn(-1f, 1f),
                                )
                            }
                        }
                    },
            ) {
                Image(
                    bitmap = previewBmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
                // Green highlight rectangle around the currently selected slot
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = slotRects.getOrNull(safeSelected) ?: return@Canvas
                    drawRect(
                        color = if (swapMode) ScanAmber else ScanGreen,
                        topLeft = Offset(r.left * size.width, r.top * size.height),
                        size = androidx.compose.ui.geometry.Size(r.width() * size.width, r.height() * size.height),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx()),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            BasicText(
                text = if (swapMode) stringResource(R.string.scan_collage_swap_hint) else stringResource(R.string.scan_collage_custom_hint),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 11.5.sp, color = if (swapMode) ScanAmber else c.secondaryText),
            )

            // Selected photo customization toolbar (Zoom -, Zoom +, Rotate, Fill/Fit, Swap, Reset, Remove)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CollageToolChip("−") {
                    updateSlotTransform(safeSelected) { it.copy(zoom = (it.zoom - 0.15f).coerceAtLeast(0.5f)) }
                }
                CollageToolChip("+") {
                    updateSlotTransform(safeSelected) { it.copy(zoom = (it.zoom + 0.15f).coerceAtMost(2.8f)) }
                }
                CollageToolChip("↻ 90°") {
                    updateSlotTransform(safeSelected) { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) }
                }
                CollageToolChip(
                    label = if (activeTransform.fitInside) stringResource(R.string.scan_collage_fit) else stringResource(R.string.scan_collage_fill),
                    active = activeTransform.fitInside,
                ) {
                    updateSlotTransform(safeSelected) { it.copy(fitInside = !it.fitInside, panX = 0f, panY = 0f, zoom = 1f) }
                }
                if (orderedBitmaps.size >= 2) {
                    CollageToolChip(stringResource(R.string.scan_collage_swap), active = swapMode) {
                        swapMode = !swapMode
                    }
                }
                CollageToolChip(stringResource(R.string.scan_collage_reset)) {
                    updateSlotTransform(safeSelected) { ScanToolsEngine.CollageSlotTransform() }
                }
                if (orderedBitmaps.size > 1) {
                    CollageToolChip("✕") {
                        val bmps = orderedBitmaps.toMutableList().also { it.removeAt(safeSelected) }
                        val ts = transforms.toMutableList().also { if (safeSelected < it.size) it.removeAt(safeSelected) }
                        orderedBitmaps = bmps
                        transforms = ts
                        selectedSlot = safeSelected.coerceAtMost(bmps.lastIndex)
                        swapMode = false
                    }
                }
            }

            // 5 layout selector tiles
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (opt in ScanToolsEngine.CollageLayout.entries) {
                    val sel = layout == opt
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .background(if (sel) Color(0xFF13261F) else Color(0xFF161616))
                            .border(if (sel) 2.dp else 1.dp, if (sel) ScanGreen else c.divider)
                            .clickable { layout = opt }
                            .padding(4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = opt.label,
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 11.sp,
                                color = if (sel) ScanGreen else c.textStrong,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            // Orientation + Rounded corners + Background colour row
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CollageToolChip(
                        label = if (landscape) stringResource(R.string.scan_collage_landscape) else stringResource(R.string.scan_collage_portrait),
                        active = landscape,
                    ) { landscape = !landscape }
                    CollageToolChip(
                        label = stringResource(R.string.scan_collage_rounded),
                        active = roundedCorners,
                    ) { roundedCorners = !roundedCorners }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    for ((colInt, col) in bgOptions) {
                        val sel = bgColorInt == colInt
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(col)
                                .border(if (sel) 2.5.dp else 1.dp, if (sel) ScanGreen else c.divider, CircleShape)
                                .clickable { bgColorInt = colInt },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                BasicText(
                    text = stringResource(R.string.scan_collage_spacing),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ScanGreen),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(ScanGreen))
            }
            Row(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                ScanTab(stringResource(R.string.scan_collage_none), spacing == ScanToolsEngine.CollageSpacing.NONE, Modifier.weight(1f)) {
                    spacing = ScanToolsEngine.CollageSpacing.NONE
                }
                ScanTab(stringResource(R.string.scan_collage_thin), spacing == ScanToolsEngine.CollageSpacing.THIN, Modifier.weight(1f)) {
                    spacing = ScanToolsEngine.CollageSpacing.THIN
                }
                ScanTab(stringResource(R.string.scan_collage_wide), spacing == ScanToolsEngine.CollageSpacing.WIDE, Modifier.weight(1f)) {
                    spacing = ScanToolsEngine.CollageSpacing.WIDE
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPageSizeDialog = true }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    BasicText(stringResource(R.string.scan_collage_page_size), style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong))
                    BasicText(pageSize.name, style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText))
                }
                BasicText("›", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 20.sp, color = c.secondaryText))
            }
        }

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.actionBarEdge))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(c.actionBar)
                .clickable {
                    val full = ScanToolsEngine.renderCollageBitmap(
                        bitmaps = orderedBitmaps,
                        layout = layout,
                        spacing = spacing,
                        transforms = transforms,
                        backgroundColor = bgColorInt,
                        roundedCorners = roundedCorners,
                        landscape = landscape,
                    )
                    onMakeCollage(full, pageSize)
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText("✓  ${stringResource(R.string.scan_collage_make)}", style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ScanGreen))
        }
    }

    if (showPageSizeDialog) {
        HoloDialog(
            title = stringResource(R.string.scan_collage_page_size),
            onDismissRequest = { showPageSizeDialog = false },
            negativeText = stringResource(R.string.viewer_cancel),
            onNegative = { showPageSizeDialog = false },
        ) {
            Column {
                for (ps in listOf(PageSize.A4, PageSize.LETTER, PageSize.LEGAL, PageSize.A5)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                pageSize = ps
                                showPageSizeDialog = false
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        BasicText(
                            text = ps.name,
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 15.sp,
                                color = if (ps == pageSize) ScanGreen else c.textStrong,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CollageToolChip(label: String, active: Boolean = false, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Box(
        modifier = Modifier
            .background(if (active) Color(0xFF13261F) else if (c.isDark) Color(0xFF1E1E1E) else Color(0xFFEBEBEB))
            .border(1.dp, if (active) ScanGreen else c.divider)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) ScanGreen else c.textStrong,
            ),
        )
    }
}

@Composable
private fun QrPrimaryButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(Color(0xFF1F7A5A))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White),
        )
    }
}

@Composable
private fun QrTextAction(label: String, onClick: () -> Unit) {
    BasicText(
        text = label,
        style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ScanGreen),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
    )
}

@Composable
private fun ScanTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = HoloTheme.colors
    Box(
        modifier = modifier.fillMaxHeight().clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) ScanGreen else c.secondaryText,
            ),
        )
        if (selected) {
            Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp).background(ScanGreen))
        }
    }
}
