package dev.caraalink.ui

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.caraalink.R
import dev.caraalink.mirror.PhoneTouchService
import dev.caraalink.settings.AppLanguage
import dev.caraalink.settings.AppSettings
import dev.caraalink.settings.ConnectMethod
import dev.caraalink.settings.SettingsActivity
import dev.caraalink.ui.theme.DC
import dev.caraalink.wireless.RememberedCar

/** Page with a back button and a title; Help, About and Nearby cars share it. */
@Composable
fun SubScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = DC.Background, contentColor = DC.Text) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Box(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 8.dp)) { BackBar(title, onBack) }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = content)
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onSetupGuide: () -> Unit, onTroubleshoot: () -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    DcScreen(top = { BackBar(stringResource(R.string.settings), onBack) }, gap = 8.dp) {
        GroupLabel(stringResource(R.string.settings_section_car))
        YourCarCard()

        GroupLabel(stringResource(R.string.settings2_connection), Modifier.padding(top = 16.dp))
        ConnectionToggles()

        GroupLabel(stringResource(R.string.settings2_help), Modifier.padding(top = 16.dp))
        DcCard(padding = PaddingValues(0.dp)) {
            LinkRow(DcIcons.Book, stringResource(R.string.settings2_setup_guide), onClick = onSetupGuide)
            Divider()
            LinkRow(DcIcons.Help, stringResource(R.string.settings2_troubleshooting), onClick = onTroubleshoot)
            Divider()
            LinkRow(DcIcons.Send, stringResource(R.string.settings2_send_logs), chevron = false) { shareLogs(context, scope) }
        }

        GroupLabel(stringResource(R.string.settings_section_app), Modifier.padding(top = 16.dp))
        LanguageRow()

        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }) {
                Text(stringResource(R.string.settings_advanced), color = DC.Accent, style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = onAbout) {
                Text(stringResource(R.string.settings_about), color = DC.Accent, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.weight(1f))
            Byline(Modifier.padding(end = 4.dp))
        }
    }
}

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().padding(start = 50.dp).height(1.dp).background(DC.Divider))

@Composable
private fun LinkRow(icon: ImageVector, text: String, chevron: Boolean = true, value: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = DC.TextMid, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (value != null) {
            Text(value, style = MaterialTheme.typography.bodyMedium, color = DC.Muted)
            Spacer(Modifier.width(6.dp))
        }
        if (chevron) Icon(DcIcons.Chevron, contentDescription = null, tint = DC.Faint, modifier = Modifier.size(18.dp))
    }
}

/** Language row; tapping it opens a choice of Follow phone, English and Bahasa Indonesia. */
@Composable
private fun LanguageRow() {
    val current = remember { AppLanguage.current() }
    var picking by remember { mutableStateOf(false) }
    DcCard(padding = PaddingValues(0.dp)) {
        LinkRow(DcIcons.Globe, stringResource(R.string.settings2_language), value = stringResource(current.label)) { picking = true }
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            containerColor = DC.Card,
            title = { Text(stringResource(R.string.settings2_language), style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(Modifier.selectableGroup()) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = lang == current
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp))
                                .selectable(selected = selected, role = Role.RadioButton) {
                                    picking = false
                                    if (!selected) AppLanguage.apply(lang)
                                }.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier.size(22.dp).border(2.dp, if (selected) DC.Accent else DC.Faint, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(DC.Accent)) }
                            Text(stringResource(lang.label), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.home_cancel), color = DC.Accent) }
            },
        )
    }
}

