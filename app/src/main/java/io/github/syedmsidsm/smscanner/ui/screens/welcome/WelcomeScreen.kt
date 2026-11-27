package io.github.syedmsidsm.smscanner.ui.screens.welcome

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.BuildConfig
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.ui.holo.HoloCheckbox
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.launch

/**
 * Three first-run welcome pages matching docs/design/opening-screen/boards/Welcome{,2,3}.html.
 */
@Composable
fun WelcomeScreen(
    onSkip: (updateCheck: Boolean) -> Unit,
    onFinish: (updateCheck: Boolean) -> Unit,
) {
    val isGithub = BuildConfig.IS_GITHUB_FLAVOR
    var updateChecked by remember { mutableStateOf(isGithub) }
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0C0C))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top-left logo + wordmark (32 dp logo, 18 sp SMscanner)
        Row(
            modifier = Modifier.padding(start = 24.dp, top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SMscannerLogo(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
            BasicText(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(stringResource(R.string.app_brand_sm))
                    }
                    withStyle(SpanStyle(fontWeight = FontWeight.Light)) {
                        append(stringResource(R.string.app_brand_scanner))
                    }
                },
                style = TextStyle(
                    fontFamily = HoloFonts.Roboto,
                    fontSize = 18.sp,
                    color = Color.White,
                ),
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) { page ->
            when (page) {
                0 -> WelcomePage1()
                1 -> WelcomePage2()
                else -> WelcomePage3(
                    isGithub = isGithub,
                    updateChecked = updateChecked,
                    onUpdateCheckedChange = { updateChecked = it },
                )
            }
        }

        // 3 pager indicator dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 26.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (pagerState.currentPage == index) Color(0xFF33D69B) else Color(0xFF4A4A4A)),
                )
            }
        }

        // Bottom 70 dp Holo 2-button bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xFF2A2A2A)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(70.dp)
                .background(Color(0xFF1C1C1C)),
        ) {
            val isLast = pagerState.currentPage == 2
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button) {
                        if (isLast) {
                            scope.launch { pagerState.animateScrollToPage(1) }
                        } else {
                            onSkip(if (isGithub) updateChecked else false)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(if (isLast) R.string.welcome_back else R.string.welcome_skip),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.84.sp,
                        color = Color.White,
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF3A3A3A)),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(role = Role.Button) {
                        if (isLast) {
                            onFinish(if (isGithub) updateChecked else false)
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = stringResource(if (isLast) R.string.welcome_get_started else R.string.welcome_next),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = 0.84.sp,
                        color = Color(0xFF33D69B),
                    ),
                )
            }
        }
    }
}

@Composable
private fun WelcomePage1() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(modifier = Modifier.size(260.dp)) {
            val s = size.width / 300f
            rotate(degrees = -4f) {
                drawRect(
                    color = Color.White,
                    topLeft = Offset(85f * s, 55f * s),
                    size = Size(130f * s, 190f * s),
                )
                drawRect(
                    color = Color(0xFF1F6F52),
                    topLeft = Offset(98f * s, 70f * s),
                    size = Size(56f * s, 8f * s),
                )
                val lines = listOf(
                    90f to 104f, 102f to 90f, 114f to 100f, 126f to 80f, 138f to 96f,
                    160f to 104f, 172f to 84f, 184f to 100f, 196f to 70f,
                )
                for ((y, w) in lines) {
                    drawRect(
                        color = Color(0xFFBDBDBD),
                        topLeft = Offset(98f * s, y * s),
                        size = Size(w * s, 4f * s),
                    )
                }
                drawRect(
                    color = Color(0xFFF2DE6B),
                    topLeft = Offset(140f * s, 220f * s),
                    size = Size(62f * s, 10f * s),
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.32f),
                    topLeft = Offset(85f * s, 150f * s),
                    size = Size(130f * s, 95f * s),
                )
            }
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x0033D69B), Color(0x5733D69B)),
                    startY = 118f * s,
                    endY = 148f * s,
                ),
                topLeft = Offset(50f * s, 118f * s),
                size = Size(200f * s, 30f * s),
            )
            drawRoundRect(
                color = Color(0xFF33D69B),
                topLeft = Offset(50f * s, 147f * s),
                size = Size(200f * s, 4f * s),
                cornerRadius = CornerRadius(2f * s, 2f * s),
            )
            val corners = Path().apply {
                moveTo(60f * s, 70f * s); lineTo(60f * s, 30f * s); lineTo(100f * s, 30f * s)
                moveTo(200f * s, 30f * s); lineTo(240f * s, 30f * s); lineTo(240f * s, 70f * s)
                moveTo(240f * s, 230f * s); lineTo(240f * s, 270f * s); lineTo(200f * s, 270f * s)
                moveTo(100f * s, 270f * s); lineTo(60f * s, 270f * s); lineTo(60f * s, 230f * s)
            }
            drawPath(
                path = corners,
                color = Color.White,
                style = Stroke(width = 6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        Spacer(modifier = Modifier.height(28.dp))
        WelcomeTitleAndBody(
            title = stringResource(R.string.welcome_1_title),
            body = stringResource(R.string.welcome_1_body),
        )
    }
}

