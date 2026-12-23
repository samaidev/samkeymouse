package com.keymote.remote.ui

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keymote.remote.R
import com.keymote.remote.model.DeviceType
import com.keymote.remote.model.Frames

/** 一条快捷键定义：Win/Linux 与 Mac 两套修饰键与按键。usage=0 表示纯修饰键（如 Win 键）。 */
private data class ShortcutDef(
    val title: String,
    val winSub: String,
    val macSub: String,
    val winMods: List<String>,
    val macMods: List<String>,
    val winUsage: Int,
    val macUsage: Int
)

private val SHORTCUTS = listOf(
    ShortcutDef("Copy", "Ctrl+C", "⌘C", listOf("ctrl"), listOf("cmd"), 6, 6),
    ShortcutDef("Paste", "Ctrl+V", "⌘V", listOf("ctrl"), listOf("cmd"), 25, 25),
    ShortcutDef("Cut", "Ctrl+X", "⌘X", listOf("ctrl"), listOf("cmd"), 27, 27),
    ShortcutDef("Undo", "Ctrl+Z", "⌘Z", listOf("ctrl"), listOf("cmd"), 29, 29),
    ShortcutDef("Redo", "Ctrl+Y", "⇧⌘Z", listOf("ctrl"), listOf("cmd", "shift"), 28, 29),
    ShortcutDef("Select all", "Ctrl+A", "⌘A", listOf("ctrl"), listOf("cmd"), 4, 4),
    ShortcutDef("Find", "Ctrl+F", "⌘F", listOf("ctrl"), listOf("cmd"), 9, 9),
    ShortcutDef("Save", "Ctrl+S", "⌘S", listOf("ctrl"), listOf("cmd"), 22, 22),
    ShortcutDef("New tab", "Ctrl+T", "⌘T", listOf("ctrl"), listOf("cmd"), 23, 23),
    ShortcutDef("Close", "Ctrl+W", "⌘W", listOf("ctrl"), listOf("cmd"), 26, 26),
    ShortcutDef("Switch app", "Alt+Tab", "⌘Tab", listOf("alt"), listOf("cmd"), 43, 43),
    ShortcutDef("Search", "Win", "⌘Space", listOf("meta"), listOf("cmd"), 0, 44),
    ShortcutDef("Lock", "Win+L", "⌃⌘Q", listOf("meta"), listOf("ctrl", "cmd"), 15, 20)
)

private val F_KEYS = (1..12).map { "F$it" to "f$it" }

@Composable
fun KeyboardScreen(vm: MainViewModel) {
    var text by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(setOf<String>()) }
    var locked by remember { mutableStateOf(setOf<String>()) }

    val isMac = vm.settings.deviceType == DeviceType.MAC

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

    fun sendShortcut(s: ShortcutDef) {
        val mods = if (isMac) s.macMods else s.winMods
        val usage = if (isMac) s.macUsage else s.winUsage
        vm.send(Frames.shortcut(mods, usage))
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

        // F1–F12 功能键行（横向可滚动）
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            F_KEYS.forEach { (label, code) ->
                FunctionKey(label, code, ::sendKey)
            }
        }

        Spacer(Modifier.height(14.dp))

        // 快捷键区
        Text(
            stringResource(if (isMac) R.string.shortcuts_mac else R.string.shortcuts_windows),
            color = K.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        SHORTCUTS.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { s -> ShortcutCard(s, isMac, Modifier.weight(1f)) { sendShortcut(s) } }
                repeat(3 - row.size) { Box(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(6.dp))

        // Type, then send：一次性批量发送
        BatchSendCard(vm)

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
private fun BatchSendCard(vm: MainViewModel) {
    var batch by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboard = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }

    KCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.send_section), color = K.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        TextField(
            value = batch,
            onValueChange = { batch = it },
            placeholder = {
                Text(stringResource(R.string.send_hint_text), color = K.TextSecondary)
            },
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            minLines = 3,
            maxLines = 5,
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.password_mode), color = K.TextSecondary, fontSize = 13.sp)
            KSwitch(secret) { secret = it }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(K.CardAlt)
                    .border(1.dp, K.Border, RoundedCornerShape(16.dp))
                    .clickable {
                        clipboard.primaryClip?.getItemAt(0)?.text?.let { batch = it.toString() }
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(stringResource(R.string.paste_clipboard), color = K.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(0.dp))
            Box(
                Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (batch.isBlank()) Brush.linearGradient(listOf(K.TrackEmpty, K.TrackEmpty)) else PurpleGradient)
                    .clickable(enabled = batch.isNotBlank()) {
                        vm.send(Frames.text(batch))
                        batch = ""
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    stringResource(R.string.send_text),
                    color = if (batch.isBlank()) K.TextSecondary else K.OnAccent,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FunctionKey(label: String, code: String, onKey: (String) -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(K.CardAlt)
            .border(1.dp, K.Border, RoundedCornerShape(14.dp))
            .clickable { onKey(code) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = K.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun ShortcutCard(s: ShortcutDef, isMac: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(K.CardAlt)
            .border(1.dp, K.Border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                s.title,
                color = K.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (isMac) s.macSub else s.winSub,
                color = K.TextSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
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
