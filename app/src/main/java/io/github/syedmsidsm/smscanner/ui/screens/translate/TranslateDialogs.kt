package io.github.syedmsidsm.smscanner.ui.screens.translate

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.domain.translate.TranslateLang
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloDialog
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.HoloTheme

private val TranslateGreen = Color(0xFF33D69B)

/**
 * 08 Board 12: "Translate to" radio dialog.
 * Lists all 4 languages with native names; the document's own language is greyed out and disabled.
 */
@Composable
fun TranslateToDialog(
    sourceLang: TranslateLang,
    pageCount: Int,
    onSourceLangChange: (TranslateLang) -> Unit = {},
    onDismiss: () -> Unit,
    onTranslate: (targetLang: TranslateLang) -> Unit,
) {
    val c = HoloTheme.colors
    var selected by remember(sourceLang) {
        mutableStateOf(if (sourceLang == TranslateLang.ENGLISH) TranslateLang.URDU else TranslateLang.ENGLISH)
    }

    HoloDialog(
        title = stringResource(R.string.translate_to_title),
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.viewer_cancel),
        onNegative = onDismiss,
        positiveText = stringResource(R.string.translate_action),
        onPositive = { onTranslate(selected) },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val pagesText = if (pageCount == 1) {
                stringResource(R.string.translate_from_sub_one, sourceLang.displayName)
            } else {
                stringResource(R.string.translate_from_sub_many, sourceLang.displayName, pageCount)
            }
            BasicText(
                text = pagesText,
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 6.dp),
            )
            // Explicit FROM language chips so user can see & switch source language in 1 tap
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (lang in TranslateLang.entries) {
                    val isSrc = lang == sourceLang
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (isSrc) Color(0xFF13261F) else Color.Transparent)
                            .border(1.dp, if (isSrc) TranslateGreen else c.divider)
                            .clickable { onSourceLangChange(lang) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = lang.displayName,
                            style = TextStyle(
                                fontFamily = HoloFonts.Roboto,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSrc) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSrc) TranslateGreen else c.secondaryText,
                            ),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))

            for (lang in TranslateLang.entries) {
                val isSource = lang == sourceLang
                val isSelected = selected == lang && !isSource
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isSource, role = Role.RadioButton) { selected = lang }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BasicText(
                                text = lang.displayName,
                                style = TextStyle(
                                    fontFamily = HoloFonts.Roboto,
                                    fontSize = 16.sp,
                                    color = if (isSource) c.secondaryText.copy(alpha = 0.55f) else c.textStrong,
                                ),
                            )
                            if (lang.nativeName.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(10.dp))
                                val nativeFont = when (lang) {
                                    TranslateLang.ARABIC -> HoloFonts.NotoArabic
                                    TranslateLang.URDU -> HoloFonts.NotoUrdu
                                    TranslateLang.KANNADA -> HoloFonts.NotoKannada
                                    TranslateLang.ENGLISH -> HoloFonts.Roboto
                                }
                                BasicText(
                                    text = lang.nativeName,
                                    style = TextStyle(
                                        fontFamily = nativeFont,
                                        fontSize = 15.sp,
                                        color = if (isSource) c.secondaryText.copy(alpha = 0.45f) else c.secondaryText,
                                    ),
                                )
                            }
                        }
                        if (isSource) {
                            Spacer(modifier = Modifier.height(2.dp))
                            BasicText(
                                text = stringResource(R.string.translate_already_in, lang.displayName),
                                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText.copy(alpha = 0.65f)),
                            )
                        }
                    }
                    // Holo radio ring
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .border(
                                width = 2.dp,
                                color = when {
                                    isSource -> c.secondaryText.copy(alpha = 0.35f)
                                    isSelected -> TranslateGreen
                                    else -> c.secondaryText
                                },
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(TranslateGreen),
                            )
                        }
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }
        }
    }
}

/**
 * Tools Board 3: First-time language pack download confirmation dialog ("Download Urdu?").
 */
