package dev.caraalink.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.caraalink.R
import dev.caraalink.ui.theme.DC

// ---------------------------------------------------------------------------------------------
// Icons: the design's own 24x24 stroke icons.

private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0"

private fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float) =
    "M${x + r},${y}h${w - 2 * r}a$r,$r 0 0,1 $r,${r}v${h - 2 * r}a$r,$r 0 0,1 ${-r},${r}h${-(w - 2 * r)}a$r,$r 0 0,1 ${-r},${-r}v${-(h - 2 * r)}a$r,$r 0 0,1 $r,${-r}z"

private fun strokeIcon(name: String, vararg paths: String, width: Float = 2f): ImageVector {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    for (d in paths) {
        b.addPath(
            pathData = addPathNodes(d),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return b.build()
}

object DcIcons {
    val Sliders by lazy {
        strokeIcon("sliders", "M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12", circle(16f, 6f, 2f), circle(10f, 12f, 2f), circle(18f, 18f, 2f))
    }
    val Check by lazy { strokeIcon("check", "M5 12.5l4.5 4.5L19 7.5", width = 2.6f) }
    val Wifi by lazy { strokeIcon("wifi", "M2 8.5a15 15 0 0 1 20 0M5 12a10 10 0 0 1 14 0M8.5 15.5a5 5 0 0 1 7 0", circle(12f, 19f, 1f)) }
    val Hotspot by lazy {
        strokeIcon("hotspot", circle(12f, 12f, 2f), "M8 8a5.5 5.5 0 0 0 0 8M16 8a5.5 5.5 0 0 1 0 8M5 5a10 10 0 0 0 0 14M19 5a10 10 0 0 1 0 14")
    }
    val Direct by lazy { strokeIcon("direct", "M4 8h15l-4-4M20 16H5l4 4") }
    val Usb by lazy { strokeIcon("usb", "M9 2v5M15 2v5M6 7h12v4a6 6 0 0 1-12 0V7zM12 17v5") }
    val Car by lazy { strokeIcon("car", "M5 15l1.6-5.2A2 2 0 0 1 8.5 8.5h7a2 2 0 0 1 1.9 1.3L19 15M3.5 15h17v4h-17zM7 19v1.5M17 19v1.5") }
    val Phone by lazy { strokeIcon("phone", roundRect(7f, 2.5f, 10f, 19f, 2.5f), "M11 18.5h2") }
    val Router by lazy { strokeIcon("router", roundRect(3f, 13f, 18f, 7f, 2f), "M7 16.5h.01M8 13l-2-6M16 13l2-6") }
    val Back by lazy { strokeIcon("back", "M15 6l-6 6 6 6", width = 2.2f) }
    val Chevron by lazy { strokeIcon("chevron", "M9 6l6 6-6 6") }
    val External by lazy { strokeIcon("external", "M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5", width = 2.4f) }
    val Refresh by lazy { strokeIcon("refresh", "M20 12a8 8 0 1 1-2.3-5.6M20 4v5h-5", width = 2.2f) }
    val Arrow by lazy { strokeIcon("arrow", "M5 12h14M13 6l6 6-6 6", width = 2.4f) }
    val Warning by lazy { strokeIcon("warning", "M12 3.5l9 15.5H3l9-15.5zM12 10v4M12 16.5h.01") }
    val Clock by lazy { strokeIcon("clock", circle(12f, 12f, 9f), "M12 7v5l3 2") }
    val Info by lazy { strokeIcon("info", circle(12f, 12f, 9f), "M12 11v5M12 8h.01") }
    val Book by lazy { strokeIcon("book", "M5 4.5A1.5 1.5 0 0 1 6.5 3H19v15H6.5A1.5 1.5 0 0 0 5 19.5zM5 19.5A1.5 1.5 0 0 0 6.5 21H19") }
    val Help by lazy { strokeIcon("help", circle(12f, 12f, 9f), "M9.5 9.2a2.6 2.6 0 1 1 3.6 2.4c-.7.3-1.1.9-1.1 1.6v.5M12 16.8h.01") }
    val Send by lazy { strokeIcon("send", "M21 3L10 14M21 3l-7 18-4-7-7-4 18-7z") }
    val Menu by lazy { strokeIcon("menu", "M12 5h.01M12 12h.01M12 19h.01", width = 3f) }
    val Globe by lazy { strokeIcon("globe", circle(12f, 12f, 9f), "M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18") }
    val Bluetooth by lazy { strokeIcon("bluetooth", "M7 7l10 10-5 5V2l5 5L7 17") }
    val Link by lazy { strokeIcon("link", "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1") }
}

// ---------------------------------------------------------------------------------------------
// Layout

val DcCardShape = RoundedCornerShape(20.dp)

/** A design screen: dark ground, 20dp gutters, scrolls when the phone is short. */
@Composable
fun DcScreen(
    top: @Composable () -> Unit,
    bottom: (@Composable ColumnScope.() -> Unit)? = null,
    gap: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = DC.Background, contentColor = DC.Text) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) { top() }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(gap),
                content = content,
            )
            if (bottom != null) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp, top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = bottom,
                )
            }
        }
    }
}

