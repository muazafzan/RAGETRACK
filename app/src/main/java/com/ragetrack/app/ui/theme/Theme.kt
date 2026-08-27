package com.ragetrack.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RagetrackColorScheme = darkColorScheme(
    primary          = RagetracRed,
    onPrimary        = RagetrackWhite,
    primaryContainer = RagetrackDarkRed,
    background       = RagetrackBlack,
    onBackground     = RagetrackWhite,
    surface          = RagetrackDarkGray,
    onSurface        = RagetrackWhite,
    surfaceVariant   = RagetrackGray,
    onSurfaceVariant = RagetrackLightGray,
    error            = Color(0xFFCF6679),
    onError          = RagetrackWhite
)

@Composable
fun RAGETRACKTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RagetrackColorScheme,
        typography  = Typography,
        content     = content
    )
}