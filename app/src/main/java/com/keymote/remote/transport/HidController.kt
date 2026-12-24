package com.keymote.remote.transport

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.keymote.remote.model.ConnState
import com.keymote.remote.model.DeviceTarget
import com.keymote.remote.model.TransportKind
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * 常驻 HID Device 控制器：本机作为标准蓝牙键盘/鼠标对外暴露。
 *
 * 生命周期对齐原版 Keymote：
 *  1. start()：getProfileProxy(19) → registerApp(SDP + descriptor)，此后本机在蓝牙 SDP 中呈现为键鼠，可被对端 Host 发现。
 *  2. connectDevice(target)：向已配对的 Host 发起 HID 连接。
 *  3. send(json)：把上层帧翻译成键盘/鼠标/Consumer 三种 report。
 *  4. stop()：断开连接并注销 HID 服务。
 */
class HidController(private val context: Context) {

    companion object {
        private const val TAG = "HidController"
        private const val HID_DEVICE_PROFILE = 19

        private const val REPORT_KEYBOARD = 1
        private const val REPORT_MOUSE = 2
        private const val REPORT_CONSUMER = 3

        private const val BTN_LEFT = 0x01
        private const val BTN_RIGHT = 0x02
        private const val BTN_MIDDLE = 0x04
    }

    private var adapter: BluetoothAdapter? = null
    private var hid: BluetoothHidDevice? = null
    private var remote: BluetoothDevice? = null
    private var targetName: String = ""

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExec = Executors.newSingleThreadExecutor()
    private val profileExec = Executors.newSingleThreadExecutor()

    private var mouseButtons: Int = 0
    private var modMask: Int = 0

    @Volatile
    var started: Boolean = false
        private set

