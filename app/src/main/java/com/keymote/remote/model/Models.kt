package com.keymote.remote.model

import org.json.JSONObject

/** 连接状态 */
sealed class ConnState {
    object Disconnected : ConnState()
    object Connecting : ConnState()
    data class Connected(val deviceName: String) : ConnState()
}

/** 传输通道类型 */
enum class TransportKind { WIFI, BT }

/** 可配对设备 */
data class DeviceTarget(
    val name: String,
    val address: String,           // WIFI: ip:port ; BT: MAC 地址
    val kind: TransportKind,
    val lastUsed: Long = 0L
)

/** 连接的设备类型（影响修饰键映射与标签） */
enum class DeviceType { MAC, WINDOWS_LINUX }

/** App 设置（本地持久化） */
data class AppSettings(
    val deviceType: DeviceType = DeviceType.WINDOWS_LINUX,
    val layout: String = "U.S.",
    val pointerSpeed: Float = 1.6f,
    val scrollSpeed: Float = 1.0f,
    val invertScroll: Boolean = false,
    val airMouseSpeed: Float = 1.0f,
    val airMouseEnabled: Boolean = false,
    val volumeButtonsMapToDevice: Boolean = true
)

/** 输入帧构造工具：统一输出 JSON，一行一帧发给对端服务 */
object Frames {
    fun pointer(dx: Float, dy: Float) = JSONObject().apply {
        put("type", "pointer"); put("dx", dx); put("dy", dy)
    }

    fun scroll(dx: Float, dy: Float) = JSONObject().apply {
        put("type", "scroll"); put("dx", dx); put("dy", dy)
    }

    fun click(button: String, action: String) = JSONObject().apply {
        put("type", "click"); put("button", button); put("action", action)
    }

    fun key(code: String, action: String) = JSONObject().apply {
        put("type", "key"); put("code", code); put("action", action)
    }

    fun modifier(mod: String, locked: Boolean) = JSONObject().apply {
        put("type", "modifier"); put("mod", mod); put("locked", locked)
    }

    fun text(text: String) = JSONObject().apply {
        put("type", "text"); put("text", text)
    }

    fun media(key: String) = JSONObject().apply {
        put("type", "media"); put("key", key)
    }

    fun airMouse(x: Float, y: Float) = JSONObject().apply {
        put("type", "air"); put("x", x); put("y", y)
    }

    fun hello() = JSONObject().apply {
        put("type", "hello"); put("device", "samkeymouse")
    }
}
