package com.keymote.remote.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.compose.runtime.DisposableEffect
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
import com.keymote.remote.transport.toTarget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConnectScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val conn by vm.conn.collectAsState()
    val hidState by vm.hidState.collectAsState()
    val hidRunning = hidState != ConnState.Disconnected

    var showAdd by remember { mutableStateOf(false) }
    var showWifi by remember { mutableStateOf(false) }
    var showBt by remember { mutableStateOf(false) }
    var showHid by remember { mutableStateOf(false) }
    var address by remember { mutableStateOf("") }

    // 蓝牙周边扫描结果与配对状态
    var discovered by remember { mutableStateOf<List<DeviceTarget>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var pairingAddr by remember { mutableStateOf<String?>(null) }

    // 授权后要打开的蓝牙入口：bt（SPP）或 hid（HID 键鼠）
    var pendingBt by remember { mutableStateOf("bt") }

    val btPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        arrayOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE
        )
    else arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.BLUETOOTH_ADMIN)

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            if (pendingBt == "hid") showHid = true else showBt = true
        }
    }

    // 请求系统把本机置为可被其他蓝牙设备发现（120 秒）；否则对端 inquiry 扫描不到本机
    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* 用户确认后由系统进入可发现模式，结果不阻塞 HID 注册 */ }

    fun requestDiscoverable() {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
        }
        discoverableLauncher.launch(intent)
    }

    // 注册蓝牙发现/配对广播；对话框打开时启动周边扫描
    DisposableEffect(showBt, showHid) {
        val ctx = context
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: android.content.Intent) {
                when (intent.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val dev = intent.getParcelableExtra(
                            BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java
                        ) ?: return
                        val isBonded = BtHelper.adapter(ctx)?.bondedDevices
                            ?.any { it.address == dev.address } == true
                        if (!isBonded) {
                            val t = dev.toTarget(ctx)
                            discovered = discovered.filterNot { it.address == t.address } + t
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> scanning = false
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        val dev = intent.getParcelableExtra(
                            BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java
                        ) ?: return
                        val state = intent.getIntExtra(
                            BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE
                        )
                        when (state) {
                            BluetoothDevice.BOND_BONDED -> {
                                pairingAddr = null
                                discovered = discovered.filterNot { it.address == dev.address }
                            }
                            BluetoothDevice.BOND_NONE -> pairingAddr = null
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ctx.registerReceiver(receiver, filter)
        if (showBt || showHid) {
            discovered = emptyList()
            pairingAddr = null
            scanning = true
            BtHelper.startDiscovery(ctx)
        }
        onDispose {
            BtHelper.cancelDiscovery(ctx)
            ctx.unregisterReceiver(receiver)
            scanning = false
        }
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        HidServiceCard(
            hidState = hidState,
            onStart = { requestDiscoverable(); vm.startHid() },
            onStop = { vm.stopHid() }
        )

        Spacer(Modifier.height(12.dp))
        KCard(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.not_connected),
                color = K.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.connect_hint),
                color = K.TextSecondary,
                fontSize = 15.sp,
                lineHeight = 21.sp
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
                connectEnabled = device.kind != TransportKind.HID || hidRunning,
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
                        pendingBt = "bt"
                        permLauncher.launch(btPermissions)
                    }) {
                        Text(stringResource(R.string.add_bt))
                    }
                    TextButton(onClick = {
                        showAdd = false
                        pendingBt = "hid"
                        permLauncher.launch(btPermissions)
                    }) {
                        Text(stringResource(R.string.add_hid))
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (bonded.isNotEmpty()) {
                        Text(
                            stringResource(R.string.bt_paired_group),
                            color = K.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                        )
                        bonded.forEach { d ->
                            BtEntry(d.name, d.address, stringResource(R.string.connect)) {
                                vm.connect(d); showBt = false
                            }
                        }
                    } else {
                        Text(stringResource(R.string.bt_empty), color = K.TextSecondary, fontSize = 13.sp)
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.bt_nearby_group),
                        color = K.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                    )
                    if (scanning) {
                        Text(stringResource(R.string.bt_scanning), color = K.TextSecondary, fontSize = 13.sp)
                    }
                    if (discovered.isEmpty() && !scanning) {
                        Text(stringResource(R.string.bt_nearby_empty), color = K.TextSecondary, fontSize = 13.sp)
                    }
                    discovered.forEach { d ->
                        val isPairing = pairingAddr == d.address
                        BtEntry(
                            d.name, d.address,
                            if (isPairing) stringResource(R.string.bt_pairing) else stringResource(R.string.bt_tap_pair)
                        ) {
                            val dev = BtHelper.adapter(context)?.getRemoteDevice(d.address)
                            if (dev != null) {
                                pairingAddr = d.address
                                BtHelper.createBond(dev)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBt = false }) { Text(stringResource(R.string.close)) } }
        )
    }

    if (showHid) {
        val bonded = BtHelper.bondedDevices(context)
        AlertDialog(
            onDismissRequest = { showHid = false },
            title = { Text(stringResource(R.string.hid_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.hid_desc),
                        color = K.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    if (bonded.isNotEmpty()) {
                        Text(
                            stringResource(R.string.bt_paired_group),
                            color = K.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                        )
                        bonded.forEach { d ->
                            BtEntry(
                                d.name, d.address, stringResource(R.string.connect),
                                enabled = hidRunning
                            ) {
                                vm.connect(d.copy(kind = TransportKind.HID))
                                showHid = false
                            }
                        }
                    } else {
                        Text(stringResource(R.string.bt_empty), color = K.TextSecondary, fontSize = 13.sp)
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.bt_nearby_group),
                        color = K.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                    )
                    if (scanning) {
                        Text(stringResource(R.string.bt_scanning), color = K.TextSecondary, fontSize = 13.sp)
                    }
                    if (discovered.isEmpty() && !scanning) {
                        Text(stringResource(R.string.bt_nearby_empty), color = K.TextSecondary, fontSize = 13.sp)
                    }
                    discovered.forEach { d ->
                        val isPairing = pairingAddr == d.address
                        BtEntry(
                            d.name, d.address,
                            if (isPairing) stringResource(R.string.bt_pairing) else stringResource(R.string.bt_tap_pair)
                        ) {
                            val dev = BtHelper.adapter(context)?.getRemoteDevice(d.address)
                            if (dev != null) {
                                pairingAddr = d.address
                                BtHelper.createBond(dev)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHid = false }) { Text(stringResource(R.string.close)) } }
        )
    }
}

