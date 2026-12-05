package com.rely.app.data

import android.content.Context

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.name == value } ?: DARK
    }
}

enum class RelyColorPalette(
    val label: String,
    val tones: List<Long>
) {
    EMERALD("Emerald", listOf(0xFF071D16, 0xFF0E3B2E, 0xFF174D38, 0xFF2E7D5B, 0xFF5EBE97, 0xFFD6F7E8)),
    CORAL("Coral", listOf(0xFF351016, 0xFFA52E36, 0xFFE25454, 0xFFFF806A, 0xFFFFB29D, 0xFFFFE5DE)),
    ARCTIC("Arctic", listOf(0xFF0B2A3D, 0xFF104E6F, 0xFF1E7EA0, 0xFF4DB6D6, 0xFFA9E4F7, 0xFFE6F8FF)),
    SAPPHIRE("Sapphire", listOf(0xFF091747, 0xFF0D2C8E, 0xFF1746A2, 0xFF3B82F6, 0xFF7DB2FF, 0xFFE6F0FF)),
    GOLD("Gold", listOf(0xFF2E1A05, 0xFF5C3311, 0xFFA66B2E, 0xFFD1A450, 0xFFF2D7A4, 0xFFFFF5E1)),
    ROSE("Rose", listOf(0xFF381A27, 0xFF6E2D40, 0xFF98546D, 0xFFC27C92, 0xFFE7A9BA, 0xFFF7E4E9)),
    LIME("Lime", listOf(0xFF0B1405, 0xFF1F3D0D, 0xFF4A7C0E, 0xFF8FD728, 0xFFC7F45B, 0xFFEAFED6)),
    TEAL("Teal", listOf(0xFF062C30, 0xFF0B5B5E, 0xFF0FA3A8, 0xFF2ED4C7, 0xFF82ECE4, 0xFFD9FAF6)),
    AMETHYST("Amethyst", listOf(0xFF24103D, 0xFF481E7A, 0xFF7038A5, 0xFFA56DE2, 0xFFD6B6F5, 0xFFF3E8FF)),
    COPPER("Copper", listOf(0xFF3B1F0E, 0xFF6A2E14, 0xFFA14E22, 0xFFD2693C, 0xFFE8A067, 0xFFFCE9D8));

    companion object {
        fun fromStored(value: String?): RelyColorPalette =
            entries.firstOrNull { it.name == value } ?: ARCTIC
    }
}

class ThemePreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadThemeMode(): ThemeMode =
        ThemeMode.fromStored(prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name))

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun loadColorPalette(): RelyColorPalette =
        RelyColorPalette.fromStored(prefs.getString(KEY_COLOR_PALETTE, RelyColorPalette.ARCTIC.name))

    fun saveColorPalette(palette: RelyColorPalette) {
        prefs.edit().putString(KEY_COLOR_PALETTE, palette.name).apply()
    }

    private companion object {
        const val PREFS_NAME = "rely_prefs"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_COLOR_PALETTE = "color_palette"
    }
}