/** The remembered car with Forget, or a note on how one gets saved. */
@Composable
private fun YourCarCard() {
    val context = LocalContext.current
    var car by remember { mutableStateOf(AppSettings.wirelessCar(context)) }
    val method = ConnectMethod.forAddress(car?.address) ?: AppSettings.connectMethod(context)
    DcCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(DC.AccentSurface), contentAlignment = Alignment.Center) {
                Icon(DcIcons.Car, contentDescription = null, tint = if (car != null) DC.Accent else DC.Muted, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(car?.name ?: stringResource(R.string.settings_no_car), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (car != null) stringResource(method.info.carLine) else stringResource(R.string.settings2_saved_car),
                    style = MaterialTheme.typography.bodySmall, color = DC.Muted,
                )
            }
            if (car != null) {
                Surface(
                    onClick = {
                        AppSettings.setWirelessCar(context, null)
                        car = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = DC.DangerSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, DC.DangerBorder),
                    contentColor = DC.Danger,
                    modifier = Modifier.heightIn(min = 40.dp),
                ) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.settings_forget), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

private fun btPermission() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Manifest.permission.BLUETOOTH_CONNECT else null

/** The phone's paired Bluetooth devices, by name. Needs the Nearby devices permission from Android 12. */
@SuppressLint("MissingPermission")
private fun pairedDevices(context: Context): List<RememberedCar> = runCatching {
    context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
        .map { RememberedCar(it.name ?: it.address, it.address) }
        .sortedBy { it.name.lowercase() }
}.getOrDefault(emptyList())

@Composable
private fun ConnectionToggles() {
    val context = LocalContext.current
    var btCar by remember { mutableStateOf(AppSettings.autoConnectBluetooth(context)) }
    var prefer by remember { mutableStateOf(AppSettings.preferWireless(context)) }
    var picking by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        denied = !ok
        if (ok) picking = true
    }

    DcCard(padding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
        ToggleRow(
            stringResource(R.string.settings2_auto),
            btCar?.let { stringResource(R.string.settings2_auto_hint_car, it.name) }
                ?: if (denied) stringResource(R.string.bt_permission_needed) else stringResource(R.string.settings2_auto_hint),
            on = btCar != null,
        ) { on ->
            if (!on) {
                AppSettings.setAutoConnectBluetooth(context, null)
                btCar = null
            } else {
                val p = btPermission()
                if (p == null || context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) picking = true else ask.launch(p)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(DC.Divider))
        val touchOn = rememberTouchControlOn()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { PhoneTouchService.openSettings(context) }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.settings2_touch), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(if (touchOn) R.string.settings2_touch_on else R.string.settings2_touch_off),
                    style = MaterialTheme.typography.bodySmall, color = if (touchOn) DC.Good else DC.Muted)
            }
            Icon(DcIcons.External, contentDescription = null, tint = DC.Faint, modifier = Modifier.size(18.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(DC.Divider))
        ToggleRow(stringResource(R.string.settings2_prefer), stringResource(R.string.settings2_prefer_hint), on = prefer) {
            AppSettings.setPreferWireless(context, it)
            prefer = it
        }
    }

    if (picking) {
        val devices = remember { pairedDevices(context) }
        AlertDialog(
            onDismissRequest = { picking = false },
            containerColor = DC.Card,
            title = { Text(stringResource(R.string.bt_pick_title), style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(if (devices.isEmpty()) R.string.bt_none else R.string.bt_pick_body),
                        style = MaterialTheme.typography.bodyMedium, color = DC.Muted)
                    Spacer(Modifier.height(8.dp))
                    devices.forEach { d ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).clickable {
                                AppSettings.setAutoConnectBluetooth(context, d)
                                btCar = d
                                picking = false
                            }.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(DcIcons.Bluetooth, contentDescription = null, tint = DC.Accent, modifier = Modifier.size(20.dp))
                            Text(d.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.home_cancel), color = DC.Accent) }
            },
        )
    }
}

@Composable
private fun ToggleRow(label: String, hint: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = DC.Muted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = on, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = DC.Accent, checkedThumbColor = DC.OnAccent, checkedBorderColor = DC.Accent,
                uncheckedTrackColor = DC.Line, uncheckedThumbColor = DC.TextMid, uncheckedBorderColor = DC.Line,
            ),
        )
    }
}