/** The HeadLink logo tile: the app icon's linked phone and car screen on its dark background. */
@Composable
fun LogoTile(size: Dp = 32.dp, radius: Dp = 10.dp, iconSize: Dp = 20.dp) {
    val shape = RoundedCornerShape(radius)
    Box(
        Modifier.size(size).clip(shape).background(LogoBackground).border(1.dp, DC.CardBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(iconSize))
    }
}

/** The launcher icon's background (res/values/colors.xml ic_launcher_background). */
private val LogoBackground = Color(0xFF0B0D10)

/** Logo and name on the left; [trailing] on the right. */
@Composable
fun WordmarkBar(trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        LogoTile()
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        trailing()
    }
}

/** The 44dp square button used for Settings and Back. */
@Composable
fun SquareIconButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(44.dp).semantics { contentDescription = label },
        shape = RoundedCornerShape(14.dp),
        color = DC.Card,
        border = BorderStroke(1.dp, DC.CardBorder),
        contentColor = DC.TextMid,
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) }
    }
}

/** Back button and a title. */
@Composable
fun BackBar(title: String, onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        SquareIconButton(DcIcons.Back, stringResource(R.string.back), onBack)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun DcCard(
    modifier: Modifier = Modifier,
    background: Color = DC.Card,
    border: Color = DC.CardBorder,
    borderWidth: Dp = 1.dp,
    radius: Dp = 20.dp,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier.fillMaxWidth().clip(shape).background(background).border(borderWidth, border, shape).padding(padding),
        content = content,
    )
}

/** Small caps heading above a group. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = DC.Muted, modifier = modifier.padding(start = 4.dp))
}

// ---------------------------------------------------------------------------------------------
// Buttons

/** The main action: a filled accent pill. */
@Composable
fun PrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingIcon: ImageVector? = null,
    height: Dp = 56.dp,
    color: Color = DC.Accent,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(height),
        shape = RoundedCornerShape(if (height >= 60.dp) 18.dp else 16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color, contentColor = DC.OnAccent,
            disabledContainerColor = DC.Raised, disabledContentColor = DC.Muted,
        ),
    ) {
        Text(text, fontSize = if (height >= 60.dp) 18.sp else 17.sp, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        if (trailingIcon != null) {
            Spacer(Modifier.width(10.dp))
            Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/** A quieter full-width action. */
@Composable
fun OutlineAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    color: Color = DC.Text,
    border: Color = DC.ButtonBorder,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, border),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color),
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.labelLarge)
    }
}

/** A compact accent button inside a card. */
@Composable
fun SmallAction(text: String, onClick: () -> Unit, trailingIcon: ImageVector? = null, color: Color = DC.Accent) {
    Button(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = DC.OnAccent),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
        if (trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            Icon(trailingIcon, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Bits

/** A spinning ring, like the design's loaders. */
@Composable
fun Spinner(size: Dp = 18.dp, stroke: Dp = 2.4.dp, color: Color = DC.Accent, track: Color = DC.AccentTrack) {
    val t = rememberInfiniteTransition(label = "spin")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing)), label = "angle")
    Box(
        Modifier.size(size).rotate(angle).drawBehind {
            val w = stroke.toPx()
            drawCircle(track, radius = (this.size.minDimension - w) / 2, style = Stroke(w))
            drawArc(color, -90f, 90f, false, topLeft = Offset(w / 2, w / 2),
                size = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w), style = Stroke(w, cap = StrokeCap.Round))
        },
    )
}

