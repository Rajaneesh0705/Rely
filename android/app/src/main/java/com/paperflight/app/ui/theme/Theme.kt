package com.paperflight.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.paperflight.app.data.ThemeMode

@Composable
fun PaperFlightTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val palette = if (useDark) DarkPaperPalette else LightPaperPalette

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accentRocket,
            secondary = palette.accentSage,
            tertiary = palette.accentCobalt,
            background = palette.paperCanvas,
            surface = palette.paperSheet,
            surfaceVariant = palette.paperFold,
            onPrimary = palette.paperSheet,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairlineBorder
        )
    } else {
        lightColorScheme(
            primary = palette.accentRocket,
            secondary = palette.accentSage,
            tertiary = palette.accentCobalt,
            background = palette.paperCanvas,
            surface = palette.paperSheet,
            surfaceVariant = palette.paperFold,
            onPrimary = palette.paperSheet,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairlineBorder
        )
    }

    CompositionLocalProvider(LocalPaperPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PaperTypography,
            content = content
        )
    }
}
