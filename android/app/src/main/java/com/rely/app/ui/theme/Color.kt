package com.rely.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.rely.app.data.RelyColorPalette

@Immutable
data class RelyPalette(
    val canvas: Color,
    val surface: Color,
    val surfaceFold: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairlineBorder: Color,
    val accentRocket: Color,
    val accentPressed: Color,
    val accentSurface: Color,
    val highlight: Color,
    val accentSage: Color,
    val streak: Color,
    val streakLight: Color,
    val warning: Color,
    val accentCobalt: Color,
    val insightsLight: Color,
    val accentDanger: Color,
    val onPrimary: Color,
    val heroGradient: List<Color>,
    val rocketFlameGradient: List<Color>,
    val isDark: Boolean
) {
    val success: Color get() = accentSage
    val insights: Color get() = accentCobalt
    val danger: Color get() = accentDanger
}

fun buildRelyPalette(colorPalette: RelyColorPalette, isDark: Boolean): RelyPalette {
    val t = colorPalette.tones.map { Color(it) }
    val darkest = t[0]
    val deep = t[1]
    val mid = t[2]
    val vibrant = t[3]
    val soft = t[4]
    val lightest = t[5]

    return if (isDark) {
        val onPrimaryColor = if (vibrant.luminance() > 0.32f) darkest else Color.White
        RelyPalette(
            canvas = darkest,
            surface = deep,
            surfaceFold = lerp(darkest, deep, 0.55f),
            inkPrimary = lightest,
            inkSecondary = soft.copy(alpha = 0.88f),
            inkMuted = soft.copy(alpha = 0.72f),
            hairlineBorder = mid.copy(alpha = 0.45f),
            accentRocket = vibrant,
            accentPressed = mid,
            accentSurface = lerp(deep, mid, 0.45f),
            highlight = soft,
            accentSage = Color(0xFF2ED4C7),
            streak = Color(0xFFD1A450),
            streakLight = Color(0xFFF2D7A4),
            warning = Color(0xFFFF806A),
            accentCobalt = Color(0xFFA56DE2),
            insightsLight = Color(0xFFD6B6F5),
            accentDanger = Color(0xFFE25454),
            onPrimary = onPrimaryColor,
            heroGradient = listOf(deep, mid, vibrant),
            rocketFlameGradient = listOf(Color(0xFFFF806A), Color(0xFFFFB29D)),
            isDark = true
        )
    } else {
        val primaryColor = if (mid.luminance() > 0.36f) deep else mid
        RelyPalette(
            canvas = lightest,
            surface = Color(0xFFFFFFFF),
            surfaceFold = lerp(lightest, soft, 0.35f),
            inkPrimary = darkest,
            inkSecondary = deep,
            inkMuted = deep.copy(alpha = 0.78f),
            hairlineBorder = mid.copy(alpha = 0.28f),
            accentRocket = primaryColor,
            accentPressed = deep,
            accentSurface = lerp(lightest, soft, 0.55f),
            highlight = soft,
            accentSage = Color(0xFF0A7E82),
            streak = Color(0xFFA66B2E),
            streakLight = Color(0xFFF2D7A4),
            warning = Color(0xFFC94D38),
            accentCobalt = Color(0xFF7038A5),
            insightsLight = Color(0xFFD6B6F5),
            accentDanger = Color(0xFFA52E36),
            onPrimary = Color.White,
            heroGradient = listOf(deep, mid, vibrant),
            rocketFlameGradient = listOf(Color(0xFFFF806A), Color(0xFFFFB29D)),
            isDark = false
        )
    }
}

val LightRelyPalette = buildRelyPalette(RelyColorPalette.ARCTIC, isDark = false)
val DarkRelyPalette = buildRelyPalette(RelyColorPalette.ARCTIC, isDark = true)

val LocalRelyPalette = staticCompositionLocalOf { DarkRelyPalette }
