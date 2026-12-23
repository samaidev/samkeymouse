package com.keymote.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keymote.remote.R
import com.keymote.remote.model.Frames

@Composable
fun KeyboardScreen(vm: MainViewModel) {
    var text by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(setOf<String>()) }
    var locked by remember { mutableStateOf(setOf<String>()) }

    fun toggleModifier(mod: String) {
        when {
            locked.contains(mod) -> { locked = locked - mod; active = active - mod }
            active.contains(mod) -> { active = active - mod; locked = locked + mod }
            else -> active = active + mod
        }
    }

    fun sendKey(code: String) {
        active.forEach { vm.send(Frames.modifier(it, locked.contains(it))) }
        vm.send(Frames.key(code, "down"))
        vm.send(Frames.key(code, "up"))
        active.forEach {
            if (!locked.contains(it)) vm.send(Frames.modifier(it, false))
        }
        active = active.filter { locked.contains(it) }.toSet()
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        KCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.live_typing), color = K.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.live_typing_desc),
                color = K.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp
            )
            Spacer(Modifier.height(12.dp))
            TextField(
                value = text,
                onValueChange = { new ->
                    if (new.length < text.length) {
                        vm.send(Frames.key("backspace", "click"))
                    } else if (new.length > text.length) {
                        vm.send(Frames.text(new.substring(text.length)))
                    }
                    text = new
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp)),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = K.TrackEmpty,
                    unfocusedContainerColor = K.TrackEmpty,
                    focusedTextColor = K.TextPrimary,
                    unfocusedTextColor = K.TextPrimary
                )
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.layout_line, vm.settings.layout),
                color = K.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
            )
        }

        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.modifiers_hint),
            color = K.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModifierKey("Ctrl", "ctrl", active, locked, Modifier.weight(1f)) { toggleModifier("ctrl") }
            ModifierKey("Opt", "opt", active, locked, Modifier.weight(1f)) { toggleModifier("opt") }
            ModifierKey("Shift", "shift", active, locked, Modifier.weight(1f)) { toggleModifier("shift") }
            ModifierKey("Cmd", "cmd", active, locked, Modifier.weight(1f)) { toggleModifier("cmd") }
        }

        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.keys_section), color = K.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))

        KeyRow(listOf("Esc" to "esc", "Tab" to "tab", "⌫" to "backspace", "Del" to "del", "Enter" to "enter"), ::sendKey)
        Spacer(Modifier.height(8.dp))
        KeyRow(listOf("Home" to "home", "PgUp" to "pgup", "" to "", "↑" to "up", "" to ""), ::sendKey)
        Spacer(Modifier.height(8.dp))
        KeyRow(listOf("End" to "end", "PgDn" to "pgdn", "←" to "left", "↓" to "down", "→" to "right"), ::sendKey)
    }
}

@Composable
private fun ModifierKey(
    label: String,
    mod: String,
    active: Set<String>,
    locked: Set<String>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val on = active.contains(mod) || locked.contains(mod)
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) PurpleGradient else Brush.linearGradient(listOf(K.CardAlt, K.CardAlt)))
            .border(1.dp, K.Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (on) K.OnAccent else K.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KeyRow(keys: List<Pair<String, String>>, onKey: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.forEach { (label, code) ->
            if (code.isEmpty()) {
                Box(Modifier.weight(1f))
            } else {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(K.CardAlt)
                        .border(1.dp, K.Border, RoundedCornerShape(16.dp))
                        .clickable { onKey(code) }
                        .padding(horizontal = 8.dp, vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = K.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
