package com.ozdemir.konusbakalim.speech

/** Konuşanın sesi */
enum class VoiceKind { MALE, FEMALE }

/**
 * Sesin kalınlığına (temel frekans) bakarak erkek / kadın sesi tahmini.
 * Erkek sesi genelde 85-155 Hz, kadın sesi 165-255 Hz civarındadır.
 */
object VoicePitch {

    fun detect(samples: FloatArray, rate: Int): VoiceKind? {
        val frame = rate / 25 // 40 ms
        val minLag = rate / 350
        val maxLag = rate / 70
        if (samples.size < frame * 3) return null

        val pitches = ArrayList<Float>()
        var start = 0
        while (start + frame + maxLag < samples.size) {
            // Sessiz parçaları atla
            var energy = 0.0
            for (i in start until start + frame) energy += samples[i] * samples[i]
            val rms = Math.sqrt(energy / frame)
            if (rms > 0.02) {
                val corrs = DoubleArray(maxLag + 2)
                var best = 0.0
                for (lag in minLag..maxLag) {
                    var sum = 0.0
                    var e1 = 0.0
                    var e2 = 0.0
                    for (i in start until start + frame) {
                        val a = samples[i].toDouble()
                        val b = samples[i + lag].toDouble()
                        sum += a * b
                        e1 += a * a
                        e2 += b * b
                    }
                    corrs[lag] = sum / Math.sqrt(e1 * e2 + 1e-9)
                    if (corrs[lag] > best) best = corrs[lag]
                }
                // Kat hatasını önle: en iyiye yakın olan EN KISA aralığı seç
                var bestLag = -1
                for (lag in (minLag + 1) until maxLag) {
                    val c = corrs[lag]
                    if (c >= best * 0.9 && c >= corrs[lag - 1] && c >= corrs[lag + 1]) {
                        bestLag = lag
                        break
                    }
                }
                if (bestLag > 0 && best > 0.6) pitches.add(rate.toFloat() / bestLag)
            }
            start += frame
            if (pitches.size >= 60) break // yeterli
        }
        if (pitches.size < 4) return null
        pitches.sort()
        val median = pitches[pitches.size / 2]
        return when {
            median < 160f -> VoiceKind.MALE
            median > 170f -> VoiceKind.FEMALE
            else -> null
        }
    }
}
