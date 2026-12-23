package com.keymote.remote.transport

import com.keymote.remote.model.ConnState
import com.keymote.remote.model.DeviceTarget

/**
 * 传输通道抽象。
 * 现有实现：局域网 TCP（主用）、蓝牙 SPP/RFCOMM（备用）。
 * 帧格式：UTF-8 JSON，一行一帧，换行分隔。
 */
interface Transport {
    fun connect(target: DeviceTarget, onState: (ConnState) -> Unit)
    fun send(json: String)
    fun disconnect()
}
