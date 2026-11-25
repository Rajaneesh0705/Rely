package com.paperflight.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class PaperPalette(
    val paperCanvas: Color,
    val paperSheet: Color,
    val paperFold: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairlineBorder: Color,
    val accentRocket: Color,
    val accentSage: Color,
    val accentCobalt: Color,
    val isDark: Boolean
)

val LightPaperPalette = PaperPalette(
    paperCanvas = Color(0xFFF7F3EA),
    paperSheet = Color(0xFFFFFDF8),
    paperFold = Color(0xFFEDE6D6),
    inkPrimary = Color(0xFF1E1B18),
    inkSecondary = Color(0xFF5C554C),
    inkMuted = Color(0xFF8B8275),
    hairlineBorder = Color(0xFFDDD4C2),
    accentRocket = Color(0xFFC4573A),
    accentSage = Color(0xFF3F6E58),
    accentCobalt = Color(0xFF2F5D8A),
    isDark = false
)

val DarkPaperPalette = PaperPalette(
    paperCanvas = Color(0xFF171513),
    paperSheet = Color(0xFF211E1B),
    paperFold = Color(0xFF2B2723),
    inkPrimary = Color(0xFFF2ECE1),
    inkSecondary = Color(0xFFB8AFA2),
    inkMuted = Color(0xFF857D72),
    hairlineBorder = Color(0xFF35302A),
    accentRocket = Color(0xFFE07356),
    accentSage = Color(0xFF6FA389),
    accentCobalt = Color(0xFF6C9BC9),
    isDark = true
)

val LocalPaperPalette = staticCompositionLocalOf { LightPaperPalette }
