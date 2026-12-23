package com.keymote.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.keymote.remote.R
import com.keymote.remote.model.ConnState

/** Claude Code 日间模式：暖米白底 + 暖棕文字 + Claude 陶土橙强调 */
object K {
    val BgTop = Color(0xFFF7F5F0)
    val BgBottom = Color(0xFFF0ECE3)
    val Card = Color(0xFFFFFFFF)
    val CardAlt = Color(0xFFF2EEE6)
    val Border = Color(0xFFE4DCCE)
    val Purple = Color(0xFFD97757)      // Claude 品牌橙（字段名保留以减少改动）
    val Purple2 = Color(0xFFE08968)
    val Orange = Color(0xFFD97757)
    val Orange2 = Color(0xFFC65D3F)
    val TextPrimary = Color(0xFF2B2620)
    val TextSecondary = Color(0xFF7A6F60)
    val TrackEmpty = Color(0xFFEAE3D6)
    val Green = Color(0xFF4D7C5A)
    val Red = Color(0xFFB4553F)
    val OnAccent = Color(0xFFFFF7F2)    // 橙底上的暖白字
}

val PurpleGradient = Brush.linearGradient(listOf(K.Purple2, K.Purple))
val OrangeGradient = Brush.linearGradient(listOf(K.Orange, K.Orange2))

@Composable
fun KCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(K.Card)
            .border(1.dp, K.Border, RoundedCornerShape(24.dp))
            .padding(16.dp)
    ) { content() }
}

@Composable
fun SectionLabel(text: String) {
    Text(
        text = text,
        color = K.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
    )
}

@Composable
fun PrimaryOrangeButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (enabled) OrangeGradient else Brush.linearGradient(listOf(K.TrackEmpty, K.TrackEmpty)))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) K.OnAccent else K.TextSecondary,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp
        )
    }
}

@Composable
fun PurplePill(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) PurpleGradient else Brush.linearGradient(listOf(K.CardAlt, K.CardAlt)))
            .border(if (selected) 0.dp else 1.dp, K.Border, RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (selected) K.OnAccent else K.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusPill(state: ConnState) {
    val connected = state is ConnState.Connected
    val ready = state is ConnState.HidReady
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .background(K.Card)
            .border(1.dp, K.Border, RoundedCornerShape(30.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(end = 8.dp)
                .clip(RoundedCornerShape(50))
                .background(if (connected) K.Green else K.Orange)
                .padding(6.dp)
        )
        Text(
            text = when {
                connected -> (state as ConnState.Connected).deviceName
                ready -> stringResource(R.string.hid_ready_title)
                else -> stringResource(R.string.not_connected)
            },
            color = K.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun KSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = K.OnAccent,
            checkedTrackColor = K.Purple,
            uncheckedThumbColor = K.TextSecondary,
            uncheckedTrackColor = K.TrackEmpty
        )
    )
}
