package com.keymote.remote.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.keymote.remote.R
import com.keymote.remote.model.ConnState
import com.keymote.remote.transport.DeviceStore
import com.keymote.remote.transport.LocaleHelper

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(base: Context) {
        val lang = DeviceStore(base).loadSettings().language
        super.attachBaseContext(LocaleHelper.wrap(base, lang))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val vm: MainViewModel = viewModel()
                MainScreen(vm, onOpenSettings = {
                    startActivity(Intent(this, SettingsActivity::class.java))
                })
            }
        }
    }

    // 切语言后返回本页时，Resources 仍缓存旧语言；这里比对持久化选择，不一致则重建刷新
    override fun onResume() {
        super.onResume()
        val stored = DeviceStore(this).loadSettings().language
        if (!LocaleHelper.matches(this, stored)) recreate()
    }
}

enum class Tab(val labelRes: Int, val glyph: String) {
    Connect(R.string.tab_connect, "⇄"),
    Touchpad(R.string.tab_touchpad, "▭"),
    Keyboard(R.string.tab_keyboard, "⌨"),
    Media(R.string.tab_media, "♪"),
    Speaker(R.string.tab_speaker, "🔊"),
    Mic(R.string.tab_mic, "🎤")
}

@Composable
fun MainScreen(vm: MainViewModel, onOpenSettings: () -> Unit) {
    val conn by vm.conn.collectAsState()
    val hidState by vm.hidState.collectAsState()
    var tab by remember { mutableStateOf(Tab.Connect) }

    // 合并两条通道的连接状态：HID 已连上优先，其次局域网/SPP；就绪待连单独保留
    val effective: ConnState = when {
        hidState is ConnState.Connected -> hidState
        conn is ConnState.Connected -> conn
        hidState is ConnState.HidReady -> ConnState.HidReady
        else -> ConnState.Disconnected
    }

    // 启动时一次性申请蓝牙与麦克风运行时权限；被拒后进入对应功能页仍会再次按需申请
    val permissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.RECORD_AUDIO
            )
        else arrayOf(Manifest.permission.RECORD_AUDIO)
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* 结果由各功能页按需再校验 */ }
    LaunchedEffect(Unit) { permLauncher.launch(permissions) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(K.BgTop, K.BgBottom)))
            .padding(horizontal = 20.dp)
    ) {
        TopBar(effective, onOpenSettings)

        if (conn is ConnState.Disconnected && hidState is ConnState.Disconnected && tab != Tab.Connect) {
            ConnectBanner(onConnect = { tab = Tab.Connect })
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                Tab.Connect -> ConnectScreen(vm)
                Tab.Touchpad -> TouchpadScreen(vm)
                Tab.Keyboard -> KeyboardScreen(vm)
                Tab.Media -> MediaScreen(vm)
                Tab.Speaker -> SpeakerScreen()
                Tab.Mic -> MicScreen(vm)
            }
        }

        BottomBar(tab) { tab = it }
        Spacer(Modifier.size(12.dp))
    }
}

@Composable
private fun TopBar(conn: ConnState, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.app_name),
            color = K.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
        )
        StatusPill(conn)
        Spacer(Modifier.size(12.dp))
        SettingsButton(onOpenSettings)
    }
}

@Composable
private fun SettingsButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "⚙",
            fontSize = 24.sp,
            color = K.Orange,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ConnectBanner(onConnect: () -> Unit) {
    KCard(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.banner_hint),
                color = K.TextPrimary,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )
            PrimaryOrangeButton(stringResource(R.string.connect), onClick = onConnect)
        }
    }
}

@Composable
private fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(K.Card)
            .padding(8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Tab.entries.forEach { t ->
            val selected = t == current
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) PurpleGradient else Brush.linearGradient(listOf(K.Card, K.Card)))
                    .clickable { onSelect(t) }
                    .padding(horizontal = 4.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    t.glyph,
                    fontSize = 18.sp,
                    color = if (selected) K.OnAccent else K.TextSecondary
                )
                Text(
                    stringResource(t.labelRes),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selected) K.OnAccent else K.TextSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
