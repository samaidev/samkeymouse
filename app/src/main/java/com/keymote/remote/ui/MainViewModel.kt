package com.keymote.remote.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.keymote.remote.model.AppSettings
import com.keymote.remote.model.ConnState
import com.keymote.remote.model.DeviceTarget
import com.keymote.remote.model.Frames
import com.keymote.remote.model.TransportKind
import com.keymote.remote.transport.BluetoothSppTransport
import com.keymote.remote.transport.DeviceStore
import com.keymote.remote.transport.HidController
import com.keymote.remote.transport.HidService
import com.keymote.remote.transport.Transport
import com.keymote.remote.transport.WifiTcpTransport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val store = DeviceStore(app)

    private val _conn = MutableStateFlow<ConnState>(ConnState.Disconnected)
    val conn: StateFlow<ConnState> = _conn

    /** HID 服务状态：本机作为键鼠对外是否已启动/就绪/已连接 */
    private val _hidState = MutableStateFlow<ConnState>(ConnState.Disconnected)
    val hidState: StateFlow<ConnState> = _hidState

    var settings by mutableStateOf(store.loadSettings())
        private set

    var paired by mutableStateOf(store.loadPaired())
        private set

    /** 最近一次连接的设备（麦克风/音箱等局域网功能取目标地址用） */
    var lastTarget by mutableStateOf<DeviceTarget?>(null)
        private set

    private var transport: Transport? = null
    private var hidController: HidController? = null

    /** 用户手动断开后，抑制本次回落待连态时的自动重连；主动连接或重启服务后恢复。 */
    private var suppressAutoReconnect = false

    fun connect(target: DeviceTarget) {
        suppressAutoReconnect = false
        if (target.kind == TransportKind.HID) {
            connectHid(target)
            return
        }
        disconnect()
        transport = when (target.kind) {
            TransportKind.WIFI -> WifiTcpTransport()
            TransportKind.BT -> BluetoothSppTransport(getApplication())
            TransportKind.HID -> throw IllegalStateException("HID uses connectHid")
        }
        // hello 必须在通道就绪（Connected 回调）后再发；建连是异步的，过早调用时 writer 仍为 null
        var helloSent = false
        transport?.connect(target) { state ->
            viewModelScope.launch {
                _conn.value = state
                if (state is ConnState.Connected && !helloSent) {
                    helloSent = true
                    send(Frames.hello())
                }
            }
        }
        store.upsertPaired(target.copy(lastUsed = System.currentTimeMillis()))
        paired = store.loadPaired()
        lastTarget = target
    }

    /** 启动 HID 服务：本机对外呈现为标准蓝牙键鼠，可被对端 Host 发现。 */
    fun startHid() {
        val ctx = getApplication<Application>()
        if (hidController == null) hidController = HidController(ctx)
        HidService.start(ctx)
        hidController?.start { state ->
            viewModelScope.launch {
                _hidState.value = state
                // 对端 Host 主动回连时回填目标，保证后续 send 能路由到 HID 通道
                if (state is ConnState.Connected) {
                    hidController?.currentTarget()?.let { lastTarget = it }
                }
                // 服务就绪后，按自动重连开关回连最近一次 HID 配对设备，开箱即用；
                // 用户手动断开后的回落待连态不自动重连。
                if (state == ConnState.HidReady && settings.autoReconnect && !suppressAutoReconnect) {
                    paired.firstOrNull { it.kind == TransportKind.HID }?.let { connectHid(it) }
                }
            }
        }
    }

    /** 幂等入口：App 启动时自动拉起键鼠服务，已在运行则不重复启动。 */
    fun ensureHidStarted() {
        if (hidController == null) startHid()
    }

    /** 停止 HID 服务并注销键鼠。 */
    fun stopHid() {
        hidController?.stop()
        hidController = null
        HidService.stop(getApplication())
        suppressAutoReconnect = false
        _hidState.value = ConnState.Disconnected
    }

    /** 连接到已配对的 HID Host（需先 startHid 完成注册）。 */
    private fun connectHid(target: DeviceTarget) {
        suppressAutoReconnect = false
        hidController?.connectDevice(target)
        store.upsertPaired(target.copy(lastUsed = System.currentTimeMillis()))
        paired = store.loadPaired()
        lastTarget = target
    }

    fun disconnect() {
        transport?.disconnect()
        transport = null
        _conn.value = ConnState.Disconnected
    }

    /** 断开当前已连接设备（HID 或局域网/SPP），但不停止 HID 键鼠服务。 */
    fun disconnectCurrent() {
        if (lastTarget?.kind == TransportKind.HID) {
            suppressAutoReconnect = true
            hidController?.disconnectDevice()
            lastTarget = null
        } else {
            disconnect()
        }
    }

    fun send(frame: JSONObject) {
        val c = hidController
        val useHid = c != null && (c.isHidConnected() || lastTarget?.kind == TransportKind.HID)
        if (useHid) c?.send(frame.toString())
        else transport?.send(frame.toString())
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settings = transform(settings)
        store.saveSettings(settings)
    }

    fun forgetDevice(address: String) {
        store.removePaired(address)
        paired = store.loadPaired()
    }

    /** 指定地址的设备是否为当前已连接设备（局域网/SPP 或 HID 任一条通道连上）。 */
    fun isCurrent(address: String): Boolean {
        val t = lastTarget ?: return false
        if (t.address != address) return false
        return _conn.value is ConnState.Connected || _hidState.value is ConnState.Connected
    }
}
