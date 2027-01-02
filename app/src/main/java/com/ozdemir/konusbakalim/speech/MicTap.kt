package com.ozdemir.konusbakalim.speech

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder

/** Bir cümle boyunca duyulan sesin erkek mi kadın mı olduğuna oylamayla karar verir. */
class VoiceVote {
    private val buf = FloatArray(8000) // yarım saniye
    private var n = 0
    private var male = 0
    private var female = 0
    private var last: VoiceKind? = null

    @Synchronized
    fun add(pcm: ShortArray, count: Int) {
        for (i in 0 until count) {
            buf[n++] = pcm[i] / 32768f
            if (n == buf.size) {
                n = 0
                var peak = 0f
                for (v in buf) peak = maxOf(peak, kotlin.math.abs(v))
                if (peak > 0.012f) { // uzaktaki TV kısık duyulur: sesi eşitle
                    val g = 0.5f / peak
                    val s = FloatArray(buf.size) { buf[it] * g }
                    when (VoicePitch.detect(s, 16000)) {
                        VoiceKind.MALE -> male++
                        VoiceKind.FEMALE -> female++
                        null -> Unit
                    }
                }
            }
        }
    }

    /** Cümle bitti: kararı ver, sayacı sıfırla. Belirsizse bir önceki konuşan sayılır. */
    @Synchronized
    fun take(): VoiceKind? {
        if (male != female) last = if (male > female) VoiceKind.MALE else VoiceKind.FEMALE
        male = 0
        female = 0
        return last
    }
}

/** Mikrofonu sürekli okur (16 kHz). onAudio kendi ipliğinde çağrılır. İzin önceden alınmış olmalı. */
class MicTap(private val onAudio: (ShortArray, Int) -> Unit, private val onFail: (String) -> Unit, private val onEnd: () -> Unit = {}) {
    @Volatile private var running = true

    @SuppressLint("MissingPermission")
    fun start() {
        Thread({
            var rec: AudioRecord? = null
            try {
                val min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val r = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 32000)
                )
                rec = r
                check(r.state == AudioRecord.STATE_INITIALIZED) { "mikrofon meşgul" }
                r.startRecording()
                check(r.recordingState == AudioRecord.RECORDSTATE_RECORDING) { "mikrofon meşgul" }
                val b = ShortArray(3200)
                while (running) {
                    val n = r.read(b, 0, b.size)
                    check(n >= 0) { "okuma hatası $n" }
                    if (n > 0 && running) onAudio(b, n)
                }
            } catch (t: Throwable) {
                if (running) onFail(t.message ?: t.javaClass.simpleName)
            } finally {
                try {
                    rec?.release()
                } catch (_: Throwable) {
                }
                onEnd()
            }
        }, "altyazi-mikrofon").start()
    }

    fun stop() {
        running = false
    }
}
