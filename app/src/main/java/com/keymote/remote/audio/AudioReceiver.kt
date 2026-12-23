package com.keymote.remote.audio

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.util.concurrent.atomic.AtomicLong

/**
 * 局域网音箱接收端：UDP 收 PCM16 单声道 16kHz，写入 AudioTrack 播放。
 *
 * 说明：受安卓系统限制，第三方 App 无法直接做蓝牙 A2DP/HFP Sink 接收对端音频；
 * 本通道走局域网，与控制通道相互独立。
 */
object AudioReceiver {

    const val DEFAULT_PORT = 5556
    private const val SAMPLE_RATE = 16000
    private const val CHANNEL = AudioFormat.CHANNEL_OUT_MONO
    private const val ENCODING = AudioFormat.ENCODING_PCM_16BIT

    private var socket: DatagramSocket? = null
    private var track: AudioTrack? = null
    private var worker: Thread? = null

    @Volatile private var active = false
    val packetCount = AtomicLong(0)

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running

    @Volatile var volume: Float = 1f
        private set
    @Volatile var muted: Boolean = false
        private set

    fun start(port: Int = DEFAULT_PORT) {
        if (active) return
        active = true
        packetCount.set(0)

        val minBuf = AudioTrack.getMinBufferSize(SAMPLE_RATE, CHANNEL, ENCODING)
        val audio = AudioTrack(
            AudioManager.STREAM_MUSIC,
            SAMPLE_RATE,
            CHANNEL,
            ENCODING,
            minBuf.coerceAtLeast(3200),
            AudioTrack.MODE_STREAM
        )
        track = audio
        audio.play()

        worker = Thread {
            try {
                val sock = DatagramSocket(port)
                socket = sock
                val buf = ByteArray(3200)
                while (active) {
                    val pkt = DatagramPacket(buf, buf.size)
                    sock.receive(pkt)
                    audio.write(buf, 0, pkt.length)
                    packetCount.incrementAndGet()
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
        try { socket?.close() } catch (_: Exception) {}
        try {
            track?.stop()
            track?.release()
        } catch (_: Exception) {}
        socket = null
        track = null
        worker = null
    }

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        applyGain()
    }

    fun setMute(m: Boolean) {
        muted = m
        applyGain()
    }

    private fun applyGain() {
        track?.setVolume(if (muted) 0f else volume)
    }
}
