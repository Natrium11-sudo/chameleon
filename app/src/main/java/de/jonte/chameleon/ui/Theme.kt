package de.jonte.chameleon.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFF37D6A0)
val AccentDim = Color(0xFF1F6E57)
val Bg = Color(0xFF0B0D10)
val Surface1 = Color(0xFF14181D)
val Surface2 = Color(0xFF1C2229)
val Surface3 = Color(0xFF242C35)
val TextPrimary = Color(0xFFE8EDF2)
val TextSecondary = Color(0xFF93A0AD)
val Danger = Color(0xFFFF6B6B)
val Warn = Color(0xFFFFC36B)
val OutlineColor = Color(0xFF2C353F)

/** Selectable label colors for slots. */
val SlotPalette = listOf(
    Accent,
    Color(0xFF5BA8FF),
    Color(0xFFB18CFF),
    Color(0xFFFFC36B),
    Color(0xFFFF8A8A),
    Color(0xFF6FE3FF),
    Color(0xFFF2F4F7)
)

private val ChameleonColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF00201A),
    primaryContainer = Color(0xFF143A30),
    onPrimaryContainer = Color(0xFFB8F5E2),
    secondary = Accent,
    onSecondary = Color(0xFF00201A),
    secondaryContainer = Surface2,
    onSecondaryContainer = TextPrimary,
    tertiary = Color(0xFF5BA8FF),
    onTertiary = Color(0xFF001B36),
    background = Bg,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Surface3,
    surfaceContainerLow = Surface1,
    outline = OutlineColor,
    outlineVariant = OutlineColor,
    error = Danger,
    onError = Color(0xFF2A0000),
    errorContainer = Color(0xFF3A1A1A),
    onErrorContainer = Color(0xFFFFB4B4)
)

@Composable
fun ChameleonTheme(content: @Composable () -> Unit) {
    // The app is always dark, independent of the system setting.
    @Suppress("UNUSED_VARIABLE")
    val dark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = ChameleonColors, content = content)
}
