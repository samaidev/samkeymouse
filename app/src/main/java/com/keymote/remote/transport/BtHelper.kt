package com.keymote.remote.transport

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import com.keymote.remote.R
import com.keymote.remote.model.DeviceTarget
import com.keymote.remote.model.TransportKind

/** 蓝牙已配对设备列表读取（供连接弹窗选择）。 */
object BtHelper {

    private fun adapter(context: Context): BluetoothAdapter? {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return mgr?.adapter ?: BluetoothAdapter.getDefaultAdapter()
    }

    fun isEnabled(context: Context): Boolean = adapter(context)?.isEnabled == true

    fun bondedDevices(context: Context): List<DeviceTarget> {
        val adapter = adapter(context) ?: return emptyList()
        return try {
            adapter.bondedDevices.map {
                DeviceTarget(
                    name = it.name ?: context.getString(R.string.device_kind_bt),
                    address = it.address,
                    kind = TransportKind.BT
                )
            }
        } catch (_: SecurityException) {
            emptyList()
        }
    }
}
