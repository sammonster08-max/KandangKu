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
    primaryContainer = Color(0xFF245C41), onPrimaryContainer = Color(0xFFEAF3E8),
    secondary = Color(0xFF9CCF9C), onSecondary = Color(0xFF0F3318),
    secondaryContainer = Color(0xFF2C4A37), onSecondaryContainer = Color(0xFFDCEFDD),
    tertiary = Color(0xFFE9C268),
    background = Color(0xFF101A14), onBackground = Color(0xFFE4EDE5),
    surface = Color(0xFF101A14), onSurface = Color(0xFFE4EDE5),
    surfaceVariant = Color(0xFF2A3A30), onSurfaceVariant = Color(0xFFC3D2C6),
    surfaceContainerLowest = Color(0xFF0B140F), surfaceContainerLow = Color(0xFF17241C),
    surfaceContainer = Color(0xFF192820), surfaceContainerHigh = Color(0xFF213329),
    surfaceContainerHighest = Color(0xFF263A2E), outline = Color(0xFF7F9486),
)

@Composable
fun KandangTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "Gelap" -> true; "Terang" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
