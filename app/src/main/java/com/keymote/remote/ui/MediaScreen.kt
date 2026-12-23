package com.keymote.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keymote.remote.model.Frames

@Composable
fun MediaScreen(vm: MainViewModel) {
    var muted by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        KCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RoundButton("⏮", 84.dp) { vm.send(Frames.media("prev")) }
                RoundButton("⏯", 132.dp, accent = true) { vm.send(Frames.media("playpause")) }
                RoundButton("⏭", 84.dp) { vm.send(Frames.media("next")) }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 音量轮：上滑/点上半区加音量，下滑/点下半区减音量
        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(K.Card)
                    .border(1.dp, K.Border, CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDrag = { change, drag ->
                                change.consume()
                                if (drag.y < 0) vm.send(Frames.media("volup"))
                                else if (drag.y > 0) vm.send(Frames.media("voldown"))
                            }
                        )
                    }
            ) {
                Text("＋", Modifier.align(Alignment.TopCenter).clickable { vm.send(Frames.media("volup")) }, color = K.TextSecondary, fontSize = 22.sp)
                Text("－", Modifier.align(Alignment.BottomCenter).clickable { vm.send(Frames.media("voldown")) }, color = K.TextSecondary, fontSize = 22.sp)
            }
        }

        Spacer(Modifier.height(16.dp))

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            RoundButton(if (muted) "🔇" else "🔊", 76.dp) {
                muted = !muted
                vm.send(Frames.media("mute"))
            }
        }
    }
}

@Composable
private fun RoundButton(
    glyph: String,
    size: androidx.compose.ui.unit.Dp,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (accent) OrangeGradient else Brush.linearGradient(listOf(K.CardAlt, K.CardAlt)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(glyph, fontSize = if (accent) 40.sp else 28.sp, color = if (accent) K.OnAccent else K.TextPrimary)
    }
}
