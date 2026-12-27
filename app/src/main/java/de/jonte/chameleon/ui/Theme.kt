package de.jonte.chameleon.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import de.jonte.chameleon.data.AppThemeMode
import de.jonte.chameleon.data.ThemeStore
import kotlin.math.cos
import kotlin.math.sin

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

private val GlassColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF00201A),
    primaryContainer = Color(0xFF143A30),
    onPrimaryContainer = Color(0xFFB8F5E2),
    secondary = Accent,
    onSecondary = Color(0xFF00201A),
    secondaryContainer = Surface2.copy(alpha = 0.45f),
    onSecondaryContainer = TextPrimary,
    tertiary = Color(0xFF5BA8FF),
    onTertiary = Color(0xFF001B36),
    background = Color.Transparent,
    onBackground = TextPrimary,
    surface = Surface1.copy(alpha = 0.42f),
    onSurface = TextPrimary,
    surfaceVariant = Surface2.copy(alpha = 0.32f),
    onSurfaceVariant = TextSecondary,
    surfaceContainer = Surface1.copy(alpha = 0.30f),
    surfaceContainerHigh = Surface2.copy(alpha = 0.40f),
    surfaceContainerHighest = Surface3.copy(alpha = 0.50f),
    surfaceContainerLow = Surface1.copy(alpha = 0.22f),
    outline = Color.White.copy(alpha = 0.22f),
    outlineVariant = Color.White.copy(alpha = 0.12f),
    error = Danger,
    onError = Color(0xFF2A0000),
    errorContainer = Color(0xFF3A1A1A).copy(alpha = 0.6f),
    onErrorContainer = Color(0xFFFFB4B4)
)

val LocalAppThemeMode = staticCompositionLocalOf { AppThemeMode.LIQUID_GLASS }

@Composable
fun glassOutlineColor(): Color =
    if (LocalAppThemeMode.current == AppThemeMode.LIQUID_GLASS) Color.White.copy(alpha = 0.22f) else OutlineColor

@Composable
fun ChameleonTheme(mode: AppThemeMode = AppThemeMode.LIQUID_GLASS, content: @Composable () -> Unit) {
    @Suppress("UNUSED_VARIABLE")
    val dark = isSystemInDarkTheme()
    val glass = mode == AppThemeMode.LIQUID_GLASS
    val colorScheme = if (glass) GlassColors else ChameleonColors
    val transition = rememberInfiniteTransition(label = "glassBg")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "t"
    )
    CompositionLocalProvider(LocalAppThemeMode provides mode) {
        if (glass) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(Color(0xFF060A14))
                        val w = size.width
                        val h = size.height
                        val spots = listOf(
                            Triple(Color(0xFF1E3A8A), 0.22f, 0.28f),
                            Triple(Color(0xFF5B21B6), 0.78f, 0.22f),
                            Triple(Color(0xFF9A3412), 0.72f, 0.78f),
                            Triple(Color(0xFF0F766E), 0.28f, 0.74f),
                            Triple(Color(0xFF1D4ED8), 0.50f, 0.50f)
                        )
                        spots.forEachIndexed { i, (color, bx, by) ->
                            val phase = t * 6.283185f + i * 1.25f
                            val cx = (bx + 0.07f * cos(phase)) * w
                            val cy = (by + 0.05f * sin(phase * 1.3f)) * h
                            val radius = maxOf(w, h) * 0.55f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(color.copy(alpha = 0.42f), Color.Transparent),
                                    center = Offset(cx, cy),
                                    radius = radius
                                ),
                                center = Offset(cx, cy),
                                radius = radius
                            )
                        }
                    }
            ) {
                MaterialTheme(colorScheme = colorScheme, content = content)
            }
        } else {
            Box(Modifier.fillMaxSize().background(Bg)) {
                MaterialTheme(colorScheme = colorScheme, content = content)
            }
        }
    }
}