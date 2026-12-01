package dev.caraalink.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.caraalink.R
import dev.caraalink.aa.AndroidAutoServer
import dev.caraalink.connection.CarLink
import dev.caraalink.connection.ConnectionSnapshot
import dev.caraalink.connection.ConnectionStateHolder
import dev.caraalink.connection.WirelessPhase
import dev.caraalink.diagnostics.DiagnosticLogger
import dev.caraalink.mirror.MirrorRequestActivity
import dev.caraalink.mirror.PhoneTouchService
import dev.caraalink.service.CarConnector
import dev.caraalink.service.UsbLinkForegroundService
import dev.caraalink.settings.AppSettings
import dev.caraalink.settings.ConnectMethod
import dev.caraalink.ui.theme.DC
import dev.caraalink.wireless.HotspotLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

private const val POLL_MS = 2_000L

/** Polls [read] off the main thread every 2 s while the screen is resumed. */
@Composable
private fun rememberPolled(read: () -> Boolean): Boolean {
    var value by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = withContext(Dispatchers.IO) { read() }
                delay(POLL_MS)
            }
        }
    }
    return value
}

@Composable
fun rememberServerRunning(): Boolean = rememberPolled { AndroidAutoServer.isRunning() }

@Composable
private fun rememberConnection(): ConnectionSnapshot {
    var snapshot by remember { mutableStateOf(ConnectionStateHolder.snapshot) }
    DisposableEffect(Unit) {
        val main = Handler(Looper.getMainLooper())
        val listener: (ConnectionSnapshot) -> Unit = { s -> main.post { snapshot = s } }
        ConnectionStateHolder.addListener(listener)
        onDispose { ConnectionStateHolder.removeListener(listener) }
    }
    return snapshot
}

/** Starts the wireless search: the remembered car, or [address] when the driver picked one. */
fun startWireless(context: Context, address: String? = null, name: String? = null) =
    CarConnector.startWireless(context, address, name)

private fun stopLink(context: Context) {
    context.startService(Intent(context, UsbLinkForegroundService::class.java).setAction(UsbLinkForegroundService.ACTION_STOP))
}

/** Permissions a connection uses: the status notification, the car's microphone, and Wi-Fi Direct's nearby scan. */
private fun connectPermissions(method: ConnectMethod) = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
    add(Manifest.permission.RECORD_AUDIO)
    if (method == ConnectMethod.DIRECT) add(NEARBY_PERMISSION)
}

private fun openHotspotSettings(context: Context) {
    val tether = Intent("android.settings.TETHER_SETTINGS")
    runCatching { context.startActivity(tether) }.onFailure {
        context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
    }
}

/** The method the current or last search used, so the screens describe what is really happening. */
private fun activeMethod(connection: ConnectionSnapshot, picked: ConnectMethod): ConnectMethod = when (connection.link) {
    CarLink.CABLE -> ConnectMethod.USB
    else -> ConnectMethod.forAddress(connection.target?.address) ?: picked
}

@Composable
fun HomeScreen(onOpenSettings: () -> Unit, onOpenNearby: () -> Unit, onChangeMethod: () -> Unit, onTroubleshoot: () -> Unit) {
    val context = LocalContext.current
    val serverRunning = rememberServerRunning()
    val connection = rememberConnection()
    val method = remember { mutableStateOf(AppSettings.connectMethod(context)) }.also {
        // Picked on another screen; re-read whenever Home is shown again.
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { it.value = AppSettings.connectMethod(context) } }
    }.value
    val carConnected = connection.phase.isCarConnected()
    val state = homeState(serverRunning, carConnected, connection.wireless)

    // Ask for what the connection needs, then start it.
    var pendingConnect by remember { mutableStateOf(false) }
    val connectNow = {
        when (CarConnector.connect(context, method)) {
            CarConnector.Result.PICK_CAR -> onOpenNearby()
            else -> {}
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (pendingConnect) {
            pendingConnect = false
            connectNow()
        }
    }
    val connect = {
        val missing = connectPermissions(method).filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) connectNow() else {
            pendingConnect = true
            ask.launch(missing.toTypedArray())
        }
    }

    when (state) {
        HomeState.NEEDS_TAP -> NeedsFixContent(onOpenSettings, onTroubleshoot)
        HomeState.CONNECTED -> ConnectedContent(connection, activeMethod(connection, method), onOpenSettings)
        HomeState.SEARCHING, HomeState.CONNECTING -> ConnectingContent(connection, activeMethod(connection, method)) { stopLink(context) }
        else -> ReadyContent(state, connection, method, onOpenSettings, onChangeMethod, connect)
    }
}

