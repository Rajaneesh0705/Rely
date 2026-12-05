package com.rely.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rely.app.data.RelyColorPalette
import com.rely.app.data.ThemeMode

object RelySpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp

    val screenHorizontal = 16.dp
    val screenVertical = 16.dp
    val sectionGap = 12.dp
    val cardPadding = 16.dp
    val cardRadius = 16.dp
    val buttonRadius = 12.dp
}

object RelyMotion {
    const val FAST_MS = 160
    const val STANDARD_MS = 260

    @Composable
    fun isReducedMotion(): Boolean {
        val context = LocalContext.current
        return remember(context) {
            runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            }.getOrDefault(false)
        }
    }
}

@Composable
private fun animatedPaletteColor(target: Color, reducedMotion: Boolean, label: String): Color {
    val animated by animateColorAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else RelyMotion.STANDARD_MS),
        label = label
    )
    return animated
}

@Composable
fun RelyTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    colorPalette: RelyColorPalette = RelyColorPalette.ARCTIC,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val reducedMotion = RelyMotion.isReducedMotion()
    val target = buildRelyPalette(colorPalette, isDark = useDark)
    val palette = target.copy(
        canvas = animatedPaletteColor(target.canvas, reducedMotion, "canvas"),
        surface = animatedPaletteColor(target.surface, reducedMotion, "surface"),
        surfaceFold = animatedPaletteColor(target.surfaceFold, reducedMotion, "surfaceFold"),
        inkPrimary = animatedPaletteColor(target.inkPrimary, reducedMotion, "inkPrimary"),
        inkSecondary = animatedPaletteColor(target.inkSecondary, reducedMotion, "inkSecondary"),
        inkMuted = animatedPaletteColor(target.inkMuted, reducedMotion, "inkMuted"),
        hairlineBorder = animatedPaletteColor(target.hairlineBorder, reducedMotion, "hairlineBorder"),
        accentRocket = animatedPaletteColor(target.accentRocket, reducedMotion, "accentRocket"),
        accentPressed = animatedPaletteColor(target.accentPressed, reducedMotion, "accentPressed"),
        accentSurface = animatedPaletteColor(target.accentSurface, reducedMotion, "accentSurface"),
        accentSage = animatedPaletteColor(target.accentSage, reducedMotion, "accentSage"),
        streak = animatedPaletteColor(target.streak, reducedMotion, "streak"),
        warning = animatedPaletteColor(target.warning, reducedMotion, "warning"),
        accentCobalt = animatedPaletteColor(target.accentCobalt, reducedMotion, "accentCobalt"),
        accentDanger = animatedPaletteColor(target.accentDanger, reducedMotion, "accentDanger")
    )

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.accentRocket,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.accentSurface,
            onPrimaryContainer = palette.inkPrimary,
            secondary = palette.accentSage,
            tertiary = palette.accentCobalt,
            error = palette.accentDanger,
            background = palette.canvas,
            surface = palette.surface,
            surfaceVariant = palette.surfaceFold,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairlineBorder
        )
    } else {
        lightColorScheme(
            primary = palette.accentRocket,
            onPrimary = palette.onPrimary,
            primaryContainer = palette.accentSurface,
            onPrimaryContainer = palette.inkPrimary,
            secondary = palette.accentSage,
            tertiary = palette.accentCobalt,
            error = palette.accentDanger,
            background = palette.canvas,
            surface = palette.surface,
            surfaceVariant = palette.surfaceFold,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairlineBorder
        )
    }

    CompositionLocalProvider(LocalRelyPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RelyTypography,
            content = content
        )
    }
}
