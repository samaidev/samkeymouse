package com.keymote.remote.transport

import android.util.Log
import com.keymote.remote.model.ConnState
import com.keymote.remote.model.DeviceTarget
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

/** 局域网 TCP 通道：手机与对端服务处于同一 WiFi，默认端口 5555。 */
class WifiTcpTransport : Transport {

    private var socket: Socket? = null
    private var writer: BufferedWriter? = null
    // 读循环与写队列分属两个线程，避免阻塞读循环把待发帧堵在同一单线程里
    private val readExec = Executors.newSingleThreadExecutor()
    private val writeExec = Executors.newSingleThreadExecutor()

    override fun connect(target: DeviceTarget, onState: (ConnState) -> Unit) {
        readExec.execute {
            try {
                onState(ConnState.Connecting)
                val parts = target.address.split(":")
                val host = parts[0]
                val port = parts.getOrElse(1) { "5555" }.toIntOrNull() ?: 5555

                val sock = Socket()
                sock.connect(InetSocketAddress(host, port), 5000)
                socket = sock
                writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
                onState(ConnState.Connected(target.name))

                // 读取对端回执（hello / ack），保持连接；断开则回调状态
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) continue
                }
                closeQuietly()
                onState(ConnState.Disconnected)
            } catch (e: Exception) {
                Log.e("WifiTcp", "connect/loop failed", e)
                closeQuietly()
                onState(ConnState.Disconnected)
            }
        }
    }

    override fun send(json: String) {
        writeExec.execute {
            try {
                writer?.let {
                    it.write(json)
                    it.newLine()
                    it.flush()
                }
            } catch (_: Exception) {
                // 写入失败时由连接心跳负责回收
            }
        }
    }

    override fun disconnect() {
        readExec.execute { closeQuietly() }
    }

    private fun closeQuietly() {
        try { writer?.close() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        writer = null
        socket = null
    }
}