// ---------------------------------------------------------------------------------------------
// Ready

@Composable
private fun ReadyContent(
    state: HomeState,
    connection: ConnectionSnapshot,
    method: ConnectMethod,
    onOpenSettings: () -> Unit,
    onChangeMethod: () -> Unit,
    onConnect: () -> Unit,
) {
    val context = LocalContext.current
    val hotspotOn = rememberPolled { HotspotLink.hotspotInterfaces().isNotEmpty() }
    val onWifi = rememberPolled { HotspotLink.wifiInterfaces().isNotEmpty() }
    val wifiEnabled = rememberPolled { context.getSystemService(WifiManager::class.java)?.isWifiEnabled == true }
    val info = method.info

    // What still blocks a wireless connect, if anything.
    val blocker = when (method) {
        ConnectMethod.HOTSPOT -> !hotspotOn
        ConnectMethod.SAME_WIFI -> !onWifi
        ConnectMethod.DIRECT -> !wifiEnabled
        ConnectMethod.USB -> false
    }

    DcScreen(
        top = { WordmarkBar { SquareIconButton(DcIcons.Sliders, stringResource(R.string.settings), onOpenSettings) } },
        bottom = {
            if (blocker) {
                BlockerCard(method)
            } else if (state == HomeState.NOT_FOUND || state == HomeState.WIFI_OFF) {
                NotFoundCard(connection, method)
            }
            MethodCard(method, showHint = blocker, onChangeMethod)
            when {
                blocker -> {}
                method == ConnectMethod.USB -> PrimaryAction(stringResource(R.string.home2_cable_waiting), {}, height = 60.dp, enabled = false)
                method == ConnectMethod.DIRECT && CarConnector.targetFor(context, method) == null ->
                    PrimaryAction(stringResource(R.string.home2_choose_car), onConnect, height = 60.dp, trailingIcon = DcIcons.Arrow)
                state == HomeState.NOT_FOUND || state == HomeState.WIFI_OFF ->
                    PrimaryAction(stringResource(R.string.home_try_again), onConnect, height = 60.dp, trailingIcon = DcIcons.Refresh)
                else -> PrimaryAction(stringResource(R.string.home2_connect), onConnect, height = 60.dp, trailingIcon = DcIcons.Arrow)
            }
        },
    ) {
        DcCard(radius = 24.dp, padding = PaddingValues(20.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PhoneToCar(info.viaIcon, dashed = method != ConnectMethod.USB)
                Text(stringResource(R.string.home2_ready), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                if (blocker && method == ConnectMethod.HOTSPOT) {
                    Text(stringResource(R.string.home2_hotspot_off_sub), style = MaterialTheme.typography.bodyMedium,
                        color = DC.Muted, textAlign = TextAlign.Center)
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NumberedLine(1, stringResource(R.string.home2_step_car))
                        NumberedLine(2, stringResource(if (method == ConnectMethod.USB) R.string.home2_step_plug else R.string.home2_step_connect))
                    }
                }
            }
        }
        // Ready is only shown while the server runs, so its row is always ticked.
        DcCard(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            StatusRow(stringResource(R.string.check2_server), stringResource(R.string.value_running), ok = true)
            when (method) {
                ConnectMethod.HOTSPOT -> StatusRow(stringResource(R.string.check2_hotspot),
                    stringResource(if (hotspotOn) R.string.value_on else R.string.value_off), ok = hotspotOn, warn = !hotspotOn)
                ConnectMethod.SAME_WIFI -> StatusRow(stringResource(R.string.check2_wifi),
                    stringResource(if (onWifi) R.string.value_connected else R.string.value_off), ok = onWifi, warn = !onWifi)
                ConnectMethod.DIRECT -> StatusRow(stringResource(R.string.check2_wifi),
                    stringResource(if (wifiEnabled) R.string.value_on else R.string.value_off), ok = wifiEnabled, warn = !wifiEnabled)
                ConnectMethod.USB -> {}
            }
            StatusRow(stringResource(R.string.check2_car), stringResource(R.string.value_waiting), ok = false, showDivider = false)
        }
    }
}

