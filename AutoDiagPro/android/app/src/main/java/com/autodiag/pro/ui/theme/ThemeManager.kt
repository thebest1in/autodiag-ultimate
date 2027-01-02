package com.autodiag.pro.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED_BLACK,
    MIDNIGHT_BLUE,
    SPORT_RED,
    RACING_GREEN,
    LUXURY_GOLD,
    CYBERPUNK_PURPLE,
    CUSTOM
}

data class CustomThemeConfig(
    val primaryColorHex: String = "#00E5FF",
    val secondaryColorHex: String = "#00E676",
    val backgroundColorHex: String = "#080808",
    val surfaceColorHex: String = "#151515",
    val cardColorHex: String = "#222222"
) {
    val primaryColor: Color get() = parseHex(primaryColorHex, Color(0xFF00E5FF))
    val secondaryColor: Color get() = parseHex(secondaryColorHex, Color(0xFF00E676))
    val backgroundColor: Color get() = parseHex(backgroundColorHex, Color(0xFF080808))
    val surfaceColor: Color get() = parseHex(surfaceColorHex, Color(0xFF151515))
    val cardColor: Color get() = parseHex(cardColorHex, Color(0xFF222222))

    private fun parseHex(hex: String, defaultColor: Color): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (e: Exception) {
            defaultColor
        }
    }
}

object ThemeManager {
    var currentThemeMode by mutableStateOf(AppThemeMode.AMOLED_BLACK)
    var customConfig by mutableStateOf(CustomThemeConfig())
}
