package dev.caraalink.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.caraalink.R

/** The DriveCast palette, straight from the design. The app is dark only. */
object DC {
    val Background = Color(0xFF0B0D10)
    val Card = Color(0xFF15181D)
    val CardBorder = Color(0xFF262B33)
    val Divider = Color(0xFF22262D)
    val Raised = Color(0xFF1C2027)
    val ButtonBorder = Color(0xFF2E343D)
    val Text = Color(0xFFF2F4F7)
    val TextSoft = Color(0xFFD6DCE4)
    val TextMid = Color(0xFFC9D1DB)
    val TextBody = Color(0xFFB7C0CC)
    val Muted = Color(0xFF9AA3AF)
    val Faint = Color(0xFF5A636F)
    val Line = Color(0xFF3A414C)

    val Accent = Color(0xFF6EA8FE)
    val OnAccent = Color(0xFF0B0D10)
    val AccentSurface = Color(0xFF141C2A)
    val AccentTrack = Color(0xFF2B3B57)
    val AccentLine = Color(0xFF3A4A66)
    val AccentDivider = Color(0xFF263247)

    val Good = Color(0xFF3DDC97)
    val GoodSurface = Color(0xFF0F2A1F)
    val GoodBadge = Color(0xFF1E3A2E)
    val GoodBorder = Color(0xFF1D4A36)
    val GoodRing = Color(0xFF143A2B)
    val GoodTitle = Color(0xFFE9FFF4)
    val GoodText = Color(0xFFA9E9C9)

    val Warn = Color(0xFFFFB547)
    val WarnSurface = Color(0xFF2A1E0C)
    val WarnBorder = Color(0xFF4D3815)
    val WarnTitle = Color(0xFFFFE6BF)
    val WarnText = Color(0xFFE8C894)

    val Danger = Color(0xFFFF9B9B)
    val DangerSurface = Color(0xFF1C1214)
    val DangerBorder = Color(0xFF5A2A2A)
}

/** Status colours the Material scheme has no slot for: a container and the text/icon colour on it. */
@Immutable
data class StatusColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val neutralContainer: Color,
)

private val Status = StatusColors(
    success = DC.Good,
    successContainer = DC.GoodSurface,
    warning = DC.Warn,
    warningContainer = DC.WarnSurface,
    neutralContainer = DC.Card,
)

private val Scheme = darkColorScheme(
    primary = DC.Accent, onPrimary = DC.OnAccent,
    primaryContainer = DC.AccentSurface, onPrimaryContainer = DC.Accent,
    secondary = DC.TextMid, onSecondary = DC.Background,
    error = DC.Danger, onError = DC.Background,
    background = DC.Background, onBackground = DC.Text,
    surface = DC.Background, onSurface = DC.Text,
    surfaceVariant = DC.Raised, onSurfaceVariant = DC.Muted,
    surfaceContainerLowest = DC.Background, surfaceContainerLow = DC.Card,
    surfaceContainer = DC.Card, surfaceContainerHigh = DC.Raised, surfaceContainerHighest = DC.Raised,
    outline = DC.ButtonBorder, outlineVariant = DC.CardBorder,
)

val LocalStatusColors = staticCompositionLocalOf { Status }

/** Older screens still name their colours this way. */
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

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Body text. */
val Inter = FontFamily(listOf(400, 500, 600, 700).map { variable(R.font.inter, it) })

/** Headings and the wordmark. */
val SpaceGrotesk = FontFamily(listOf(500, 600, 700).map { variable(R.font.space_grotesk, it) })

private val Base = Typography()

private fun TextStyle.inter() = copy(fontFamily = Inter)

private fun heading(size: Int, tracking: Double = -0.02) =
    TextStyle(fontFamily = SpaceGrotesk, fontWeight = FontWeight.SemiBold, fontSize = size.sp, letterSpacing = tracking.em)

private val Type = Typography(
    displayLarge = heading(40, -0.03),
    displayMedium = heading(36, -0.03),
    displaySmall = heading(32),
    headlineLarge = heading(30).copy(lineHeight = 34.sp),
    headlineMedium = heading(28).copy(lineHeight = 32.sp),
    headlineSmall = heading(24).copy(lineHeight = 29.sp),
    titleLarge = heading(20, -0.01),
    titleMedium = Base.titleMedium.inter().copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = Base.titleSmall.inter().copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.inter().copy(fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
    bodyMedium = Base.bodyMedium.inter().copy(fontSize = 14.sp, lineHeight = 21.sp, letterSpacing = 0.sp),
    bodySmall = Base.bodySmall.inter().copy(fontSize = 13.sp, lineHeight = 19.sp, letterSpacing = 0.sp),
    labelLarge = Base.labelLarge.inter().copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = 0.sp),
    labelMedium = Base.labelMedium.inter().copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.06.em),
    labelSmall = Base.labelSmall.inter().copy(fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.04.em),
)

/** DriveCast is dark only, like the design. */
@Composable
fun DriveCastTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStatusColors provides Status) {
        MaterialTheme(colorScheme = Scheme, typography = Type, content = content)
    }
}