@Composable
private fun NumberedLine(n: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StepNumber(n)
        RichText(text, modifier = Modifier.weight(1f))
    }
}

/** Phone, link, car screen: the picture at the top of Home. */
@Composable
private fun PhoneToCar(via: ImageVector, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(44.dp, 76.dp).clip(RoundedCornerShape(10.dp)).border(2.dp, DC.TextMid, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.BottomCenter,
        ) { Box(Modifier.padding(bottom = 6.dp).size(14.dp, 3.dp).clip(RoundedCornerShape(2.dp)).background(DC.TextMid)) }
        Row(Modifier.width(80.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LinkLine(dashed = dashed)
            ViaBadge(via, 30.dp, 16.dp)
            LinkLine(dashed = dashed)
        }
        Box(
            Modifier.size(110.dp, 66.dp).clip(RoundedCornerShape(10.dp)).border(2.dp, DC.Faint, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(DcIcons.Car, contentDescription = null, tint = DC.Faint, modifier = Modifier.size(26.dp)) }
    }
}

@Composable
private fun ViaBadge(icon: ImageVector, size: Dp, iconSize: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(DC.AccentSurface).border(1.5.dp, DC.Accent, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = DC.Accent, modifier = Modifier.size(iconSize)) }
}

/** "Connect with ... Change": the picked method, one tap from the chooser. */
@Composable
private fun MethodCard(method: ConnectMethod, showHint: Boolean, onChange: () -> Unit) {
    val name = stringResource(method.info.name)
    val a11y = stringResource(R.string.home2_change_a11y, name)
    Surface(
        onClick = onChange,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics { contentDescription = a11y },
        shape = RoundedCornerShape(18.dp),
        color = DC.Card,
        border = androidx.compose.foundation.BorderStroke(1.dp, DC.CardBorder),
        contentColor = DC.Text,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(DC.AccentSurface), contentAlignment = Alignment.Center) {
                Icon(method.info.icon, contentDescription = null, tint = DC.Accent, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.home2_connect_with), style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Normal, letterSpacing = MaterialTheme.typography.bodySmall.letterSpacing), color = DC.Muted)
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (showHint) Text(stringResource(R.string.home2_change_hint), style = MaterialTheme.typography.bodySmall, color = DC.Muted)
            }
            Text(stringResource(R.string.home2_change), style = MaterialTheme.typography.labelLarge, color = DC.Accent)
        }
    }
}

/** Amber card: the one thing to do before Connect can work for this method. */
@Composable
private fun BlockerCard(method: ConnectMethod) {
    val context = LocalContext.current
    val (title, body, button) = when (method) {
        ConnectMethod.HOTSPOT -> Triple(R.string.home2_hotspot_title, R.string.home2_hotspot_body, R.string.home2_hotspot_button)
        ConnectMethod.SAME_WIFI -> Triple(R.string.home2_wifi_title, R.string.home2_wifi_body, R.string.home2_wifi_button)
        else -> Triple(R.string.home2_wifi_off_title, R.string.home2_wifi_off_body, R.string.home2_wifi_button)
    }
    WarnCard(stringResource(title), stringResource(body)) {
        SmallAction(stringResource(button), {
            if (method == ConnectMethod.HOTSPOT) openHotspotSettings(context) else context.startActivity(Intent(Settings.Panel.ACTION_WIFI))
        }, trailingIcon = DcIcons.External, color = DC.Warn)
    }
}

