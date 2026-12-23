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

    var settings by mutableStateOf(store.loadSettings())
        private set

    var paired by mutableStateOf(store.loadPaired())
        private set

    /** 最近一次连接的设备（麦克风/音箱等局域网功能取目标地址用） */
    var lastTarget by mutableStateOf<DeviceTarget?>(null)
        private set

    private var transport: Transport? = null

    fun connect(target: DeviceTarget) {
        disconnect()
        transport = when (target.kind) {
            TransportKind.WIFI -> WifiTcpTransport()
            TransportKind.BT -> BluetoothSppTransport(getApplication())
        }
        transport?.connect(target) { state ->
            viewModelScope.launch { _conn.value = state }
        }
        store.upsertPaired(target.copy(lastUsed = System.currentTimeMillis()))
        paired = store.loadPaired()
        lastTarget = target
        send(Frames.hello())
    }

    fun disconnect() {
        transport?.disconnect()
        transport = null
        _conn.value = ConnState.Disconnected
    }

    fun send(frame: JSONObject) {
        transport?.send(frame.toString())
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settings = transform(settings)
        store.saveSettings(settings)
    }

    fun forgetDevice(address: String) {
        store.removePaired(address)
        paired = store.loadPaired()
    }
}
