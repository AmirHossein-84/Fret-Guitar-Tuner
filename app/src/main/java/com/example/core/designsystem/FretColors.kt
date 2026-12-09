package com.example.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class FretThemeMode(val displayName: String) {
    GRAPHITE_DARK("Graphite Dark"),
    PURE_BLACK_OLED("Pure Black OLED"),
}

@Immutable
data class FretColorPalette(
    val backgroundPrimary: Color,
    val backgroundSecondary: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentDark: Color,
    val accentSubtle: Color,
    val warning: Color,
    val warningSubtle: Color,
    val error: Color,
    val errorSubtle: Color,
    val gridLine: Color,
    val onAccent: Color,
)

object FretColors {
    val Accent = Color(0xFFC9F779)
    val AccentDark = Color(0xFF9CCB51)
    val Warning = Color(0xFFFFB86B)
    val Error = Color(0xFFFF7272)
    val TextPrimary = Color(0xFFF3F4F0)
    val TextSecondary = Color(0xFFA3ADB7)
    val TextMuted = Color(0xFF69737E)

    val GraphiteDark = FretColorPalette(
        backgroundPrimary = Color(0xFF101419),
        backgroundSecondary = Color(0xFF171D23),
        surface = Color(0xFF20262D),
        surfaceElevated = Color(0xFF292F37),
        border = Color(0xFF343C45),
        borderSubtle = Color(0xFF252C34),
        textPrimary = TextPrimary,
        textSecondary = TextSecondary,
        textMuted = TextMuted,
        accent = Accent,
        accentDark = AccentDark,
        accentSubtle = Color(0x1EC9F779),
        warning = Warning,
        warningSubtle = Color(0x22FFB86B),
        error = Error,
        errorSubtle = Color(0x22FF7272),
        gridLine = Color(0x14A3ADB7),
        onAccent = Color(0xFF101419),
    )

    val PureBlackOled = FretColorPalette(
        backgroundPrimary = Color(0xFF000000),
        backgroundSecondary = Color(0xFF0A0D10),
        surface = Color(0xFF12161B),
        surfaceElevated = Color(0xFF1B2027),
        border = Color(0xFF293038),
        borderSubtle = Color(0xFF1A2027),
        textPrimary = TextPrimary,
        textSecondary = TextSecondary,
        textMuted = TextMuted,
        accent = Accent,
        accentDark = AccentDark,
        accentSubtle = Color(0x1EC9F779),
        warning = Warning,
        warningSubtle = Color(0x22FFB86B),
        error = Error,
        errorSubtle = Color(0x22FF7272),
        gridLine = Color(0x12A3ADB7),
        onAccent = Color(0xFF000000),
    )
}

val LocalFretColors = staticCompositionLocalOf { FretColors.GraphiteDark }
