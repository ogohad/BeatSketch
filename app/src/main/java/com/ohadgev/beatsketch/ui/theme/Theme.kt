package com.ohadgev.beatsketch.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BeatSketchColors = darkColorScheme(
    primary          = AppPrimary,
    onPrimary        = AppOnPrimary,
    primaryContainer = AppSurface,
    secondary        = AppSecondary,
    background       = AppBackground,
    surface          = AppSurface,
    onBackground     = AppOnSurface,
    onSurface        = AppOnSurface,
    error            = AppError,
    onError          = AppOnPrimary,
)

@Composable
fun BeatSketchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BeatSketchColors,
        typography  = Typography,
        content     = content
    )
}