/** Rings that grow and fade out from behind [content], for "searching" and the splash. */
@Composable
fun PulseRings(size: Dp, color: Color = DC.Accent, count: Int = 2, periodMs: Int = 2400, from: Float = 0.55f, to: Float = 1.15f, content: @Composable BoxScope.() -> Unit) {
    val t = rememberInfiniteTransition(label = "rings")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        repeat(count) { i ->
            val p by t.animateFloat(
                0f, 1f,
                infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart, StartOffset(periodMs * i / count)),
                label = "ring$i",
            )
            Box(
                Modifier.matchParentSize().drawBehind {
                    val scale = from + (to - from) * p
                    drawCircle(color.copy(alpha = 0.55f * (1 - p)), radius = this.size.minDimension / 2 * scale, style = Stroke(1.5.dp.toPx()))
                },
            )
        }
        content()
    }
}

/** A horizontal dashed or solid line, for the phone → car diagrams. */
@Composable
fun RowScope.LinkLine(color: Color = DC.Line, dashed: Boolean = true) {
    Box(
        Modifier.weight(1f).height(2.dp).drawBehind {
            drawLine(
                color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 2.dp.toPx(),
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null,
            )
        },
    )
}

/** A numbered circle for steps. */
@Composable
fun StepNumber(n: Int, filled: Boolean = false, size: Dp = 24.dp) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (filled) DC.Accent else DC.AccentSurface)
            .border(if (filled) 0.dp else 1.5.dp, DC.Accent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$n", color = if (filled) DC.OnAccent else DC.Accent, fontSize = if (size > 24.dp) 14.sp else 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** A green tick in a soft disc, for finished steps. */
@Composable
fun DoneBadge(size: Dp = 28.dp, solid: Boolean = false) {
    Box(Modifier.size(size).clip(CircleShape).background(if (solid) DC.Good else DC.GoodBadge), contentAlignment = Alignment.Center) {
        Icon(DcIcons.Check, contentDescription = null, tint = if (solid) DC.OnAccent else DC.Good, modifier = Modifier.size(size * 0.57f))
    }
}

/** Text where **bold** marks become white and semibold, as in the design's instructions. */
@Composable
fun RichText(text: String, color: Color = DC.TextMid, boldColor: Color = DC.Text, modifier: Modifier = Modifier, style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium) {
    val parts = text.split("**")
    Text(
        buildAnnotatedString {
            parts.forEachIndexed { i, part ->
                if (i % 2 == 1) withStyle(SpanStyle(color = boldColor, fontWeight = FontWeight.SemiBold)) { append(part) } else append(part)
            }
        },
        color = color,
        style = style,
        modifier = modifier,
    )
}

/** An info line in a soft card: icon on the left, text on the right. */
@Composable
fun NoteCard(icon: ImageVector, text: String, iconTint: Color = DC.Muted) {
    DcCard(border = DC.Card, radius = 16.dp, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp).padding(top = 1.dp))
            RichText(text, color = DC.TextBody, modifier = Modifier.weight(1f))
        }
    }
}

/** One checklist row: state icon, label, value on the right. */
@Composable
fun StatusRow(label: String, value: String, ok: Boolean, warn: Boolean = false, showDivider: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).then(
            if (showDivider) Modifier.drawBehind { drawLine(DC.Divider, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) } else Modifier,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            when {
                ok -> Icon(DcIcons.Check, contentDescription = null, tint = DC.Good, modifier = Modifier.size(20.dp))
                warn -> Icon(DcIcons.Warning, contentDescription = null, tint = DC.Warn, modifier = Modifier.size(20.dp))
                else -> Box(Modifier.size(10.dp).border(2.dp, DC.Muted, CircleShape))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium,
            color = when { ok -> DC.Good; warn -> DC.Warn; else -> DC.Muted },
        )
    }
}
