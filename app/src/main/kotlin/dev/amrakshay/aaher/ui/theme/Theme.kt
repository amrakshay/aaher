package dev.amrakshay.aaher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The values live in Palette.kt as plain numbers, so ContrastTest can assert
// every pairing this theme draws without an Android runtime. Changing a colour
// here that makes text unreadable fails the build.
private fun opaque(rgb: Int) = Color(0xFF000000.toInt() or rgb)

private val Marigold = opaque(Palette.MARIGOLD)
private val Maroon = opaque(Palette.MAROON)
private val MaroonLight = opaque(Palette.MAROON_LIGHT)
private val Cream = opaque(Palette.CREAM)
private val Ink = opaque(Palette.INK)

private val LightColors = lightColorScheme(
    primary = Maroon,
    onPrimary = Color.White,
    secondary = Marigold,
    onSecondary = Color.White,
    background = Cream,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
)

private val DarkColors = darkColorScheme(
    primary = Marigold,
    onPrimary = Ink,
    secondary = MaroonLight,
    onSecondary = Color.White,
    background = Color(0xFF14110E),
    onBackground = Cream,
    surface = Color(0xFF1F1B16),
    onSurface = Cream,
)

@Composable
fun AaherTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