@Composable
fun DownloadLanguagePackDialog(
    missingLanguages: List<TranslateLang>,
    wifiOnly: Boolean,
    isDownloading: Boolean,
    onWifiOnlyChange: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirmDownload: () -> Unit,
) {
    val c = HoloTheme.colors
    val names = missingLanguages.joinToString(" & ") { it.displayName }
    val totalMb = missingLanguages.sumOf { it.approxMb }
    HoloDialog(
        title = stringResource(R.string.translate_dl_title, names),
        onDismissRequest = { if (!isDownloading) onDismiss() },
        negativeText = stringResource(R.string.viewer_cancel),
        onNegative = onDismiss,
        positiveText = if (isDownloading) stringResource(R.string.translate_downloading_btn) else stringResource(R.string.translate_dl_action),
        onPositive = { if (!isDownloading) onConfirmDownload() },
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            BasicText(
                text = stringResource(R.string.translate_dl_body1, names, totalMb),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, lineHeight = 22.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(10.dp))
            BasicText(
                text = stringResource(R.string.translate_dl_body2),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, lineHeight = 19.sp, color = c.secondaryText),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isDownloading, role = Role.Checkbox) { onWifiOnlyChange(!wifiOnly) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HoloCheckbox(
                    checked = !wifiOnly,
                    onCheckedChange = { allowData -> if (!isDownloading) onWifiOnlyChange(!allowData) },
                )
                Spacer(modifier = Modifier.width(10.dp))
                BasicText(
                    text = stringResource(R.string.translate_dl_allow_mobile_data),
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 13.5.sp, color = c.textStrong),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/**
 * 08 Board 13: Page-by-page translation progress dialog with CANCEL.
 */
@Composable
fun TranslatingProgressDialog(
    sourceLang: TranslateLang,
    targetLang: TranslateLang,
    donePages: Int,
    totalPages: Int,
    onCancel: () -> Unit,
) {
    val c = HoloTheme.colors
    val safeTotal = totalPages.coerceAtLeast(1)
    val currentPage = (donePages + 1).coerceAtMost(safeTotal)
    val fraction = (donePages.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    val pct = (fraction * 100f).toInt()

    HoloDialog(
        title = stringResource(R.string.translate_progress_title),
        onDismissRequest = {},
        negativeText = stringResource(R.string.viewer_cancel),
        onNegative = onCancel,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            BasicText(
                text = stringResource(R.string.translate_progress_page, currentPage, safeTotal),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.sp, color = c.textStrong),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(c.divider),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.06f))
                        .fillMaxHeight()
                        .background(TranslateGreen),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                BasicText(
                    text = "${sourceLang.displayName} → ${targetLang.displayName}",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
                BasicText(
                    text = "$pct%",
                    style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            BasicText(
                text = stringResource(R.string.translate_progress_offline_note),
                style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.5.sp, color = c.secondaryText),
            )
        }
    }
}

/**
 * Settings Board 8 companion dialog: manage downloaded offline translation language packs (Add / Remove).
 */
@Composable
fun ManageTranslateLanguagesDialog(
    downloaded: Set<TranslateLang>,
    busyLang: TranslateLang?,
    onDownload: (TranslateLang) -> Unit,
    onRemove: (TranslateLang) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = HoloTheme.colors
    HoloDialog(
        title = stringResource(R.string.settings_translate_langs_title),
        onDismissRequest = onDismiss,
        negativeText = stringResource(R.string.viewer_cancel),
        onNegative = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            for (lang in TranslateLang.entries) {
                val isDownloaded = lang in downloaded
                val isBusy = busyLang == lang
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        BasicText(
                            text = if (lang.nativeName.isNotEmpty()) "${lang.displayName}  ${lang.nativeName}" else lang.displayName,
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 15.5.sp, color = c.textStrong),
                        )
                        BasicText(
                            text = when {
                                isBusy -> stringResource(R.string.translate_working)
                                isDownloaded -> stringResource(R.string.settings_translate_pack_installed, lang.approxMb)
                                else -> stringResource(R.string.settings_translate_pack_not_installed, lang.approxMb)
                            },
                            style = TextStyle(fontFamily = HoloFonts.Roboto, fontSize = 12.sp, color = c.secondaryText),
                        )
                    }
                    BasicText(
                        text = when {
                            isBusy -> "…"
                            isDownloaded -> stringResource(R.string.settings_translate_remove)
                            else -> stringResource(R.string.translate_dl_action)
                        },
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDownloaded) Color(0xFFFF6B6B) else TranslateGreen,
                        ),
                        modifier = Modifier
                            .clickable(enabled = busyLang == null) {
                                if (isDownloaded) onRemove(lang) else onDownload(lang)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.divider))
            }
        }
    }
}
