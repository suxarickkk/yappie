package ru.bible.synodal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import ru.bible.synodal.data.AppThemeMode

@Immutable
data class BiblePalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceVariant: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val verseNumber: Color,
    val accent: Color,
    val accentSecondary: Color,
    val divider: Color,
    val refBarColor: Color,
    val refBackgroundTint: Color,
    val refBadgeBg: Color,
    val refBadgeText: Color,
    val jumpHighlight: Color,
    val bookBannerBg: Color,
    val bookBannerText: Color,
    val searchHighlightBg: Color,
    val searchHighlightText: Color,
    val bottomBarBg: Color,
    val danger: Color
)

private val DarkPalette = BiblePalette(
    isDark = true,
    background = Color(0xFF0D1018),
    surface = Color(0xFF141824),
    surfaceElevated = Color(0xFF1B2132),
    surfaceVariant = Color(0xFF21283B),
    textPrimary = Color(0xFFEAEEF6),
    textSecondary = Color(0xFF9AA4BA),
    verseNumber = Color(0xFF7B89A8),
    accent = Color(0xFF5FC6F5),
    accentSecondary = Color(0xFFC394F7),
    divider = Color(0xFF242B3D),
    refBarColor = Color(0xFF5FC6F5),
    refBackgroundTint = Color(0xFF5FC6F5),
    refBadgeBg = Color(0xFF1C3246),
    refBadgeText = Color(0xFF8BD8FA),
    jumpHighlight = Color(0xFF3E351A),
    bookBannerBg = Color(0xFF161C2C),
    bookBannerText = Color(0xFFE8C87A),
    searchHighlightBg = Color(0xFF4F3E16),
    searchHighlightText = Color(0xFFFFE599),
    bottomBarBg = Color(0xFF0F131E),
    danger = Color(0xFFFF6E7A)
)

private val OledPalette = DarkPalette.copy(
    background = Color(0xFF000000),
    surface = Color(0xFF0A0C10),
    surfaceElevated = Color(0xFF121620),
    surfaceVariant = Color(0xFF181D2B),
    divider = Color(0xFF1E2433),
    bookBannerBg = Color(0xFF0E121B),
    bottomBarBg = Color(0xFF000000)
)

private val LightPalette = BiblePalette(
    isDark = false,
    background = Color(0xFFFAF9F6),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF3F1EC),
    surfaceVariant = Color(0xFFEAE7E0),
    textPrimary = Color(0xFF1E2026),
    textSecondary = Color(0xFF5F6575),
    verseNumber = Color(0xFF788096),
    accent = Color(0xFF196E9E),
    accentSecondary = Color(0xFF6B4AA8),
    divider = Color(0xFFE2DFD8),
    refBarColor = Color(0xFF2581B5),
    refBackgroundTint = Color(0xFF2581B5),
    refBadgeBg = Color(0xFFE1F0F8),
    refBadgeText = Color(0xFF155E87),
    jumpHighlight = Color(0xFFFFF1BA),
    bookBannerBg = Color(0xFFF2EFE8),
    bookBannerText = Color(0xFF7A5A1C),
    searchHighlightBg = Color(0xFFFFE79A),
    searchHighlightText = Color(0xFF2B2100),
    bottomBarBg = Color(0xFFF5F3EE),
    danger = Color(0xFFC6283B)
)

private val SepiaPalette = BiblePalette(
    isDark = false,
    background = Color(0xFFF5ECDC),
    surface = Color(0xFFFBF5EA),
    surfaceElevated = Color(0xFFEDE2CE),
    surfaceVariant = Color(0xFFE4D6BC),
    textPrimary = Color(0xFF3A2D1F),
    textSecondary = Color(0xFF6E5B45),
    verseNumber = Color(0xFF8C7559),
    accent = Color(0xFF915C24),
    accentSecondary = Color(0xFF6E476E),
    divider = Color(0xFFDFD0B5),
    refBarColor = Color(0xFFA66B2A),
    refBackgroundTint = Color(0xFFA66B2A),
    refBadgeBg = Color(0xFFEADAC0),
    refBadgeText = Color(0xFF6F4314),
    jumpHighlight = Color(0xFFF2D68A),
    bookBannerBg = Color(0xFFEBE0CB),
    bookBannerText = Color(0xFF6B4519),
    searchHighlightBg = Color(0xFFECD084),
    searchHighlightText = Color(0xFF2E1E08),
    bottomBarBg = Color(0xFFEEE3CF),
    danger = Color(0xFFB3322D)
)

val LocalBiblePalette = staticCompositionLocalOf { DarkPalette }

val BookmarkColors: List<Pair<String, Color>> = listOf(
    "Золотой" to Color(0xFFE5B84B),
    "Голубой" to Color(0xFF4FB3E8),
    "Фиолетовый" to Color(0xFFB388EB),
    "Зелёный" to Color(0xFF56C288),
    "Розовый" to Color(0xFFEC7FA9),
    "Коралловый" to Color(0xFFEE7F65)
)

fun paletteFor(mode: AppThemeMode): BiblePalette = when (mode) {
    AppThemeMode.DARK -> DarkPalette
    AppThemeMode.OLED -> OledPalette
    AppThemeMode.LIGHT -> LightPalette
    AppThemeMode.SEPIA -> SepiaPalette
}

@Composable
fun BibleTheme(
    mode: AppThemeMode,
    content: @Composable () -> Unit
) {
    val palette = paletteFor(mode)
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.accentSecondary,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceVariant,
            onPrimary = Color(0xFF061018),
            onSecondary = Color(0xFF14081F),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            error = palette.danger
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            secondary = palette.accentSecondary,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = palette.surfaceVariant,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
            error = palette.danger
        )
    }

    CompositionLocalProvider(LocalBiblePalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography(),
            content = content
        )
    }
}
