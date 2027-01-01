package com.autodiag.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = SportyRed,
    secondary = NeonAmber,
    tertiary = NeonGreen,
    background = BlackDeep,
    surface = SurfaceDark,
    error = SportyRed,
    onPrimary = BlackDeep,
    onSecondary = BlackDeep,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
)

@Composable
fun AutoDiagTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
