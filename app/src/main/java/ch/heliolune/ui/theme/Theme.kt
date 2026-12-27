package ch.heliolune.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFFB7791F),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF4A5BB5),
    onSecondary = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFE8B45A),
    onPrimary = Color(0xFF3D2E00),
    secondary = Color(0xFFAFBCFF),
    onSecondary = Color(0xFF1B2550)
)

@Composable
fun HelioLuneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
