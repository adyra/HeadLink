package dev.caraalink.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.caraalink.R
import dev.caraalink.aa.AndroidAutoServer
import dev.caraalink.settings.AppSettings
import dev.caraalink.ui.theme.DC
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SPLASH_MIN_MS = 900L
private const val SETUP_POLL_MS = 2_000L
private const val DONE_HOLD_MS = 1_400L

/** Logo with waves while the first server check runs; then [onChecked] with whether the server is up. */
@Composable
fun SplashScreen(onChecked: (serverRunning: Boolean) -> Unit) {
    LaunchedEffect(Unit) {
        val started = System.currentTimeMillis()
        val running = withContext(Dispatchers.IO) { AndroidAutoServer.isRunning() }
        delay((SPLASH_MIN_MS - (System.currentTimeMillis() - started)).coerceAtLeast(0))
        onChecked(running)
    }
    Surface(Modifier.fillMaxSize(), color = DC.Background, contentColor = DC.Text) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp).padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                PulseRings(240.dp, count = 3, periodMs = 2800) {
                    Box(Modifier.size(124.dp).clip(RoundedCornerShape(36.dp)).background(DC.AccentSurface), contentAlignment = Alignment.Center) {
                        LogoTile(104.dp, 30.dp, 64.dp)
                    }
                }
                Spacer(Modifier.height(28.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayLarge)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.splash_tagline), style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                    color = DC.Muted, textAlign = TextAlign.Center)
            }
            LoadingDots()
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.splash_checking), style = MaterialTheme.typography.bodyMedium, color = DC.Muted)
        }
    }
}

@Composable
private fun LoadingDots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) { i ->
            val a by t.animateFloat(
                0.25f, 1f, infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Reverse, StartOffset(200 * i)), label = "dot$i",
            )
            Box(Modifier.size(8.dp).alpha(a).clip(CircleShape).background(DC.Accent))
        }
    }
}