/** The search ran out: what to check, and any same-name car it saw. */
@Composable
private fun NotFoundCard(connection: ConnectionSnapshot, method: ConnectMethod) {
    val context = LocalContext.current
    val body = when {
        connection.wireless == WirelessPhase.WIFI_OFF -> stringResource(R.string.home2_wifi_off_body)
        method == ConnectMethod.HOTSPOT -> stringResource(R.string.home_hotspot_not_found_body)
        else -> stringResource(R.string.home_not_found_body)
    }
    val title = if (connection.wireless == WirelessPhase.WIFI_OFF) R.string.home2_wifi_off_title else R.string.home2_not_found_title
    WarnCard(stringResource(title), body) {
        connection.suggestion?.let { found ->
            TextButton(onClick = { startWireless(context, found.address, found.name) }) {
                Text(stringResource(R.string.home2_found_nearby, found.name), color = DC.Warn, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun WarnCard(title: String, body: String, action: @Composable () -> Unit) {
    DcCard(background = DC.WarnSurface, border = DC.WarnBorder) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(DcIcons.Warning, contentDescription = null, tint = DC.Warn, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = DC.WarnTitle)
                Text(body, style = MaterialTheme.typography.bodyMedium, color = DC.WarnText)
            }
        }
        Spacer(Modifier.height(14.dp))
        action()
    }
}

// ---------------------------------------------------------------------------------------------
// Connecting

@Composable
private fun ConnectingContent(connection: ConnectionSnapshot, method: ConnectMethod, onCancel: () -> Unit) {
    val info = method.info
    val reconnecting = connection.wireless == WirelessPhase.RECONNECTING
    val found = connection.wireless == WirelessPhase.CONNECTING
    // After 20 s of looking on the hotspot, the likeliest cause is the car not having joined it.
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(found) {
        slow = false
        if (!found) { delay(20_000); slow = true }
    }

    DcScreen(
        top = {
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                SquareIconButton(DcIcons.Back, stringResource(R.string.home_cancel), onCancel)
                Text(stringResource(info.name), style = MaterialTheme.typography.titleMedium, color = DC.TextMid,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(44.dp))
            }
        },
        bottom = { OutlineAction(stringResource(R.string.home_cancel), onCancel) },
        gap = 22.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)) {
            PulseRings(160.dp, from = 0.5f, to = 1.1f) { ViaBadge(info.icon, 80.dp, 36.dp) }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(if (reconnecting) R.string.reconnecting2_title else R.string.connecting2_title),
                    style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Text(stringResource(if (reconnecting) R.string.reconnecting2_sub else R.string.connecting2_sub),
                    style = MaterialTheme.typography.bodyLarge, color = DC.Muted, textAlign = TextAlign.Center)
            }
        }
        DcCard(padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            ProgressStep(if (found) Progress.DONE else Progress.ACTIVE,
                stringResource(if (found) info.foundStep else R.string.connecting2_looking))
            ProgressStep(if (found) Progress.ACTIVE else Progress.WAITING, stringResource(R.string.connecting2_starting))
            ProgressStep(Progress.WAITING, stringResource(R.string.connecting2_showing), last = true)
        }
        NoteCard(
            if (slow && method == ConnectMethod.HOTSPOT) DcIcons.Wifi else DcIcons.Info,
            stringResource(if (slow && method == ConnectMethod.HOTSPOT) R.string.connecting2_tip_hotspot else R.string.connecting2_tip),
        )
    }
}

