package dev.caraalink.ui

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.caraalink.R
import dev.caraalink.settings.AppSettings
import dev.caraalink.settings.SettingsActivity

/** Page with a back arrow and a title; Settings, Help, About and Nearby cars share it. */
@Composable
fun SubScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.width(4.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = content)
        }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onHelp: () -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    SubScreen(stringResource(R.string.settings), onBack) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            SectionLabel(stringResource(R.string.settings_section_car))
            WirelessCarCard()

            SectionLabel(stringResource(R.string.settings_section_help))
            RowCard {
                CardRow(painterResource(R.drawable.ic_help), stringResource(R.string.settings_help_row), onClick = onHelp)
                RowDivider()
                CardRow(rememberVectorPainter(Icons.AutoMirrored.Rounded.Send), stringResource(R.string.home_send_logs)) {
                    shareLogs(context, scope)
                }
            }

            SectionLabel(stringResource(R.string.settings_section_app))
            RowCard {
                CardRow(painterResource(R.drawable.ic_tune), stringResource(R.string.settings_advanced)) {
                    context.startActivity(Intent(context, SettingsActivity::class.java))
                }
                RowDivider()
                CardRow(rememberVectorPainter(Icons.Rounded.Info), stringResource(R.string.settings_about), onClick = onAbout)
            }
            Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { Byline() }
        }
    }
}

/** The remembered car with Forget, or a note on how one gets saved. */
@Composable
private fun WirelessCarCard() {
    val context = LocalContext.current
    var car by remember { mutableStateOf(AppSettings.wirelessCar(context)) }
    RowCard {
        val saved = car
        if (saved == null) {
            CardRow(
                painterResource(R.drawable.ic_car),
                stringResource(R.string.settings_no_car),
                detail = stringResource(R.string.settings_no_car_detail),
            )
        } else {
            CardRow(
                painterResource(R.drawable.ic_car),
                saved.name,
                iconTint = MaterialTheme.colorScheme.primary,
                trailing = {
                    TextButton(onClick = {
                        AppSettings.setWirelessCar(context, null)
                        car = null
                    }) { Text(stringResource(R.string.settings_forget), color = MaterialTheme.colorScheme.error) }
                },
            )
        }
    }
}