    private var stateCb: ((ConnState) -> Unit)? = null

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != HID_DEVICE_PROFILE) return
            hid = proxy as? BluetoothHidDevice
            Log.i(TAG, "HID profile connected")
            registerApp()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != HID_DEVICE_PROFILE) return
            Log.i(TAG, "HID profile disconnected")
            hid = null
            started = false
            postState(ConnState.Disconnected)
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(device: BluetoothDevice?, registered: Boolean) {
            Log.i(TAG, "app registered=$registered")
            if (registered) {
                started = true
                postState(ConnState.HidReady)
            } else {
                started = false
                postState(ConnState.Disconnected)
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            Log.i(TAG, "connection state=$state device=${device?.address}")
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    // 对端 Host 主动回连时，本机并未先调 connectDevice，这里必须从回调里
                    // 绑定对端设备，否则 remote 为空、report 无法上报。
                    device?.let {
                        remote = it
                        targetName = it.name ?: it.address
                    }
                    postState(ConnState.Connected(targetName.ifBlank { device?.address ?: "" }))
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    remote = null
                    targetName = ""
                    // 连接断开后 HID 服务仍在，回到就绪待连态
                    postState(if (started) ConnState.HidReady else ConnState.Disconnected)
                }
                else -> { /* 连接中/断开中，忽略 */ }
            }
        }

        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, size: Int) {
            val dev = device ?: return
            hid?.replyReport(dev, id, type, ByteArray(size))
        }
    }

    /** 启动 HID 服务：获取 profile 代理并注册 SDP，使本机对外可见为键鼠。 */
    fun start(onState: (ConnState) -> Unit) {
        stateCb = onState
        postState(ConnState.Connecting)

        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        adapter = mgr?.adapter ?: BluetoothAdapter.getDefaultAdapter()
        val ad = adapter
        if (ad == null || !ad.isEnabled) {
            Log.w(TAG, "bluetooth unavailable or disabled")
            postState(ConnState.Disconnected)
            return
        }

        profileExec.execute {
            try {
                ad.cancelDiscovery()
                // 关闭可能残留的旧代理，确保再次取代理会触发 onServiceConnected 回调
                try { adapter?.closeProfileProxy(HID_DEVICE_PROFILE, hid) } catch (_: Exception) {}
                hid = null
                val ok = ad.getProfileProxy(context, serviceListener, HID_DEVICE_PROFILE)
                if (!ok) {
                    Log.w(TAG, "getProfileProxy returned false")
                    postState(ConnState.Disconnected)
                }
            } catch (e: Exception) {
                Log.w(TAG, "getProfileProxy exception", e)
                postState(ConnState.Disconnected)
            }
        }
    }

    /** 向指定已配对 Host 发起 HID 连接。需先 start() 完成注册。 */
    fun connectDevice(target: DeviceTarget) {
        val device = try {
            adapter?.getRemoteDevice(target.address)
        } catch (e: Exception) {
            Log.w(TAG, "getRemoteDevice failed", e)
            null
        } ?: return
        remote = device
        targetName = target.name
        val deviceHid = hid ?: run {
            Log.w(TAG, "connectDevice before HID ready")
            return
        }
        ioExec.execute {
            try {
                deviceHid.connect(device)
            } catch (e: Exception) {
                Log.w(TAG, "connect failed", e)
            }
        }
    }

    /** 仅断开当前 HID 对端连接，保留 App 注册与 profile 就绪，服务回到待连态。 */
    fun disconnectDevice() {
        val dev = remote
        ioExec.execute {
            try { dev?.let { hid?.disconnect(it) } } catch (e: Exception) {
                Log.w(TAG, "disconnect failed", e)
            }
        }
        mainHandler.post {
            remote = null
            targetName = ""
            // 兜底：若对端未回 STATE_DISCONNECTED，本地也回落待连/断开态
            postState(if (started) ConnState.HidReady else ConnState.Disconnected)
        }
    }

    /** 当前已建立 HID 连接的对端；未连接返回 null。 */
    fun currentTarget(): DeviceTarget? {
        val dev = remote ?: return null
        return DeviceTarget(
            name = targetName.ifBlank { dev.address },
            address = dev.address,
            kind = TransportKind.HID
        )
    }

    /** HID 通道当前是否已连上对端。 */
    fun isHidConnected(): Boolean = remote != null && hid != null

    fun send(json: String) {
        ioExec.execute {
            try {
                val obj = JSONObject(json)
                when (obj.optString("type")) {
                    "pointer" -> sendPointer(obj.optDouble("dx", 0.0).toFloat(), obj.optDouble("dy", 0.0).toFloat())
                    "scroll" -> sendScroll(obj.optDouble("dx", 0.0).toFloat(), obj.optDouble("dy", 0.0).toFloat())
                    "click" -> sendClick(obj.optString("button"), obj.optString("action"))
                    "key" -> sendKey(obj.optString("code"), obj.optString("action"))
                    "modifier" -> applyModifier(obj.optString("mod"), obj.optBoolean("locked"))
                    "text" -> sendText(obj.optString("text"))
                    "media" -> sendConsumer(obj.optString("key"))
                    "air" -> sendPointer(obj.optDouble("x", 0.0).toFloat(), obj.optDouble("y", 0.0).toFloat())
                    "shortcut" -> sendShortcut(
                        obj.optJSONArray("mods")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList(),
                        obj.optInt("usage", 0)
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "send parse failed", e)
            }
        }
    }

    /** 停止 HID 服务：断开连接、注销 App、释放 profile 代理。 */
    fun stop() {
        ioExec.execute {
            try { remote?.let { hid?.disconnect(it) } } catch (_: Exception) {}
            try { hid?.unregisterApp() } catch (_: Exception) {}
            try { adapter?.closeProfileProxy(HID_DEVICE_PROFILE, hid) } catch (_: Exception) {}
            hid = null
            remote = null
            started = false
            mouseButtons = 0
            modMask = 0
        }
        mainHandler.post { stateCb?.invoke(ConnState.Disconnected) }
    }

    // ---- Report 组装 ----

    private fun sendPointer(dx: Float, dy: Float) =
        sendMouse(mouseButtons, clamp(dx), clamp(dy), 0, 0)

    private fun sendScroll(dx: Float, dy: Float) =
        sendMouse(mouseButtons, 0, 0, clamp(dy), clamp(dx))

    private fun sendClick(button: String, action: String) {
        val mask = when (button) {
            "right" -> BTN_RIGHT
            "middle" -> BTN_MIDDLE
            else -> BTN_LEFT
        }
        when (action) {
            "down" -> {
                mouseButtons = mouseButtons or mask
                sendMouse(mouseButtons, 0, 0, 0, 0)
            }
            "up" -> {
                mouseButtons = mouseButtons and mask.inv()
                sendMouse(mouseButtons, 0, 0, 0, 0)
            }
            else -> {
                mouseButtons = mouseButtons or mask
                sendMouse(mouseButtons, 0, 0, 0, 0)
                mouseButtons = mouseButtons and mask.inv()
                sendMouse(mouseButtons, 0, 0, 0, 0)
            }
        }
    }

    private fun applyModifier(name: String, locked: Boolean) {
        val bit = HidKeyMaps.modMask(name)
        if (bit == 0) return
        modMask = if (locked) modMask or bit else modMask and bit.inv()
    }

    private fun sendKey(code: String, action: String) {
        val usage = HidKeyMaps.FUNCTION_KEYS[code.lowercase()] ?: return
        when (action) {
            "down" -> sendKeyboard(modMask, intArrayOf(usage))
            "up" -> sendKeyboard(0, intArrayOf())
            else -> {
                sendKeyboard(modMask, intArrayOf(usage))
                sendKeyboard(0, intArrayOf())
            }
        }
    }

    private fun sendText(text: String) {
        for (c in text) {
            val (usage, charMod) = HidKeyMaps.usageForChar(c) ?: continue
            val combined = modMask or charMod
            sendKeyboard(combined, intArrayOf(usage))
            sendKeyboard(0, intArrayOf())
        }
    }

    private fun sendConsumer(key: String) {
        val usage = HidKeyMaps.CONSUMER_KEYS[key.lowercase()] ?: return
        writeReport(REPORT_CONSUMER, byteArrayOf((usage and 0xFF).toByte(), ((usage shr 8) and 0xFF).toByte()))
        try { Thread.sleep(10) } catch (_: InterruptedException) {}
        writeReport(REPORT_CONSUMER, byteArrayOf(0, 0))
    }

    /** 组合快捷键：修饰键 + 单个按键（usage=0 表示纯修饰键，如 Win 键）。 */
    private fun sendShortcut(mods: List<String>, usage: Int) {
        var mask = 0
        mods.forEach { mask = mask or HidKeyMaps.modMask(it) }
        if (usage > 0) {
            sendKeyboard(mask, intArrayOf(usage))
            sendKeyboard(0, intArrayOf())
        } else {
            sendKeyboard(mask, intArrayOf())
            sendKeyboard(0, intArrayOf())
        }
    }

    private fun sendKeyboard(mod: Int, usages: IntArray) {
        val data = ByteArray(8)
        data[0] = (mod and 0xFF).toByte()
        usages.take(6).forEachIndexed { i, u -> data[i + 2] = (u and 0xFF).toByte() }
        writeReport(REPORT_KEYBOARD, data)
    }

    private fun sendMouse(buttons: Int, dx: Int, dy: Int, wheel: Int, pan: Int) {
        val data = byteArrayOf(
            (buttons and 0x07).toByte(), dx.toByte(), dy.toByte(), wheel.toByte(), pan.toByte()
        )
        writeReport(REPORT_MOUSE, data)
    }

    private fun writeReport(id: Int, data: ByteArray) {
        val dev = remote ?: run { Log.w(TAG, "writeReport skipped: remote null"); return }
        val deviceHid = hid ?: run { Log.w(TAG, "writeReport skipped: hid null"); return }
        try {
            deviceHid.sendReport(dev, id, data)
        } catch (e: Exception) {
            Log.w(TAG, "sendReport failed", e)
        }
    }

    private fun registerApp() {
        val device = hid ?: return
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "samkeymouse",
            "Keyboard, mouse and touchpad",
            "samkeymouse",
            (-64).toByte(),
            HidDescriptor.BYTES
        )
        try {
            val ok = device.registerApp(sdp, null, null, ioExec, hidCallback)
            Log.i(TAG, "registerApp=$ok")
            if (!ok) postState(ConnState.Disconnected)
        } catch (e: Exception) {
            Log.w(TAG, "registerApp exception", e)
            postState(ConnState.Disconnected)
        }
    }

    private fun clamp(v: Float): Int = v.toInt().coerceIn(-127, 127)

    private fun postState(state: ConnState) {
        mainHandler.post { stateCb?.invoke(state) }
    }
}
