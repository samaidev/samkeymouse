package com.keymote.remote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keymote.remote.R
import com.keymote.remote.model.Frames
import kotlin.math.abs
import kotlin.math.hypot

/** 手指移动多少像素换算为滚轮一格（notch）。HID 滚轮单位是格，不能把屏幕像素 1:1 当格数，否则滚得飞快。 */
private const val SCROLL_PX_PER_NOTCH = 6f

@Composable
fun TouchpadScreen(vm: MainViewModel) {
    val s = vm.settings
    val density = LocalDensity.current
    // 双指按下后中心位移超过该阈值即判定为滚动手势，不再触发右键
    val twoFingerThreshold = with(density) { 10.dp.toPx() }
    // 双指点按时长上限：超过则视为长按/拖动，不触发右键
    val twoFingerTapMaxMs = 300L

    Column(Modifier.fillMaxSize()) {
        KCard(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.air_mouse), color = K.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(R.string.air_mouse_desc), color = K.TextSecondary, fontSize = 13.sp)
                }
                KSwitch(checked = s.airMouseEnabled) { v ->
                    vm.updateSettings { it.copy(airMouseEnabled = v) }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(K.Card)
                .border(1.dp, K.Border, RoundedCornerShape(24.dp))
        ) {
            DotGrid()

            // 指针区域：单指拖动移动指针；单指点按左键，双指静止轻点右键，双指滑动滚动（不移动指针）
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(s.pointerSpeed, s.scrollSpeed, s.invertScroll, twoFingerThreshold) {
                        awaitPointerEventScope {
                            val downIds = mutableSetOf<PointerId>()
                            var multi = false
                            var lastCenter: Offset? = null
                            var downCenter: Offset? = null
                            var lastSingle: Offset? = null
                            var downSingle: Offset? = null
                            // 单指已拖动过阈值：抬起时视为滑动指针，不再触发左键
                            var singleDragged = false
                            // 双指已转为滚动手势：抬起时不再触发右键
                            var scrollGesture = false
                            var downTime = 0L
                            // 滚动余数累积：不足一格的像素位移先存着，凑满一格再发出，避免小位移被截断丢失、手感断续
                            var scrollCarry = 0f
                            val dir = if (s.invertScroll) -1f else 1f
                            while (true) {
                                val ev = awaitPointerEvent()
                                ev.changes.forEach { c ->
                                    if (c.pressed) downIds.add(c.id) else downIds.remove(c.id)
                                }
                                when {
                                    downIds.size >= 2 -> {
                                        if (!multi) {
                                            multi = true
                                            downCenter = null
                                            lastSingle = null
                                            downSingle = null
                                            singleDragged = false
                                            scrollGesture = false
                                            downTime = System.currentTimeMillis()
                                        }
                                        val pts = downIds.mapNotNull { id ->
                                            ev.changes.firstOrNull { it.id == id }?.position
                                        }
                                        if (pts.size >= 2) {
                                            val center = Offset(
                                                pts.map { it.x }.average().toFloat(),
                                                pts.map { it.y }.average().toFloat()
                                            )
                                            val dc = downCenter
                                            if (dc == null) downCenter = center
                                            else if (hypot(center.x - dc.x, center.y - dc.y) > twoFingerThreshold)
                                                scrollGesture = true
                                            val last = lastCenter
                                            if (last != null) {
                                                scrollCarry += (center.y - last.y) * s.scrollSpeed * dir
                                                val notch = (scrollCarry / SCROLL_PX_PER_NOTCH).toInt()
                                                if (abs(notch) >= 1) {
                                                    vm.send(Frames.scroll(0f, notch.toFloat()))
                                                    scrollCarry -= notch * SCROLL_PX_PER_NOTCH
                                                }
                                            }
                                            lastCenter = center
                                        }
                                    }
                                    downIds.size == 1 -> {
                                        val single = ev.changes.firstOrNull { it.id == downIds.first() }?.position
                                        if (single != null) {
                                            if (downSingle == null) {
                                                downSingle = single
                                                singleDragged = false
                                            } else if (hypot(single.x - downSingle.x, single.y - downSingle.y) > twoFingerThreshold) {
                                                singleDragged = true
                                            }
                                            val last = lastSingle
                                            if (last != null) {
                                                val dx = (single.x - last.x) * s.pointerSpeed
                                                val dy = (single.y - last.y) * s.pointerSpeed
                                                if (abs(dx) >= 0.2f || abs(dy) >= 0.2f)
                                                    vm.send(Frames.pointer(dx, dy))
                                            }
                                            lastSingle = single
                                        }
                                    }
                                    else -> {
                                        if (multi) {
                                            // 仅当未转为滚动、且停留时间较短时判定为右键点按
                                            if (!scrollGesture &&
                                                System.currentTimeMillis() - downTime <= twoFingerTapMaxMs
                                            ) vm.send(Frames.click("right", "click"))
                                        } else if (!singleDragged) {
                                            // 单指未发生拖动，才视为左键点按
                                            vm.send(Frames.click("left", "click"))
                                        }
                                        multi = false
                                        lastCenter = null
                                        downCenter = null
                                        lastSingle = null
                                        downSingle = null
                                        singleDragged = false
                                        scrollGesture = false
                                        scrollCarry = 0f
                                    }
                                }
                            }
                        }
                    }
            )

            // 右侧滚动条：上下拖动滚动（加宽热区便于拇指摸到）
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .width(56.dp)
                    .fillMaxHeight()
                    .pointerInput(s.scrollSpeed, s.invertScroll) {
                        var barCarry = 0f
                        detectDragGestures(
                            onDrag = { change, drag ->
                                change.consume()
                                val dir = if (s.invertScroll) -1f else 1f
                                barCarry += drag.y * s.scrollSpeed * dir
                                val notch = (barCarry / SCROLL_PX_PER_NOTCH).toInt()
                                if (abs(notch) >= 1) {
                                    vm.send(Frames.scroll(0f, notch.toFloat()))
                                    barCarry -= notch * SCROLL_PX_PER_NOTCH
                                }
                            }
                        )
                    }
            ) {
                // 轨道浅线
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .width(1.dp)
                        .fillMaxHeight(0.86f)
                        .background(K.Border)
                )
                // 可拖动滑块
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .width(10.dp)
                        .fillMaxHeight(0.55f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(K.TextSecondary)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
        ) {
            PadButton(stringResource(R.string.left), Modifier.weight(1f)) { vm.send(Frames.click("left", "click")) }
            PadButton(stringResource(R.string.middle), Modifier.weight(1f)) { vm.send(Frames.click("middle", "click")) }
            PadButton(stringResource(R.string.right), Modifier.weight(1f)) { vm.send(Frames.click("right", "click")) }
        }
    }
}

@Composable
private fun PadButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(K.CardAlt)
            .border(1.dp, K.Border, RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = K.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DotGrid() {
    Canvas(Modifier.fillMaxSize()) {
        val gap = 42.dp.toPx()
        var y = gap / 2
        while (y < size.height) {
            var x = gap / 2
            while (x < size.width) {
                drawCircle(color = K.Border, radius = 2.5.dp.toPx(), center = Offset(x, y))
                x += gap
            }
            y += gap
        }
    }
}
