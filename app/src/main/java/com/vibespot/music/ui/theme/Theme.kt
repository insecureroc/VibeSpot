package com.vibespot.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SpotifyBlack = Color(0xFF0A0A0D)
val SpotifySurface = Color(0xFF121212)
val SpotifyCard = Color(0xFF18181C)
val SpotifyCardElevated = Color(0xFF24242A)
val SpotifyGreen = Color(0xFF1DB954)
val SpotifyGreenBright = Color(0xFF1ED760)
val SpotifyTextPrimary = Color(0xFFFFFFFF)
val SpotifyTextSecondary = Color(0xFFB3B3B3)
val SpotifyDivider = Color(0xFF2A2A32)

private val VibeSpotColorScheme = darkColorScheme(
    primary = SpotifyGreen,
    onPrimary = Color.Black,
    secondary = SpotifyGreenBright,
    onSecondary = Color.Black,
    background = SpotifyBlack,
    onBackground = SpotifyTextPrimary,
    surface = SpotifySurface,
    onSurface = SpotifyTextPrimary,
    surfaceVariant = SpotifyCard,
    onSurfaceVariant = SpotifyTextSecondary,
    outline = SpotifyDivider
)

@Composable
fun VibeSpotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VibeSpotColorScheme,
        content = content
    )
}
