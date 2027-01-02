package com.ozdemir.konusbakalim.avatar

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.LinkedBlockingQueue

/** Görüntü paketi yokken sesi doğrudan çalar (16 kHz tek kanal). */
class PcmPlayer(private val onDone: () -> Unit) {
    private class Job {
        val queue = LinkedBlockingQueue<ByteArray>()
        @Volatile var cancelled = false
    }

    private var job: Job? = null

    fun begin() {
        stop()
        val j = Job()
        job = j
        Thread({ run(j) }, "ses-calar").start()
    }

    fun push(pcm: ByteArray) {
        if (pcm.isNotEmpty()) job?.queue?.put(pcm)
    }

    fun end() {
        job?.queue?.put(ByteArray(0))
    }

    fun stop() {
        job?.let {
            it.cancelled = true
            it.queue.put(ByteArray(0))
        }
        job = null
    }

    private fun run(j: Job) {
        var track: AudioTrack? = null
        try {
            val min = AudioTrack.getMinBufferSize(16000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(16000)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(min, 6400))
                .build()
            track = t
            t.play()
            var frames = 0L
            while (!j.cancelled) {
                val chunk = j.queue.take()
                if (chunk.isEmpty()) break
                var off = 0
                while (off < chunk.size && !j.cancelled) {
                    val w = t.write(chunk, off, minOf(3200, chunk.size - off))
                    if (w <= 0) break
                    off += w
                }
                frames += chunk.size / 2
            }
            if (!j.cancelled) {
                t.stop() // kalanı çalıp biter
                val limit = System.currentTimeMillis() + 1500
                while (!j.cancelled && System.currentTimeMillis() < limit && t.playbackHeadPosition < frames) Thread.sleep(20)
            }
        } catch (_: Exception) {
        } finally {
            try {
                track?.release()
            } catch (_: Exception) {
            }
        }
        if (!j.cancelled) onDone()
    }
}
