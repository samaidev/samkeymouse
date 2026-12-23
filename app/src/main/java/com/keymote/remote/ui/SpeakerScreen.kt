package com.keymote.remote.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keymote.remote.R
import com.keymote.remote.audio.AudioReceiver
import com.keymote.remote.audio.AudioReceiverService

@Composable
fun SpeakerScreen() {
    val context = LocalContext.current
    val running by AudioReceiver.running.collectAsState()

    var volume by remember { mutableStateOf(AudioReceiver.volume) }
    var muted by remember { mutableStateOf(AudioReceiver.muted) }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        KCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.speaker_title), color = K.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            if (running) {
                Text(
                    stringResource(R.string.speaker_running, AudioReceiver.DEFAULT_PORT, AudioReceiver.packetCount.get()),
                    color = K.Green, fontSize = 15.sp, lineHeight = 21.sp
                )
            } else {
                Text(
                    stringResource(R.string.speaker_idle, AudioReceiver.DEFAULT_PORT),
                    color = K.TextSecondary, fontSize = 15.sp, lineHeight = 21.sp
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        KCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.volume), color = K.TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Slider(
                value = volume,
                onValueChange = {
                    volume = it
                    AudioReceiver.setVolume(it)
                },
                enabled = !muted
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                KSwitch(checked = muted, onCheckedChange = {
                    muted = it
                    AudioReceiver.setMute(it)
                })
                Spacer(Modifier.size(10.dp))
                Text(stringResource(R.string.mute), color = K.TextSecondary, fontSize = 14.sp)
            }
        }

        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(if (running) PurpleGradient else Brush.linearGradient(listOf(K.CardAlt, K.CardAlt)))
                    .clickable {
                        if (running) stopSpeaker(context) else startSpeaker(context)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(if (running) "⏹" else "▶", fontSize = 32.sp, color = if (running) K.OnAccent else K.TextPrimary)
            }
        }

        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(R.string.speaker_note),
            color = K.TextSecondary,
            fontSize = 13.sp
        )
    }
}

private fun startSpeaker(context: Context) = AudioReceiverService.start(context)
private fun stopSpeaker(context: Context) = AudioReceiverService.stop(context)