@Composable
private fun WelcomePage2() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LanguageSampleCard(
                code = stringResource(R.string.welcome_2_code_en),
                sample = stringResource(R.string.welcome_2_sample_en),
                fontFamily = HoloFonts.Roboto,
                rtl = false,
            )
            LanguageSampleCard(
                code = stringResource(R.string.welcome_2_code_ar),
                sample = stringResource(R.string.welcome_2_sample_ar),
                fontFamily = HoloFonts.NotoArabic,
                rtl = true,
            )
            LanguageSampleCard(
                code = stringResource(R.string.welcome_2_code_ur),
                sample = stringResource(R.string.welcome_2_sample_ur),
                fontFamily = HoloFonts.NotoUrdu,
                rtl = true,
            )
            LanguageSampleCard(
                code = stringResource(R.string.welcome_2_code_kn),
                sample = stringResource(R.string.welcome_2_sample_kn),
                fontFamily = HoloFonts.NotoKannada,
                rtl = false,
            )
        }
        Spacer(modifier = Modifier.height(36.dp))
        WelcomeTitleAndBody(
            title = stringResource(R.string.welcome_2_title),
            body = stringResource(R.string.welcome_2_body),
        )
    }
}

@Composable
private fun LanguageSampleCard(
    code: String,
    sample: String,
    fontFamily: FontFamily,
    rtl: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(Color(0xFF1C1C1C))
            .border(1.dp, Color(0xFF2A2A2A))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BasicText(
            text = code,
            modifier = Modifier.width(28.dp),
            style = TextStyle(
                fontFamily = HoloFonts.Roboto,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                letterSpacing = 0.72.sp,
                color = Color(0xFF33D69B),
            ),
        )
        CompositionLocalProvider(
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            BasicText(
                text = sample,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = fontFamily,
                    fontSize = 19.sp,
                    color = Color.White,
                ),
            )
        }
    }
}

@Composable
private fun WelcomePage3(
    isGithub: Boolean,
    updateChecked: Boolean,
    onUpdateCheckedChange: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Canvas(modifier = Modifier.size(240.dp)) {
            val s = size.width / 300f
            drawRoundRect(
                color = Color(0xFF141414),
                topLeft = Offset(95f * s, 30f * s),
                size = Size(110f * s, 220f * s),
                cornerRadius = CornerRadius(16f * s, 16f * s),
            )
            drawRoundRect(
                color = Color(0xFF6A6A6A),
                topLeft = Offset(95f * s, 30f * s),
                size = Size(110f * s, 220f * s),
                cornerRadius = CornerRadius(16f * s, 16f * s),
                style = Stroke(width = 4f * s),
            )
            drawRoundRect(
                color = Color(0xFF3A3A3A),
                topLeft = Offset(135f * s, 40f * s),
                size = Size(30f * s, 5f * s),
                cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
            )
            drawRect(
                color = Color.White,
                topLeft = Offset(118f * s, 70f * s),
                size = Size(64f * s, 86f * s),
            )
            drawRect(
                color = Color(0xFF1F6F52),
                topLeft = Offset(126f * s, 80f * s),
                size = Size(28f * s, 5f * s),
            )
            val lines = listOf(93f to 48f, 102f to 40f, 111f to 46f, 120f to 34f)
            for ((y, w) in lines) {
                drawRect(
                    color = Color(0xFFBDBDBD),
                    topLeft = Offset(126f * s, y * s),
                    size = Size(w * s, 3f * s),
                )
            }
            val shield = Path().apply {
                moveTo(200f * s, 160f * s)
                lineTo(236f * s, 172f * s)
                lineTo(236f * s, 202f * s)
                cubicTo(236f * s, 226f * s, 220f * s, 240f * s, 200f * s, 248f * s)
                cubicTo(180f * s, 240f * s, 164f * s, 226f * s, 164f * s, 202f * s)
                lineTo(164f * s, 172f * s)
                close()
            }
            drawPath(shield, color = Color(0xFF33D69B))
            drawPath(shield, color = Color(0xFF0C0C0C), style = Stroke(width = 4f * s))
            val tick = Path().apply {
                moveTo(184f * s, 204f * s)
                lineTo(196f * s, 216f * s)
                lineTo(218f * s, 192f * s)
            }
            drawPath(
                tick,
                color = Color(0xFF0C0C0C),
                style = Stroke(width = 7f * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        WelcomeTitleAndBody(
            title = stringResource(R.string.welcome_3_title),
            body = stringResource(if (isGithub) R.string.welcome_3_body else R.string.welcome_3_body_fdroid),
        )
        if (isGithub) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .background(Color(0xFF141414))
                    .border(1.dp, Color(0xFF2A2A2A))
                    .clickable(role = Role.Checkbox) { onUpdateCheckedChange(!updateChecked) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HoloCheckbox(checked = updateChecked, onCheckedChange = onUpdateCheckedChange)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = stringResource(R.string.welcome_3_update_title),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 15.sp,
                            color = Color.White,
                        ),
                    )
                    BasicText(
                        text = stringResource(R.string.welcome_3_update_summary),
                        style = TextStyle(
                            fontFamily = HoloFonts.Roboto,
                            fontSize = 12.sp,
                            color = Color(0xFFA8A8A8),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun WelcomeTitleAndBody(title: String, body: String) {
    BasicText(
        text = title,
        style = TextStyle(
            fontFamily = HoloFonts.Roboto,
            fontWeight = FontWeight.Light,
            fontSize = 30.sp,
            lineHeight = 38.sp,
            textAlign = TextAlign.Center,
            color = Color.White,
        ),
    )
    Spacer(modifier = Modifier.height(12.dp))
    BasicText(
        text = body,
        style = TextStyle(
            fontFamily = HoloFonts.Roboto,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            textAlign = TextAlign.Center,
            color = Color(0xFFBDBDBD),
        ),
    )
}
