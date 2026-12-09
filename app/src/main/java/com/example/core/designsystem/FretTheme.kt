package com.example.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

object FretTheme {
    val colors: FretColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalFretColors.current

    val typography: FretTypographyTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalFretTypography.current
}

@Composable
fun FretTheme(
    themeMode: FretThemeMode = FretThemeMode.GRAPHITE_DARK,
    content: @Composable () -> Unit,
) {
    val palette = when (themeMode) {
        FretThemeMode.GRAPHITE_DARK -> FretColors.GraphiteDark
        FretThemeMode.PURE_BLACK_OLED -> FretColors.PureBlackOled
    }

    val m3Scheme = darkColorScheme(
        primary = palette.accent,
        onPrimary = palette.onAccent,
        primaryContainer = palette.accentDark,
        onPrimaryContainer = palette.onAccent,
        secondary = palette.textSecondary,
        onSecondary = palette.backgroundPrimary,
        background = palette.backgroundPrimary,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        outlineVariant = palette.borderSubtle,
        error = palette.error,
        onError = palette.backgroundPrimary,
    )

    val m3Typography = Typography(
        displayLarge = FretTypography.Default.noteHero,
        titleLarge = FretTypography.Default.screenTitle,
        titleMedium = FretTypography.Default.titleMedium,
        bodyLarge = FretTypography.Default.bodyPrimary,
        bodyMedium = FretTypography.Default.bodySecondary,
        labelMedium = FretTypography.Default.sectionLabel,
        labelSmall = FretTypography.Default.navLabel,
    )

    CompositionLocalProvider(
        LocalFretColors provides palette,
        LocalFretTypography provides FretTypography.Default,
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = m3Typography,
            content = content,
        )
    }
}
