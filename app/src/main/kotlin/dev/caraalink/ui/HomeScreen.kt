package dev.caraalink.ui

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import dev.caraalink.service.UsbLinkForegroundService
import dev.caraalink.settings.AppSettings
import dev.caraalink.ui.theme.LocalStatusColors
import dev.caraalink.wireless.HotspotLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SERVER_POLL_MS = 2_000L

/** True while the screen is resumed: polls the head unit server every 2 s. */
@Composable
fun rememberServerRunning(): Boolean {
    var running by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                running = withContext(Dispatchers.IO) { AndroidAutoServer.isRunning() }
                delay(SERVER_POLL_MS)
            }
        }
    }
    return running
}

/** True while the phone's own hotspot is up; polled like the server. */
@Composable
private fun rememberHotspotOn(): Boolean {
    var on by remember { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                on = withContext(Dispatchers.IO) { HotspotLink.hotspotInterfaces().isNotEmpty() }
                delay(SERVER_POLL_MS)
            }
        }
    }
    return on
}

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

/** The app name on screens without the settings button. */
@Composable
fun BrandBar(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.app_name),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.padding(horizontal = 24.dp, vertical = 18.dp),
    )
}

/** Starts the wireless search: the remembered car, or [address] when the driver picked one. */
fun startWireless(context: Context, address: String? = null, name: String? = null) {
    val intent = Intent(context, UsbLinkForegroundService::class.java).setAction(UsbLinkForegroundService.ACTION_START_WIRELESS)
    if (address != null) intent.putExtra(UsbLinkForegroundService.EXTRA_CAR_ADDRESS, address).putExtra(UsbLinkForegroundService.EXTRA_CAR_NAME, name)
    context.startForegroundService(intent)
}

/** The remembered car, or the phone's hotspot when no car is saved yet: the common case needs no list. */
internal fun connectWirelessly(context: Context) {
    val car = AppSettings.wirelessCar(context)
    if (car != null) {
        startWireless(context, car.address, car.name)
    } else {
        startWireless(context, HotspotLink.ADDRESS, context.getString(R.string.hotspot_car_name))
    }
}

private fun retryWireless(context: Context, connection: ConnectionSnapshot) {
    val car = carToRetry(connection, AppSettings.wirelessCar(context))
    if (car != null) startWireless(context, car.address, car.name) else connectWirelessly(context)
}

private fun stopLink(context: Context) {
    context.startService(Intent(context, UsbLinkForegroundService::class.java).setAction(UsbLinkForegroundService.ACTION_STOP))
}

private enum class Tone { NEUTRAL, BUSY, GOOD, ATTENTION }

@Composable
fun HomeScreen(onOpenSettings: () -> Unit, onOpenNearby: () -> Unit) {
    val context = LocalContext.current
    val serverRunning = rememberServerRunning()
    val hotspotOn = rememberHotspotOn()
    val connection = rememberConnection()
    val carConnected = connection.phase.isCarConnected()
    val state = homeState(serverRunning, carConnected, connection.wireless)
    val target = carToRetry(connection, AppSettings.wirelessCar(context))
    val carName = connection.carName ?: target?.name ?: stringResource(R.string.state_connected)
    val cable = carConnected && connection.link == CarLink.CABLE

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            DashTopBar(onOpenSettings)
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                when (state) {
                    HomeState.READY -> StatusCard(Tone.NEUTRAL, painterResource(R.drawable.ic_car),
                        stringResource(R.string.home_ready_title), stringResource(R.string.home_ready_body))
                    HomeState.SEARCHING -> StatusCard(Tone.BUSY, null,
                        stringResource(R.string.home_searching_title), stringResource(R.string.home_searching_body))
                    HomeState.CONNECTING -> StatusCard(Tone.BUSY, null,
                        stringResource(R.string.home_connecting_title), stringResource(R.string.home_connecting_body))
                    HomeState.CONNECTED -> StatusCard(Tone.GOOD, rememberVectorPainter(Icons.Rounded.CheckCircle),
                        stringResource(R.string.home_connected_title), stringResource(R.string.home_connected_body))
                    HomeState.NEEDS_TAP -> StatusCard(Tone.ATTENTION, rememberVectorPainter(Icons.Rounded.Warning),
                        stringResource(R.string.home_needs_tap_title), stringResource(R.string.home_needs_tap_body))
                    HomeState.NOT_FOUND -> StatusCard(
                        Tone.ATTENTION, rememberVectorPainter(Icons.Rounded.Warning),
                        if (connection.wireless == WirelessPhase.FAILED) stringResource(R.string.home_failed_title, target?.name ?: "")
                        else stringResource(R.string.home_not_found_title),
                        stringResource(
                            if (HotspotLink.isHotspot(target?.address)) R.string.home_hotspot_not_found_body else R.string.home_not_found_body,
                        ),
                    )
                    HomeState.WIFI_OFF -> StatusCard(Tone.ATTENTION, rememberVectorPainter(Icons.Rounded.Warning),
                        stringResource(R.string.home_wifi_off_title), stringResource(R.string.home_wifi_off_body))
                }
                Spacer(Modifier.height(16.dp))
                if (state == HomeState.NEEDS_TAP) {
                    FixSteps()
                } else {
                    Checklist(serverRunning, hotspotOn, carConnected, cable, if (carConnected) carName else null)
                }
                if (state == HomeState.CONNECTED) {
                    Text(
                        stringResource(if (cable) R.string.home_cable_disconnect else R.string.home_connected_close),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp),
                    )
                }
                if (state == HomeState.NOT_FOUND) {
                    connection.suggestion?.let { found ->
                        Spacer(Modifier.height(12.dp))
                        RowCard {
                            CardRow(painterResource(R.drawable.ic_car), stringResource(R.string.home_found_nearby, found.name),
                                iconTint = MaterialTheme.colorScheme.primary) { startWireless(context, found.address, found.name) }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HomeActions(state, connection, onOpenNearby)
            }
        }
    }
}

