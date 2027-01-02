package com.autodiag.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun AutoDiagTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when (ThemeManager.currentThemeMode) {
        AppThemeMode.SYSTEM -> if (darkTheme) darkColorScheme(
            primary = Color(0xFF00E5FF),
            secondary = Color(0xFF00E676),
            background = Color(0xFF080808),
            surface = Color(0xFF151515),
            surfaceVariant = Color(0xFF222222),
            onBackground = Color(0xFFEDEDED),
            onSurface = Color(0xFFEDEDED)
        ) else lightColorScheme(
            primary = Color(0xFF00695C),
            secondary = Color(0xFF00897B),
            background = Color(0xFFFAFAFA),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFF0F0F0),
            onBackground = Color(0xFF171717),
            onSurface = Color(0xFF171717)
        )
        AppThemeMode.LIGHT -> lightColorScheme(
            primary = Color(0xFF00695C),
            secondary = Color(0xFF00897B),
            background = Color(0xFFFAFAFA),
            surface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFFF0F0F0),
            onBackground = Color(0xFF171717),
            onSurface = Color(0xFF171717)
        )
        AppThemeMode.AMOLED_BLACK -> darkColorScheme(
            primary = Color(0xFF00FFFF),
            secondary = Color(0xFF00FF66),
            background = Color(0xFF000000),
            surface = Color(0xFF080808),
            surfaceVariant = Color(0xFF121212),
            onBackground = Color(0xFFFFFFFF),
            onSurface = Color(0xFFFFFFFF)
        )
        AppThemeMode.MIDNIGHT_BLUE -> darkColorScheme(
            primary = Color(0xFF4FC3F7),
            secondary = Color(0xFF29B6F6),
            background = Color(0xFF0A192F),
            surface = Color(0xFF112240),
            surfaceVariant = Color(0xFF1E3A60),
            onBackground = Color(0xFFE6F1FF),
            onSurface = Color(0xFFE6F1FF)
        )
        AppThemeMode.SPORT_RED -> darkColorScheme(
            primary = Color(0xFFFF3D00),
            secondary = Color(0xFFFF5252),
            background = Color(0xFF080808),
            surface = Color(0xFF1A1010),
            surfaceVariant = Color(0xFF2B1616),
            onBackground = Color(0xFFEDEDED),
            onSurface = Color(0xFFEDEDED)
        )
        AppThemeMode.RACING_GREEN -> darkColorScheme(
            primary = Color(0xFF00E676),
            secondary = Color(0xFF10B981),
            background = Color(0xFF080808),
            surface = Color(0xFF101C1A),
            surfaceVariant = Color(0xFF1A2E2A),
            onBackground = Color(0xFFEDEDED),
            onSurface = Color(0xFFEDEDED)
        )
        AppThemeMode.LUXURY_GOLD -> darkColorScheme(
            primary = Color(0xFFFFB300),
            secondary = Color(0xFFFFC107),
            background = Color(0xFF080808),
            surface = Color(0xFF1A160D),
            surfaceVariant = Color(0xFF2D2514),
            onBackground = Color(0xFFEDEDED),
            onSurface = Color(0xFFEDEDED)
        )
        AppThemeMode.CYBERPUNK_PURPLE -> darkColorScheme(
            primary = Color(0xFFE040FB),
            secondary = Color(0xFF7C4DFF),
            background = Color(0xFF080808),
            surface = Color(0xFF1A1026),
            surfaceVariant = Color(0xFF2D1B42),
            onBackground = Color(0xFFEDEDED),
            onSurface = Color(0xFFEDEDED)
        )
        AppThemeMode.CUSTOM -> {
            val cfg = ThemeManager.customConfig
            darkColorScheme(
                primary = cfg.primaryColor,
                secondary = cfg.secondaryColor,
                background = cfg.backgroundColor,
                surface = cfg.surfaceColor,
                surfaceVariant = cfg.cardColor,
                onBackground = Color(0xFFEDEDED),
                onSurface = Color(0xFFEDEDED)
            )
        }
        else -> darkColorScheme(
            primary = Color(0xFF00E5FF),
            secondary = Color(0xFF00E676),
            background = Color(0xFF080808),
            surface = Color(0xFF151515),
            surfaceVariant = Color(0xFF222222),
            onBackground = Color(0xFFEDEDED),
            onSurface = Color(0xFFEDEDED)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
