package com.keymote.remote.transport

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import com.keymote.remote.R
import com.keymote.remote.model.DeviceTarget
import com.keymote.remote.model.TransportKind

/** 蓝牙设备读取、扫描与配对辅助（SPP/RFCOMM 备用通道）。 */
object BtHelper {

    fun adapter(context: Context): BluetoothAdapter? {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return mgr?.adapter ?: BluetoothAdapter.getDefaultAdapter()
    }

    fun isEnabled(context: Context): Boolean = adapter(context)?.isEnabled == true

    /** 已配对（bonded）设备 */
    fun bondedDevices(context: Context): List<DeviceTarget> {
        val adapter = adapter(context) ?: return emptyList()
        return try {
            adapter.bondedDevices.map { it.toTarget(context) }
        } catch (_: SecurityException) {
            emptyList()
        }
    }

    /** 开始周边设备发现（经典蓝牙 discovery，异步；结果经 ACTION_FOUND 广播回传） */
    fun startDiscovery(context: Context): Boolean {
        val adapter = adapter(context) ?: return false
        return try {
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            adapter.startDiscovery()
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelDiscovery(context: Context) {
        try { adapter(context)?.cancelDiscovery() } catch (_: SecurityException) {}
    }

    /** 对未配对设备发起系统配对；配对结果经 ACTION_BOND_STATE_CHANGED 广播回传 */
    fun createBond(device: BluetoothDevice): Boolean {
        return try { device.createBond() } catch (_: Exception) { false }
    }
}

fun BluetoothDevice.toTarget(context: Context): DeviceTarget = DeviceTarget(
    name = this.name ?: context.getString(R.string.device_kind_bt),
    address = this.address,
    kind = TransportKind.BT
)