/** The big status at the top: what is going on, in one line, coloured by how it's going. */
@Composable
private fun StatusCard(tone: Tone, icon: Painter?, title: String, body: String) {
    val status = LocalStatusColors.current
    val (container, content) = when (tone) {
        Tone.NEUTRAL, Tone.BUSY -> status.neutralContainer to MaterialTheme.colorScheme.onSurface
        Tone.GOOD -> status.successContainer to status.success
        Tone.ATTENTION -> status.warningContainer to status.warning
    }
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(container).padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (icon == null) {
                CircularProgressIndicator(Modifier.size(36.dp), strokeWidth = 3.dp, color = MaterialTheme.colorScheme.primary)
            } else {
                Icon(icon, contentDescription = null, tint = if (tone == Tone.NEUTRAL) MaterialTheme.colorScheme.onSurfaceVariant else content,
                    modifier = Modifier.size(40.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = content, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            color = if (tone == Tone.NEUTRAL || tone == Tone.BUSY) MaterialTheme.colorScheme.onSurfaceVariant else content)
    }
}

/** What's ready and what's missing, one row each. */
@Composable
private fun Checklist(serverRunning: Boolean, hotspotOn: Boolean, carConnected: Boolean, cable: Boolean, carName: String?) {
    val status = LocalStatusColors.current
    val ok = rememberVectorPainter(Icons.Rounded.CheckCircle)
    val todo = painterResource(R.drawable.ic_circle_outline)
    val warn = rememberVectorPainter(Icons.Rounded.Warning)
    val muted = MaterialTheme.colorScheme.outline
    RowCard {
        CardRow(
            if (serverRunning) ok else warn,
            stringResource(if (serverRunning) R.string.check_aa_ready else R.string.check_aa_off),
            iconTint = if (serverRunning) status.success else status.warning,
        )
        // The hotspot only matters for wireless; once the cable is in, it's noise.
        if (!cable) {
            RowDivider()
            CardRow(
                if (hotspotOn) ok else todo,
                stringResource(if (hotspotOn) R.string.check_hotspot_on else R.string.check_hotspot_off),
                iconTint = if (hotspotOn) status.success else muted,
                detail = if (hotspotOn) null else stringResource(R.string.check_hotspot_off_detail),
            )
        }
        RowDivider()
        CardRow(
            if (carConnected) ok else todo,
            when {
                !carConnected -> stringResource(R.string.check_car_none)
                cable -> stringResource(R.string.check_car_cable)
                else -> stringResource(R.string.check_car_wireless)
            },
            iconTint = if (carConnected) status.success else muted,
            detail = carName,
        )
    }
}

/** The four taps that bring Android Auto's server back, next to the button that starts them. */
@Composable
private fun FixSteps() {
    RowCard {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.fix_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            listOf(R.string.fix_step1, R.string.fix_step2, R.string.fix_step3, R.string.fix_step4).forEachIndexed { i, step ->
                Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(26.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(step), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** One main action per state, with at most one quieter one under it. */
@Composable
private fun HomeActions(state: HomeState, connection: ConnectionSnapshot, onOpenNearby: () -> Unit) {
    val context = LocalContext.current
    when (state) {
        HomeState.READY -> {
            GlowButton(stringResource(R.string.home_connect_wirelessly), { connectWirelessly(context) }, icon = painterResource(R.drawable.ic_wifi))
            Text(
                stringResource(R.string.home_cable_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
            DashLink(stringResource(R.string.home_other_cars), onOpenNearby)
        }
        HomeState.SEARCHING, HomeState.CONNECTING -> SecondaryButton(stringResource(R.string.home_cancel), { stopLink(context) })
        HomeState.CONNECTED -> if (connection.link == CarLink.WIRELESS) SecondaryButton(stringResource(R.string.home_disconnect), { stopLink(context) })
        HomeState.NEEDS_TAP -> GlowButton(stringResource(R.string.open_aa), { AndroidAutoServer.openSettings(context) })
        HomeState.NOT_FOUND -> {
            GlowButton(stringResource(R.string.home_try_again), { retryWireless(context, connection) })
            DashLink(stringResource(R.string.home_choose_car), onOpenNearby)
        }
        HomeState.WIFI_OFF -> {
            GlowButton(stringResource(R.string.home_wifi_settings), { context.startActivity(Intent(Settings.Panel.ACTION_WIFI)) })
            DashLink(stringResource(R.string.home_try_again)) { retryWireless(context, connection) }
        }
    }
}

/** Zips the logs and opens the share sheet, so a tester far away can send them over any chat app. */
fun shareLogs(context: Context, scope: kotlinx.coroutines.CoroutineScope) {
    scope.launch {
        runCatching { withContext(Dispatchers.IO) { DiagnosticLogger(context, "app").shareAllLogsIntent() } }
            .onSuccess { context.startActivity(Intent.createChooser(it, null)) }
            .onFailure { Toast.makeText(context, it.toString(), Toast.LENGTH_LONG).show() }
    }
}

/** A text link that sends the logs; used where a screen has no Settings route. */
@Composable
fun SendLogsLink() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    DashLink(stringResource(R.string.home_send_logs)) { shareLogs(context, scope) }
}
