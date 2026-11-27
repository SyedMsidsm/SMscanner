package io.github.syedmsidsm.smscanner.ui.holo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.github.syedmsidsm.smscanner.R
import io.github.syedmsidsm.smscanner.data.settings.AppTheme

@Immutable
data class HoloColors(
    val isDark: Boolean,
    val statusStrip: Color,
    val page: Color,
    val actionBar: Color,
    val actionBarEdge: Color,
    val panel: Color,
    val card: Color,
    val cardBorder: Color,
    val accent: Color,
    val deepGreen: Color,
    val textOnGreen: Color,
    val text: Color,
    val textStrong: Color,
    val secondaryText: Color,
    val divider: Color,
    val dividerStrong: Color,
    val dialogBorder: Color,
    val controlBorder: Color,
    val switchOffThumb: Color,
    val unsureWord: Color,
    val cameraButton: Color,
    val error: Color,
)

val HoloDarkColors = HoloColors(
    isDark = true,
    statusStrip = Color(0xFF000000),
    page = Color(0xFF0C0C0C),
    actionBar = Color(0xFF1C1C1C),
    actionBarEdge = Color(0xFF2A2A2A),
    panel = Color(0xFF161616),
    card = Color(0xFF141414),
    cardBorder = Color(0xFF2A2A2A),
    accent = Color(0xFF33D69B),
    deepGreen = Color(0xFF0F7A55),
    textOnGreen = Color(0xFF06281C),
    text = Color(0xFFF2F2F2),
    textStrong = Color(0xFFFFFFFF),
    secondaryText = Color(0xFFA8A8A8),
    divider = Color(0xFF222222),
    dividerStrong = Color(0xFF2A2A2A),
    dialogBorder = Color(0xFF3A3A3A),
    controlBorder = Color(0xFF7A7A7A),
    switchOffThumb = Color(0xFF4A4A4A),
    unsureWord = Color(0xFFF0B05C),
    cameraButton = Color(0xFF13A06F),
    error = Color(0xFFEF5350),
)

val HoloLightColors = HoloColors(
    isDark = false,
    statusStrip = Color(0xFF000000),
    page = Color(0xFFF7F7F7),
    actionBar = Color(0xFFEDEDED),
    actionBarEdge = Color(0xFFCFCFCF),
    panel = Color(0xFFEDEDED),
    card = Color(0xFFFFFFFF),
    cardBorder = Color(0xFFDADADA),
    accent = Color(0xFF0F7A55),
    deepGreen = Color(0xFF0F7A55),
    textOnGreen = Color(0xFFFFFFFF),
    text = Color(0xFF1A1A1A),
    textStrong = Color(0xFF1A1A1A),
    secondaryText = Color(0xFF5E5E5E),
    divider = Color(0xFFDADADA),
    dividerStrong = Color(0xFFD0D0D0),
    dialogBorder = Color(0xFFBDBDBD),
    controlBorder = Color(0xFF7A7A7A),
    switchOffThumb = Color(0xFF9E9E9E),
    unsureWord = Color(0xFFD9822B),
    cameraButton = Color(0xFF13A06F),
    error = Color(0xFFC62828),
)

object HoloFonts {
    val Roboto = FontFamily(
        Font(R.font.roboto_light, FontWeight.Light),
        Font(R.font.roboto_regular, FontWeight.Normal),
        Font(R.font.roboto_medium, FontWeight.Medium),
        Font(R.font.roboto_bold, FontWeight.Bold),
    )

    val NotoArabic = FontFamily(
        Font(R.font.noto_naskh_arabic_regular, FontWeight.Normal),
        Font(R.font.noto_naskh_arabic_medium, FontWeight.Medium),
    )

    val NotoUrdu = FontFamily(
        Font(R.font.noto_nastaliq_urdu_regular, FontWeight.Normal),
    )

    val NotoKannada = FontFamily(
        Font(R.font.noto_sans_kannada_regular, FontWeight.Normal),
        Font(R.font.noto_sans_kannada_medium, FontWeight.Medium),
    )
}

val LocalHoloColors = staticCompositionLocalOf { HoloDarkColors }

object HoloTheme {
    val colors: HoloColors
        @Composable get() = LocalHoloColors.current
}

@Composable
fun HoloTheme(
    appTheme: AppTheme = AppTheme.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (appTheme) {
        AppTheme.DARK -> true
        AppTheme.LIGHT -> false
        AppTheme.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (useDark) HoloDarkColors else HoloLightColors
    CompositionLocalProvider(LocalHoloColors provides colors, content = content)
}
