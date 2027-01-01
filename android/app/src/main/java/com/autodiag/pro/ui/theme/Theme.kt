package com.autodiag.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BloodRedColorScheme = darkColorScheme(
    primary = PrimaryRed,
    onPrimary = TextPrimary,
    primaryContainer = BloodRed,
    onPrimaryContainer = SoftRed,
    secondary = AccentRed,
    onSecondary = OLEDBlack,
    tertiary = NeonGreen,
    background = OLEDBlack,
    onBackground = TextPrimary,
    surface = DarkSurface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextMuted,
    error = AccentRed,
    onError = OLEDBlack,
    outline = OutlineRed
)

@Composable
fun AutoDiagTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BloodRedColorScheme,
        typography = Typography,
        content = content
    )
}