/** The two one-time steps: developer settings, then the head unit server. Moves on by itself once the server runs. */
@Composable
fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var devConfirmed by remember { mutableStateOf(AppSettings.devModeConfirmed(context)) }
    var serverRunning by remember { mutableStateOf(false) }
    var checks by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val step = SetupProgress(devConfirmed, serverRunning).currentStep()

    LaunchedEffect(lifecycle, checks) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (!serverRunning) {
                serverRunning = withContext(Dispatchers.IO) { AndroidAutoServer.isRunning() }
                if (!serverRunning) delay(SETUP_POLL_MS)
            }
        }
    }
    LaunchedEffect(serverRunning) {
        if (serverRunning) {
            AppSettings.setSetupComplete(context, true)
            delay(DONE_HOLD_MS)
            onDone()
        }
    }

    DcScreen(
        top = {
            WordmarkBar {
                Text(stringResource(R.string.setup2_tag), style = MaterialTheme.typography.bodySmall, color = DC.Muted)
            }
        },
        gap = 20.dp,
        bottom = {
            if (step == 3) {
                Text(stringResource(R.string.setup2_going_home), style = MaterialTheme.typography.bodyMedium, color = DC.Muted,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                FillBar(DONE_HOLD_MS.toInt())
                OutlineAction(stringResource(R.string.setup2_go_now), onDone)
            } else {
                Text(stringResource(R.string.setup2_auto_note), style = MaterialTheme.typography.bodySmall, color = DC.Muted,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                OutlineAction(stringResource(R.string.setup2_check_again), { scope.launch { checks++ } }, leadingIcon = DcIcons.Refresh)
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(if (step == 3) R.string.setup2_done_title else R.string.setup2_title), style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(if (step == 3) R.string.setup2_done_body else R.string.setup2_subtitle),
                style = MaterialTheme.typography.bodyLarge, color = DC.Muted)
        }
        val a11y = stringResource(R.string.setup2_steps_a11y, step.coerceAtMost(2))
        Row(Modifier.fillMaxWidth().semantics { contentDescription = a11y }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(2) { i ->
                val color = when {
                    step == 3 -> DC.Good
                    i < step -> DC.Accent
                    else -> DC.CardBorder
                }
                Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(color))
            }
        }
        if (step == 3) {
            Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(112.dp).clip(CircleShape).background(DC.GoodRing), contentAlignment = Alignment.Center) {
                    DoneBadge(88.dp, solid = true)
                }
            }
        }

        // Step 1: developer settings.
        if (step > 1) {
            DoneStep(stringResource(R.string.setup2_dev_title), stringResource(R.string.setup2_dev_done))
        } else {
            ActiveStep(1, stringResource(R.string.setup2_dev_title)) {
                RichText(stringResource(R.string.setup2_dev_body), color = DC.TextBody)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SmallAction(stringResource(R.string.open_aa), { AndroidAutoServer.openSettings(context) }, trailingIcon = DcIcons.External)
                    TextButton(onClick = {
                        AppSettings.setDevModeConfirmed(context, true)
                        devConfirmed = true
                    }) { Text(stringResource(R.string.setup2_dev_confirm), color = DC.Accent, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }

        // Step 2: head unit server.
        when {
            step == 3 -> DcCard(background = DC.GoodSurface, border = DC.Good, borderWidth = 1.5.dp, radius = 18.dp,
                padding = PaddingValues(horizontal = 16.dp, vertical = 18.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    DoneBadge(solid = true)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.setup2_server_title), style = MaterialTheme.typography.titleMedium, color = DC.GoodTitle)
                        Text(stringResource(R.string.setup2_server_found), style = MaterialTheme.typography.bodyMedium,
                            color = DC.GoodText, fontWeight = FontWeight.Medium)
                    }
                }
            }
            step == 2 -> ActiveStep(2, stringResource(R.string.setup2_server_title)) {
                RichText(stringResource(R.string.setup2_server_body), color = DC.TextBody)
                Text(stringResource(R.string.setup2_server_note), style = MaterialTheme.typography.bodySmall, color = DC.Muted)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 4.dp)) {
                    SmallAction(stringResource(R.string.open_aa), { AndroidAutoServer.openSettings(context) }, trailingIcon = DcIcons.External)
                    Spinner(12.dp, 2.dp)
                    Text(stringResource(R.string.setup2_waiting), style = MaterialTheme.typography.bodySmall, color = DC.Muted)
                }
            }
            else -> PendingStep(2, stringResource(R.string.setup2_server_title))
        }

        if (step < 3) NoteCard(DcIcons.Wifi, stringResource(R.string.setup2_hotspot_tip))
    }
}

/** A progress bar that fills once over [ms], for "Taking you to Home…". */
@Composable
private fun FillBar(ms: Int) {
    var go by remember { mutableStateOf(false) }
    val p by animateFloatAsState(if (go) 1f else 0f, tween(ms, easing = LinearEasing), label = "fill")
    LaunchedEffect(Unit) { go = true }
    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(DC.CardBorder)) {
        Box(Modifier.fillMaxWidth(p).height(4.dp).clip(RoundedCornerShape(2.dp)).background(DC.Good))
    }
}

@Composable
private fun DoneStep(title: String, detail: String) {
    DcCard(radius = 18.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            DoneBadge()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = DC.TextMid)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = DC.Muted)
            }
        }
    }
}

@Composable
private fun ActiveStep(n: Int, title: String, body: @Composable () -> Unit) {
    DcCard(background = DC.AccentSurface, border = DC.Accent, borderWidth = 1.5.dp, radius = 18.dp,
        padding = PaddingValues(horizontal = 16.dp, vertical = 18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            StepNumber(n, filled = true, size = 28.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                body()
            }
        }
    }
}

@Composable
private fun PendingStep(n: Int, title: String) {
    DcCard(radius = 18.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(CircleShape).background(DC.Raised), contentAlignment = Alignment.Center) {
                Text("$n", color = DC.Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = DC.Muted)
        }
    }
}
