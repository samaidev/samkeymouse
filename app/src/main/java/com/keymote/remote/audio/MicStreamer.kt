package com.keymote.remote.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

/**
 * 无线麦克风：AudioRecord 采集 PCM16 单声道 16kHz，经 UDP 实时发到对端。
 *
 * 限制：安卓第三方 App 无法走蓝牙 HFP/SCO 语音协议把本机麦克风光给对端；
 * 本通道走局域网数据通道，与蓝牙语音协议无关。
 */
object MicStreamer {

    const val DEFAULT_PORT = 5557
    private const val SAMPLE_RATE = 16000
    private const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
    private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    /** 100ms 一帧：16000 × 2 字节 × 0.1s = 320 字节 */
    private const val CHUNK = 320

    private var recorder: AudioRecord? = null
    private var socket: DatagramSocket? = null
    private var worker: Thread? = null

    @Volatile private var active = false
    val packetCount = AtomicLong(0)

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level

    fun start(host: String, port: Int = DEFAULT_PORT) {
        if (active) return
        active = true
        packetCount.set(0)

        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            CHANNEL,
            ENCODING,
            minBuf.coerceAtLeast(CHUNK * 2)
        )
        recorder = rec

        val sock = DatagramSocket()
        socket = sock
        val addr = InetAddress.getByName(host)

        worker = Thread {
            try {
                rec.startRecording()
                val buf = ByteArray(CHUNK)
                while (active) {
                    val n = rec.read(buf, 0, CHUNK)
                    if (n <= 0) continue
                    sock.send(DatagramPacket(buf, n, addr, port))
                    packetCount.incrementAndGet()
                    _level.value = rms(buf, n)
                }
            } catch (_: Exception) {
            } finally {
                stopInternal()
            }
        }.also { it.start() }
        _running.value = true
    }

    fun stop() {
        active = false
        stopInternal()
    }

    private fun stopInternal() {
        _running.value = false
        _level.value = 0f
        try { recorder?.stop() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
        recorder = null
        socket = null
        worker = null
    }

    private fun rms(buf: ByteArray, n: Int): Float {
        var sum = 0.0
        var i = 0
        while (i + 1 < n) {
            val sample = (buf[i].toInt() and 0xFF) or (buf[i + 1].toInt() shl 8)
            val s = if (sample > 32767) sample - 65536 else sample
            sum += s.toDouble() * s
            i += 2
        }
        val rms = sqrt(sum / (n / 2.0))
        return (rms / 32768.0).coerceIn(0.0, 1.0).toFloat()
    }
}
