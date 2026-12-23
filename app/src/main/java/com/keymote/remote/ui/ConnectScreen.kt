package com.keymote.remote.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keymote.remote.R
import com.keymote.remote.model.ConnState
import com.keymote.remote.model.DeviceTarget
import com.keymote.remote.model.TransportKind
import com.keymote.remote.transport.BtHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConnectScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val conn by vm.conn.collectAsState()

    var showAdd by remember { mutableStateOf(false) }
    var showWifi by remember { mutableStateOf(false) }
    var showBt by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }

    val btPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    else arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) showBt = true
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        KCard(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.not_connected),
                color = K.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            val fallback = stringResource(R.string.device_default)
            Text(
                stringResource(R.string.connect_desc, vm.paired.firstOrNull()?.name ?: fallback),
                color = K.TextSecondary,
                fontSize = 15.sp
            )
        }

        Spacer(Modifier.height(12.dp))
        PrimaryOrangeButton(
            stringResource(R.string.connect_new),
            modifier = Modifier.fillMaxWidth(),
            onClick = { showAdd = true }
        )

        SectionLabel(stringResource(R.string.paired_section))
        vm.paired.forEach { device ->
            val isCurrent = conn is ConnState.Connected &&
                    (conn as ConnState.Connected).deviceName == device.name
            PairedRow(
                device = device,
                current = isCurrent,
                onConnect = { vm.connect(device) },
                onForget = { vm.forgetDevice(device.address) }
            )
            Spacer(Modifier.height(8.dp))
        }

        Expandable(stringResource(R.string.other_paired, vm.paired.size)) {
            Text(
                stringResource(R.string.other_paired_desc),
                color = K.TextSecondary,
                fontSize = 14.sp
            )
        }
        Expandable(stringResource(R.string.tv_missing)) {
            Text(
                stringResource(R.string.tv_missing_desc),
                color = K.TextSecondary,
                fontSize = 14.sp
            )
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(stringResource(R.string.add_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = { showAdd = false; showWifi = true }) {
                        Text(stringResource(R.string.add_wifi))
                    }
                    TextButton(onClick = {
                        showAdd = false
                        permLauncher.launch(btPermissions)
                    }) {
                        Text(stringResource(R.string.add_bt))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAdd = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showWifi) {
        AlertDialog(
            onDismissRequest = { showWifi = false },
            title = { Text(stringResource(R.string.wifi_title)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text(stringResource(R.string.wifi_hint)) },
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.wifi_desc),
                        color = K.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val a = address.trim()
                    if (a.isNotEmpty()) {
                        val target = DeviceTarget(
                            name = a.substringBefore(":"),
                            address = a,
                            kind = TransportKind.WIFI
                        )
                        vm.connect(target)
                    }
                    showWifi = false
                    address = ""
                }) { Text(stringResource(R.string.connect)) }
            },
            dismissButton = { TextButton(onClick = { showWifi = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    if (showBt) {
        val bonded = BtHelper.bondedDevices(context)
        AlertDialog(
            onDismissRequest = { showBt = false },
            title = { Text(stringResource(R.string.bt_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (bonded.isEmpty()) {
                        Text(stringResource(R.string.bt_empty), color = K.TextSecondary)
                    }
                    bonded.forEach { d ->
                        TextButton(onClick = { vm.connect(d); showBt = false }) {
                            Column {
                                Text(d.name, color = K.TextPrimary)
                                Text(d.address, color = K.TextSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBt = false }) { Text(stringResource(R.string.close)) } }
        )
    }
}

@Composable
private fun PairedRow(
    device: DeviceTarget,
    current: Boolean,
    onConnect: () -> Unit,
    onForget: () -> Unit
) {
    val kindText = stringResource(
        if (device.kind == TransportKind.BT) R.string.device_kind_bt else R.string.device_kind_pc
    )
    val statusText = stringResource(R.string.device_status_works)
    val timeText = if (device.lastUsed == 0L)
        stringResource(R.string.never_used) else formatTime(device.lastUsed)
    KCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(device.name, color = K.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "$kindText · $statusText · $timeText",
                    color = K.Green,
                    fontSize = 13.sp
                )
            }
            PurplePill(
                if (current) stringResource(R.string.connected) else stringResource(R.string.connect),
                selected = current,
                onClick = onConnect
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onForget) { Text(stringResource(R.string.forget), color = K.TextSecondary) }
        }
    }
}

@Composable
private fun Expandable(title: String, content: @Composable () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.padding(vertical = 6.dp)) {
        TextButton(onClick = { expanded = !expanded }) {
            Text(title, color = K.TextSecondary, fontSize = 15.sp)
        }
        if (expanded) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) { content() }
        }
    }
}

private fun formatTime(ts: Long): String {
    return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ts))
}
