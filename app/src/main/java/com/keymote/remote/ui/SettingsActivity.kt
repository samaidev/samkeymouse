package com.keymote.remote.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keymote.remote.R
import com.keymote.remote.model.AppSettings
import com.keymote.remote.model.DeviceType
import com.keymote.remote.transport.DeviceStore

class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = DeviceStore(this)
        setContent {
            MaterialTheme {
                var settings by remember { mutableStateOf(store.loadSettings()) }
                val save: (AppSettings) -> Unit = { s ->
                    settings = s
                    store.saveSettings(s)
                }
                SettingsScreen(settings, save)
            }
        }
    }
}

@Composable
private fun SettingsScreen(settings: AppSettings, save: (AppSettings) -> Unit) {
    var showLayout by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .background(Brush.verticalGradient(listOf(K.BgTop, K.BgBottom)))
            .padding(20.dp)
    ) {
        Text(stringResource(R.string.settings_title), color = K.TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.Bold)

        SectionLabel(stringResource(R.string.connected_device))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PurplePill(
                stringResource(R.string.mac),
                selected = settings.deviceType == DeviceType.MAC,
                onClick = { save(settings.copy(deviceType = DeviceType.MAC)) }
            )
            PurplePill(
                stringResource(R.string.windows_linux),
                selected = settings.deviceType == DeviceType.WINDOWS_LINUX,
                onClick = { save(settings.copy(deviceType = DeviceType.WINDOWS_LINUX)) }
            )
        }

        SectionLabel(stringResource(R.string.layout_section))
        KCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(settings.layout, color = K.TextPrimary, fontSize = 18.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { showLayout = true }) {
                    Text(stringResource(R.string.change), color = K.Orange, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        SectionLabel(stringResource(R.string.touchpad_section))
        SliderRow(
            label = stringResource(R.string.pointer_speed),
            value = settings.pointerSpeed,
            onChange = { save(settings.copy(pointerSpeed = it)) }
        )
        SliderRow(
            label = stringResource(R.string.scroll_speed),
            value = settings.scrollSpeed,
            onChange = { save(settings.copy(scrollSpeed = it)) }
        )
        SwitchRow(
            label = stringResource(R.string.invert_scroll),
            checked = settings.invertScroll,
            onChange = { save(settings.copy(invertScroll = it)) }
        )
        SliderRow(
            label = stringResource(R.string.air_mouse_speed),
            value = settings.airMouseSpeed,
            onChange = { save(settings.copy(airMouseSpeed = it)) }
        )

        SectionLabel(stringResource(R.string.volume_section))
        SwitchRow(
            label = stringResource(R.string.volume_map),
            checked = settings.volumeButtonsMapToDevice,
            onChange = { save(settings.copy(volumeButtonsMapToDevice = it)) }
        )
    }

    if (showLayout) {
        val layouts = listOf("U.S.", "U.K.", "German", "French")
        AlertDialog(
            onDismissRequest = { showLayout = false },
            title = { Text(stringResource(R.string.layout_dialog)) },
            text = {
                Column {
                    layouts.forEach { l ->
                        TextButton(onClick = { save(settings.copy(layout = l)); showLayout = false }) {
                            Text(l, color = if (l == settings.layout) K.Orange else K.TextPrimary)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLayout = false }) { Text(stringResource(R.string.close)) } }
        )
    }
}

@Composable
private fun SliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = K.TextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(String.format("%.1f×", value), color = K.TextSecondary, fontSize = 15.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0.5f..3f
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = K.TextPrimary, fontSize = 16.sp, modifier = Modifier.weight(1f))
        KSwitch(checked = checked, onCheckedChange = onChange)
    }
}
