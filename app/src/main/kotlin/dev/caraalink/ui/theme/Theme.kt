package dev.caraalink.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/** Status colours the Material scheme has no slot for: a container and the text/icon colour on it. */
@Immutable
data class StatusColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val neutralContainer: Color,
)

private val LightStatus = StatusColors(
    success = Color(0xFF1E6B3A),
    successContainer = Color(0xFFE3F3E7),
    warning = Color(0xFF8A5300),
    warningContainer = Color(0xFFFDF0D8),
    neutralContainer = Color(0xFFEEF1F4),
)

private val DarkStatus = StatusColors(
    success = Color(0xFF8FD6A4),
    successContainer = Color(0xFF173222),
    warning = Color(0xFFF5C26B),
    warningContainer = Color(0xFF3A2A0F),
    neutralContainer = Color(0xFF22282E),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0B6E5A), onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F0E8), onPrimaryContainer = Color(0xFF00382D),
    secondary = Color(0xFF4A6360), onSecondary = Color.White,
    error = Color(0xFFB3261E), onError = Color.White,
    background = Color(0xFFF6F7F9), onBackground = Color(0xFF1A1D21),
    surface = Color(0xFFF6F7F9), onSurface = Color(0xFF1A1D21),
    surfaceVariant = Color(0xFFE6E9ED), onSurfaceVariant = Color(0xFF5C636B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFF0F2F5), surfaceContainerHighest = Color(0xFFE9ECF0),
    outline = Color(0xFFC9CED4), outlineVariant = Color(0xFFE1E5E9),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF6FD3BC), onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF12443A), onPrimaryContainer = Color(0xFFC4EEE2),
    secondary = Color(0xFFB1CCC8), onSecondary = Color(0xFF1C3532),
    error = Color(0xFFF2B8B5), onError = Color(0xFF601410),
    background = Color(0xFF111417), onBackground = Color(0xFFE6E8EB),
    surface = Color(0xFF111417), onSurface = Color(0xFFE6E8EB),
    surfaceVariant = Color(0xFF262C32), onSurfaceVariant = Color(0xFF9CA4AD),
    surfaceContainerLowest = Color(0xFF0C0F12), surfaceContainerLow = Color(0xFF181C20),
    surfaceContainer = Color(0xFF1A1F24), surfaceContainerHigh = Color(0xFF22282E), surfaceContainerHighest = Color(0xFF2A3037),
    outline = Color(0xFF3A4148), outlineVariant = Color(0xFF2A3037),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

/** Older screens still name their colours this way; each now follows the light or dark scheme. */
object Dash {
    val Background: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
    val Tile: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainer
    val TileBorder: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outlineVariant
    val Track: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceVariant
    val Teal: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
    val Amber: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.warning
    val Text: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface
    val Muted: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val GlowTeal: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer
}

private val Base = Typography()
private val Type = Base.copy(
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = Base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = Base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

/** Follows the phone's light or dark mode. */
@Composable
fun DriveCastTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = Type, content = content)
    }
}
