package com.keymote.remote.transport

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import com.keymote.remote.model.ConnState
import com.keymote.remote.model.DeviceTarget
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors

/** 蓝牙 SPP/RFCOMM 通道（备用）。需先在系统蓝牙设置中与对端配对。 */
class BluetoothSppTransport(private val context: Context) : Transport {

    private var socket: BluetoothSocket? = null
    private var out: OutputStream? = null
    private val readExec = Executors.newSingleThreadExecutor()
    private val writeExec = Executors.newSingleThreadExecutor()

    companion object {
        /** 标准 SPP UUID */
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }

    private fun adapter(): BluetoothAdapter? {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return mgr?.adapter ?: BluetoothAdapter.getDefaultAdapter()
    }

    override fun connect(target: DeviceTarget, onState: (ConnState) -> Unit) {
        readExec.execute {
            try {
                onState(ConnState.Connecting)
                val adapter = adapter() ?: throw IllegalStateException("Bluetooth unavailable")
                adapter.cancelDiscovery()

                val device = adapter.getRemoteDevice(target.address)
                val sock = device.createRfcommSocketToServiceRecord(SPP_UUID)
                sock.connect()
                socket = sock
                out = sock.outputStream
                onState(ConnState.Connected(target.name))

                val buf = ByteArray(1024)
                while (true) {
                    val n = sock.inputStream.read(buf)
                    if (n < 0) break
                }
                closeQuietly()
                onState(ConnState.Disconnected)
            } catch (e: Exception) {
                Log.e("BtSpp", "connect/loop failed", e)
                closeQuietly()
                onState(ConnState.Disconnected)
            }
        }
    }

    override fun send(json: String) {
        writeExec.execute {
            try {
                out?.let {
                    it.write(json.toByteArray(Charsets.UTF_8))
                    it.write('\n'.code)
                    it.flush()
                }
            } catch (_: Exception) {
            }
        }
    }

    override fun disconnect() {
        readExec.execute { closeQuietly() }
    }

    private fun closeQuietly() {
        try { out?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        out = null
        socket = null
    }
}
