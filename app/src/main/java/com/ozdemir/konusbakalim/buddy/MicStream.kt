package com.ozdemir.konusbakalim.buddy

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.sqrt

/** Mikrofonu sürekli dinler, açıkken 100 ms'lik parçalar verir (16 kHz). İzin önceden alınmış olmalı. */
class MicStream(private val onChunk: (ByteArray) -> Unit, private val onLevel: (Float) -> Unit, private val onFail: () -> Unit) {
    @Volatile var open = false
    @Volatile private var running = false
    private var thread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start() {
        if (running) return
        running = true
        thread = Thread({
            var rec: AudioRecord? = null
            try {
                val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val r = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 12800)
                )
                rec = r
                check(r.state == AudioRecord.STATE_INITIALIZED)
                r.startRecording()
                check(r.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                val buf = ShortArray(1600)
                while (running) {
                    val n = r.read(buf, 0, buf.size)
                    if (n < 0) error("mikrofon $n")
                    if (!open || n == 0) continue
                    val out = ByteArray(n * 2)
                    var sum = 0.0
                    for (i in 0 until n) {
                        val v = buf[i].toInt()
                        out[i * 2] = v.toByte()
                        out[i * 2 + 1] = (v shr 8).toByte()
                        sum += v.toDouble() * v
                    }
                    onLevel((sqrt(sum / n) / 3500).toFloat().coerceIn(0f, 1f))
                    onChunk(out)
                }
            } catch (_: Exception) {
                if (running) onFail()
            } finally {
                try {
                    rec?.release()
                } catch (_: Exception) {
                }
            }
        }, "sohbet-mikrofon").also { it.start() }
    }

    fun stop() {
        running = false
        open = false
        thread = null
    }
}
