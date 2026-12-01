package dev.caraalink.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.caraalink.R
import dev.caraalink.settings.AppSettings
import dev.caraalink.settings.ConnectMethod
import dev.caraalink.ui.theme.DC

/** Pick how DriveCast reaches the car; the pick is remembered. */
@Composable
fun ChooseMethodScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var picked by rememberSaveable { mutableStateOf(AppSettings.connectMethod(context)) }

    DcScreen(
        top = { BackBar(stringResource(R.string.method_title), onBack) },
        gap = 8.dp,
        bottom = {
            PrimaryAction(stringResource(R.string.method_use, stringResource(picked.info.name)), {
                AppSettings.setConnectMethod(context, picked)
                onBack()
            })
        },
    ) {
        Text(stringResource(R.string.method_subtitle), style = MaterialTheme.typography.bodyMedium, color = DC.Muted,
            modifier = Modifier.padding(bottom = 6.dp))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            var lastWireless: Boolean? = null
            ConnectMethod.entries.forEach { m ->
                if (m.wireless != lastWireless) {
                    GroupLabel(stringResource(if (m.wireless) R.string.method_group_wireless else R.string.method_group_wired),
                        Modifier.padding(top = 6.dp))
                    lastWireless = m.wireless
                }
                MethodOption(m, selected = m == picked) { picked = m }
            }
        }
    }
}

@Composable
private fun MethodOption(method: ConnectMethod, selected: Boolean, onPick: () -> Unit) {
    val info = method.info
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) DC.AccentSurface else DC.Card)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) DC.Accent else DC.CardBorder, shape)
            .animateContentSize(),
    ) {
        Row(
            Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onPick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) DC.Accent else DC.Raised),
                contentAlignment = Alignment.Center,
            ) { Icon(info.icon, contentDescription = null, tint = if (selected) DC.OnAccent else DC.TextMid, modifier = Modifier.size(22.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(info.name), style = MaterialTheme.typography.titleMedium)
                    if (info.recommended) {
                        Text(
                            stringResource(R.string.method_recommended).uppercase(),
                            style = MaterialTheme.typography.labelSmall, color = DC.Good,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(DC.GoodBadge).padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
                Text(stringResource(info.desc), style = MaterialTheme.typography.bodySmall, color = DC.Muted)
            }
            Box(
                Modifier.size(22.dp).border(2.dp, if (selected) DC.Accent else DC.Faint, CircleShape),
                contentAlignment = Alignment.Center,
            ) { if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(DC.Accent)) }
        }
        if (selected) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(DC.AccentDivider))
                Spacer(Modifier.height(14.dp))
                Diagram(method)
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.method_you_need).uppercase(), style = MaterialTheme.typography.labelMedium.copy(
                    letterSpacing = MaterialTheme.typography.labelSmall.letterSpacing), color = DC.Muted)
                Spacer(Modifier.height(6.dp))
                info.needs.forEach { need ->
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(DcIcons.Check, contentDescription = null, tint = DC.Good, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                        Text(stringResource(need), style = MaterialTheme.typography.bodyMedium, color = DC.TextSoft)
                    }
                }
            }
        }
    }
}

/** Phone — via — car, with a dashed line for wireless and a solid one for the cable. */
@Composable
private fun Diagram(method: ConnectMethod) {
    val info = method.info
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        End(DcIcons.Phone, stringResource(R.string.method_phone))
        LinkLine(DC.AccentLine, dashed = method.wireless)
        Column(Modifier.widthIn(min = 64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(DC.Background).border(BorderStroke(1.5.dp, DC.Accent), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(info.viaIcon, contentDescription = null, tint = DC.Accent, modifier = Modifier.size(16.dp)) }
            Text(stringResource(info.via), style = MaterialTheme.typography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                letterSpacing = MaterialTheme.typography.bodySmall.letterSpacing), color = DC.Muted, maxLines = 1)
        }
        LinkLine(DC.AccentLine, dashed = method.wireless)
        End(DcIcons.Car, stringResource(R.string.method_car))
    }
}

@Composable
private fun End(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, contentDescription = null, tint = DC.TextMid, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
            letterSpacing = MaterialTheme.typography.bodySmall.letterSpacing), color = DC.Muted)
    }
}
