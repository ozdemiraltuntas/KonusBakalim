package com.ozdemir.konusbakalim.avatar

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Görüntü motoru 16 kHz, 16 bit, tek kanal ses ister. Parça parça gelen sesi kesintisiz çevirir. */
class Resampler(private val inRate: Int, private val outRate: Int = 16000) {
    private val half = 16
    private var buf = FloatArray(half) // baş tarafta sessizlik
    private var pos = half.toDouble()  // buf içindeki okuma yeri
    private val step = inRate.toDouble() / outRate
    private val cut = minOf(1.0, outRate.toDouble() / inRate) * 0.95

    fun process(pcm: ByteArray): ByteArray {
        if (inRate == outRate) return pcm
        val s = ByteBuffer.wrap(pcm, 0, pcm.size and 1.inv()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val n = s.remaining()
        val all = buf.copyOf(buf.size + n)
        for (i in 0 until n) all[buf.size + i] = s.get(i) / 32768f

        val count = maxOf(0, ((all.size - half - pos) / step).toInt() + 1)
        val out = ByteBuffer.allocate(count * 2).order(ByteOrder.LITTLE_ENDIAN)
        while (pos + half < all.size) {
            val c = pos.toInt()
            var sum = 0.0
            var norm = 0.0
            for (k in c - half + 1..c + half) {
                val x = k - pos
                val w = 0.5 + 0.5 * cos(PI * x / (half + 1))
                val a = PI * x * cut
                val h = (if (kotlin.math.abs(a) < 1e-9) 1.0 else sin(a) / a) * w
                norm += h
                sum += all[k] * h
            }
            val v = (sum / norm * 32767).toInt().coerceIn(-32768, 32767)
            if (out.remaining() >= 2) out.putShort(v.toShort())
            pos += step
        }
        val keepFrom = (pos.toInt() - half).coerceIn(0, all.size)
        buf = all.copyOfRange(keepFrom, all.size)
        pos -= keepFrom
        return out.array().copyOf(out.position())
    }
}

/** Telefonun seslendirme motorunun yazdığı WAV dosyasını 16 kHz tek kanala çevirir. */
fun readWav16k(file: File): ByteArray? {
    val b = file.readBytes()
    if (b.size < 44) return null
    val bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
    var p = 12
    var rate = 0
    var channels = 1
    var bits = 16
    while (p + 8 <= b.size) {
        val id = String(b, p, 4, Charsets.US_ASCII)
        val size = bb.getInt(p + 4)
        val start = p + 8
        if (id == "fmt ") {
            channels = bb.getShort(start + 2).toInt()
            rate = bb.getInt(start + 4)
            bits = bb.getShort(start + 14).toInt()
        } else if (id == "data") {
            if (bits != 16 || rate <= 0) return null
            val end = if (size <= 0) b.size else minOf(b.size.toLong(), start.toLong() + size).toInt()
            var data = b.copyOfRange(start, end)
            if (channels == 2) {
                val mono = ByteArray(data.size / 2)
                var i = 0
                while (i + 3 < data.size) {
                    mono[i / 2] = data[i]
                    mono[i / 2 + 1] = data[i + 1]
                    i += 4
                }
                data = mono
            }
            return Resampler(rate).process(data + ByteArray(rate / 25 * 2))
        }
        if (size < 0) return null
        p = start + size + (size and 1)
    }
    return null
}
