package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val PriyaDarkColorScheme = darkColorScheme(
    primary = PriyaTeal,
    onPrimary = MidnightVoid,
    primaryContainer = PriyaTealDeep,
    onPrimaryContainer = TextPrimary,
    secondary = PriyaAmber,
    onSecondary = MidnightVoid,
    secondaryContainer = Color(0xFF451A03),
    onSecondaryContainer = PriyaAmberSoft,
    tertiary = PriyaSky,
    onTertiary = MidnightVoid,
    background = MidnightVoid,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = MidnightOutline,
    error = PriyaRose,
    onError = MidnightVoid
)

@Composable
fun PriyaAssistantTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PriyaDarkColorScheme,
        typography = PriyaTypography,
        content = content
    )
}
