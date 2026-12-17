package id.kandangku.pro.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF174B35), onPrimary = Color.White,
    primaryContainer = Color(0xFFEAF3E8), onPrimaryContainer = Color(0xFF174B35),
    secondary = Color(0xFF4F8A52), secondaryContainer = Color(0xFFEAF3E8),
    tertiary = Color(0xFFD7A93B),
    background = Color(0xFFFAFBF8), onBackground = Color(0xFF203027),
    surface = Color(0xFFFAFBF8), onSurface = Color(0xFF203027),
    surfaceVariant = Color(0xFFEAF3E8), surfaceContainer = Color(0xFFF0F5EE),
    surfaceContainerHighest = Color(0xFFEAF3E8),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9BD4AE), onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF174B35), onPrimaryContainer = Color(0xFFEAF3E8),
    secondary = Color(0xFF9CCF9C), tertiary = Color(0xFFE9C268),
)

@Composable
fun KandangTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "Gelap" -> true; "Terang" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
