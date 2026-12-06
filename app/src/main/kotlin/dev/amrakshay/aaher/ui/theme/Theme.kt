package dev.amrakshay.aaher.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Marigold and deep maroon — haldi and wedding-sari colours rather than default
// Material blue. The capture screen is used outdoors in daylight, so contrast
// matters more here than brand feeling: see docs/PLAN.md §7, M5.
private val Marigold = Color(0xFFE8A317)
private val MarigoldDark = Color(0xFFC8860A)
private val Maroon = Color(0xFF7A1F2B)
private val MaroonLight = Color(0xFF9B3443)
private val Cream = Color(0xFFFFF8ED)
private val Ink = Color(0xFF1A1512)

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