private enum class Progress { DONE, ACTIVE, WAITING }

@Composable
private fun ProgressStep(progress: Progress, text: String, last: Boolean = false) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            when (progress) {
                Progress.DONE -> Icon(DcIcons.Check, contentDescription = null, tint = DC.Good, modifier = Modifier.size(20.dp))
                Progress.ACTIVE -> Spinner()
                Progress.WAITING -> Box(Modifier.size(10.dp).border(2.dp, DC.Faint, CircleShape))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text, style = MaterialTheme.typography.bodyLarge,
            color = when (progress) { Progress.DONE -> DC.TextMid; Progress.ACTIVE -> DC.Text; Progress.WAITING -> DC.Muted },
            fontWeight = if (progress == Progress.ACTIVE) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
    if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(DC.Divider))
}

// ---------------------------------------------------------------------------------------------
// Connected

@Composable
private fun ConnectedContent(connection: ConnectionSnapshot, method: ConnectMethod, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val cable = connection.link == CarLink.CABLE
    val carName = connection.carName ?: connection.target?.name ?: stringResource(R.string.connected2_your_car)
    val since = connection.connectedSince?.let { android.text.format.DateFormat.getTimeFormat(context).format(Date(it)) } ?: "—"

    DcScreen(
        top = { WordmarkBar { SquareIconButton(DcIcons.Sliders, stringResource(R.string.settings), onOpenSettings) } },
        bottom = {
            if (cable) {
                Text(stringResource(R.string.connected2_unplug), style = MaterialTheme.typography.bodyMedium, color = DC.Muted,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp))
            } else {
                OutlineAction(stringResource(R.string.connected2_disconnect), { stopLink(context) }, color = DC.Danger, border = DC.DangerBorder)
            }
        },
    ) {
        DcCard(background = DC.GoodSurface, border = DC.GoodBorder, radius = 24.dp, padding = PaddingValues(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 24.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(96.dp).clip(CircleShape).background(DC.GoodRing), contentAlignment = Alignment.Center) {
                    DoneBadge(72.dp, solid = true)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.connected2_title), style = MaterialTheme.typography.headlineMedium, color = DC.GoodTitle)
                    Text(stringResource(R.string.connected2_body), style = MaterialTheme.typography.bodyLarge, color = DC.GoodText,
                        textAlign = TextAlign.Center)
                }
            }
        }
        if (connection.mirroring) MirroringCard(context)
        DcCard(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
            DetailRow(DcIcons.Car, stringResource(R.string.connected2_car), carName)
            DetailRow(method.info.icon, stringResource(R.string.connected2_connection), stringResource(method.info.label))
            DetailRow(DcIcons.Clock, stringResource(R.string.connected2_since), since, last = true)
        }
        if (!connection.mirroring) {
            OutlineAction(stringResource(R.string.mirror_show), { MirrorRequestActivity.ask(context) }, leadingIcon = DcIcons.Phone, color = DC.Accent)
            Text(stringResource(R.string.mirror_show_hint), style = MaterialTheme.typography.bodySmall, color = DC.Muted,
                modifier = Modifier.padding(horizontal = 4.dp))
        }
        NoteCard(DcIcons.Info, stringResource(R.string.connected2_note))
    }
}

