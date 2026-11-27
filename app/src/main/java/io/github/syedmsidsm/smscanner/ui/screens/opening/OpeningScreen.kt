package io.github.syedmsidsm.smscanner.ui.screens.opening

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.ui.holo.HoloFonts
import io.github.syedmsidsm.smscanner.ui.holo.SMscannerLogo
import kotlinx.coroutines.delay

/**
 * First-launch opening animation (SPEC 3.4, Opening screen Main & Storyboard).
 * Timings: corners close in 0.2–0.6 s, scan line sweeps 0.6–1.4 s, name fades in 1.4–1.8 s.
 * Respects system "Remove animations".
 */
@Composable
fun OpeningScreen(
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val animationsDisabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    val corners = remember { Animatable(if (animationsDisabled) 1f else 0f) }
    val scan = remember { Animatable(if (animationsDisabled) 1f else 0f) }
    val nameAlpha = remember { Animatable(if (animationsDisabled) 1f else 0f) }

    LaunchedEffect(animationsDisabled) {
        if (animationsDisabled) {
            delay(400L)
            onFinished()
            return@LaunchedEffect
        }
        delay(200L)
        corners.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 400, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
        )
        scan.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 800, easing = CubicBezierEasing(0.45f, 0f, 0.25f, 1f)),
        )
        nameAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 400),
        )
        delay(400L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0C0C)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            SMscannerLogo(
                modifier = Modifier.size(240.dp),
                showTileBackground = false,
                cornersProgress = corners.value,
                scanProgress = scan.value,
                showScanLine = corners.value >= 0.95f,
                lettersAlpha = corners.value,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer { alpha = nameAlpha.value },
            ) {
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
                        fontSize = 34.sp,
                        color = Color.White,
                    ),
                )
                Spacer(modifier = Modifier.height(8.dp))
                BasicText(
                    text = stringResource(R.string.opening_tagline),
                    style = TextStyle(
                        fontFamily = HoloFonts.Roboto,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        color = Color(0xFFA8A8A8),
                    ),
                )
            }
        }
    }
}