@Composable
private fun HidServiceCard(
    hidState: ConnState,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val starting = hidState == ConnState.Connecting
    val running = hidState == ConnState.HidReady || hidState is ConnState.Connected
    KCard(Modifier.fillMaxWidth()) {
        val title = when {
            starting -> stringResource(R.string.hid_starting_title)
            running -> stringResource(R.string.hid_ready_title)
            else -> stringResource(R.string.hid_stopped_title)
        }
        Text(title, color = K.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            if (running) stringResource(R.string.hid_ready_desc)
            else stringResource(R.string.hid_stopped_desc),
            color = K.TextSecondary,
            fontSize = 15.sp,
            lineHeight = 21.sp
        )
        Spacer(Modifier.height(14.dp))
        PrimaryOrangeButton(
            if (running || starting) stringResource(R.string.hid_stop)
            else stringResource(R.string.hid_start),
            modifier = Modifier.fillMaxWidth(),
            enabled = !starting,
            onClick = { if (running || starting) onStop() else onStart() }
        )
    }
}

@Composable
private fun BtEntry(
    name: String,
    address: String,
    action: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, color = K.TextPrimary, fontSize = 15.sp)
            Text(address, color = K.TextSecondary, fontSize = 12.sp)
        }
        TextButton(enabled = enabled, onClick = onClick) {
            Text(action, color = if (enabled) K.Orange else K.TextSecondary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PairedRow(
    device: DeviceTarget,
    current: Boolean,
    connectEnabled: Boolean = true,
    onConnect: () -> Unit,
    onForget: () -> Unit
) {
    val kindText = stringResource(
        when (device.kind) {
            TransportKind.BT -> R.string.device_kind_bt
            TransportKind.HID -> R.string.device_kind_hid
            TransportKind.WIFI -> R.string.device_kind_pc
        }
    )
    val timeText = if (device.lastUsed == 0L)
        stringResource(R.string.never_used) else formatTime(device.lastUsed)
    // 蓝牙/HID 条目：标题=设备名，副标题=MAC；局域网条目：标题=类型标签+主机，副标题=ip:端口
    val title = if (device.kind == TransportKind.WIFI) "$kindText · ${device.name}" else device.name
    KCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = K.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "${device.address} · $timeText",
                    color = K.TextSecondary,
                    fontSize = 13.sp
                )
            }
            PurplePill(
                if (current) stringResource(R.string.connected) else stringResource(R.string.connect),
                selected = current,
                enabled = connectEnabled,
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