/** True once DriveCast touch control is on in Accessibility; re-checked whenever the app comes back. */
@Composable
fun rememberTouchControlOn(): Boolean {
    val context = LocalContext.current
    val on = remember { mutableStateOf(PhoneTouchService.isEnabled(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { on.value = PhoneTouchService.isEnabled(context) } }
    return on.value
}

/** The car shows the phone screen: a way back to Android Auto, and touch setup if it's still off. */
@Composable
private fun MirroringCard(context: android.content.Context) {
    val touchOn = rememberTouchControlOn()
    DcCard(background = DC.AccentSurface, border = DC.Accent, radius = 20.dp, padding = PaddingValues(18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(DcIcons.Phone, contentDescription = null, tint = DC.Accent, modifier = Modifier.size(26.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.mirror_on_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.mirror_on_body), style = MaterialTheme.typography.bodySmall, color = DC.Muted)
            }
        }
        Spacer(Modifier.height(14.dp))
        PrimaryAction(stringResource(R.string.mirror_back_to_aa), {
            context.startService(Intent(context, UsbLinkForegroundService::class.java).setAction(UsbLinkForegroundService.ACTION_MIRROR_STOP))
        })
    }
    if (!touchOn) TouchControlCard()
}

/** Asks the driver to turn on DriveCast touch control in Accessibility. */
@Composable
fun TouchControlCard() {
    val context = LocalContext.current
    DcCard(background = DC.WarnSurface, border = DC.WarnBorder, radius = 20.dp, padding = PaddingValues(18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(DcIcons.Warning, contentDescription = null, tint = DC.Warn, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.mirror_touch_title), style = MaterialTheme.typography.titleMedium, color = DC.WarnTitle)
                RichText(stringResource(R.string.mirror_touch_body), color = DC.WarnText)
                RichText(stringResource(R.string.mirror_touch_restricted), color = DC.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        SmallAction(stringResource(R.string.mirror_touch_button), { PhoneTouchService.openSettings(context) }, trailingIcon = DcIcons.External, color = DC.Warn)
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String, last: Boolean = false) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = DC.Muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = DC.Muted, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 12.dp))
    }
    if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(DC.Divider))
}

// ---------------------------------------------------------------------------------------------
// Needs a fix

@Composable
private fun NeedsFixContent(onOpenSettings: () -> Unit, onTroubleshoot: () -> Unit) {
    val context = LocalContext.current
    DcScreen(
        top = { WordmarkBar { SquareIconButton(DcIcons.Sliders, stringResource(R.string.settings), onOpenSettings) } },
        bottom = {
            PrimaryAction(stringResource(R.string.open_aa), { AndroidAutoServer.openSettings(context) }, trailingIcon = DcIcons.External)
            TextButton(onClick = onTroubleshoot, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.fix2_stuck), color = DC.Muted, style = MaterialTheme.typography.bodyMedium)
            }
        },
    ) {
        DcCard(background = DC.WarnSurface, border = DC.WarnBorder, radius = 24.dp, padding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(DC.WarnBorder), contentAlignment = Alignment.Center) {
                    Icon(DcIcons.Warning, contentDescription = null, tint = DC.Warn, modifier = Modifier.size(26.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.fix2_title), style = MaterialTheme.typography.headlineSmall, color = DC.WarnTitle)
                    Text(stringResource(R.string.fix2_body), style = MaterialTheme.typography.bodyMedium, color = DC.WarnText)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GroupLabel(stringResource(R.string.fix2_how))
            DcCard(padding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                val steps = listOf(R.string.fix2_s1, R.string.fix2_s2, R.string.fix2_s3, R.string.fix2_s4)
                steps.forEachIndexed { i, s ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StepNumber(i + 1)
                        RichText(stringResource(s), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        if (i == 1) {
                            Box(Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(DC.Raised), contentAlignment = Alignment.Center) {
                                Icon(DcIcons.Menu, contentDescription = null, tint = DC.TextMid, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    if (i < steps.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(DC.Divider))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Logs

/** Zips the logs and opens the share sheet, so a tester far away can send them over any chat app. */
fun shareLogs(context: Context, scope: kotlinx.coroutines.CoroutineScope) {
    scope.launch {
        runCatching { withContext(Dispatchers.IO) { DiagnosticLogger(context, "app").shareAllLogsIntent() } }
            .onSuccess { context.startActivity(Intent.createChooser(it, null)) }
            .onFailure { Toast.makeText(context, it.toString(), Toast.LENGTH_LONG).show() }
    }
}
