package com.keymote.remote.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import com.keymote.remote.R
import com.keymote.remote.audio.MicStreamService
import com.keymote.remote.audio.MicStreamer
import com.keymote.remote.model.TransportKind

@Composable
fun MicScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val running by MicStreamer.running.collectAsState()
    val level by MicStreamer.level.collectAsState()
    val target = vm.lastTarget

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) startMic(vm, context) }

    val host = target?.address?.substringBefore(":")
    // 蓝牙 SPP 与 HID 都走不了麦；只有局域网可送音频
    val btOnly = target?.kind != TransportKind.WIFI

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        KCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.mic_title), color = K.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            when {
                target == null -> Text(
                    stringResource(R.string.mic_no_target),
                    color = K.TextSecondary, fontSize = 15.sp, lineHeight = 21.sp
                )
                btOnly -> Text(
                    stringResource(R.string.mic_bt_only),
                    color = K.TextSecondary, fontSize = 15.sp, lineHeight = 21.sp
                )
                running -> Text(
                    stringResource(R.string.mic_running, host ?: "-", MicStreamer.DEFAULT_PORT, MicStreamer.packetCount.get()),
                    color = K.Green, fontSize = 15.sp, lineHeight = 21.sp
                )
                else -> Text(
                    stringResource(R.string.mic_idle, host ?: "-"),
                    color = K.TextSecondary, fontSize = 15.sp, lineHeight = 21.sp
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        KCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.mic_level), color = K.TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { level },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = K.Purple2,
                trackColor = K.TrackEmpty
            )
        }

        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BigMicButton(
                running = running,
                enabled = target != null && !btOnly,
                onClick = {
                    if (running) {
                        MicStreamService.stop(context)
                    } else {
                        permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            )
        }

        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(R.string.mic_note),
            color = K.TextSecondary,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun BigMicButton(running: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(if (running) PurpleGradient else Brush.linearGradient(listOf(K.CardAlt, K.CardAlt)))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(if (running) "🎤" else "🎙", fontSize = 36.sp, color = if (running) K.OnAccent else K.TextSecondary)
    }
}

private fun startMic(vm: MainViewModel, context: Context) {
    val host = vm.lastTarget?.address?.substringBefore(":") ?: return
    MicStreamService.start(context, host, MicStreamer.DEFAULT_PORT)
}
