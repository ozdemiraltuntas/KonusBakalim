package com.ozdemir.konusbakalim.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Google'ın telefondaki ses tanıması ile KESİNTİSİZ dinleme (Android 13+).
 * "Bölümlü oturum": mikrofon kapanmadan dinler, her duraklamada bir cümle verir.
 * Google'ın canlı altyazısıyla aynı motor: Vosk'tan çok daha doğru anlar.
 * Paket telefonda yüklüyse internetsiz de çalışır.
 */
class SegmentedCaption(private val context: Context) : CaptionEngine {

    override var running by mutableStateOf(false)
        private set
    override var partial by mutableStateOf("")
        private set
    override var error by mutableStateOf<String?>(null)
        private set

    /** Bu dilde çalışmadı (bir daha deneme, eski yönteme geç) */
    var failedTags by mutableStateOf<Set<String>>(emptySet())
        private set

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tag = "en-US"
    private var onFinal: (String) -> Unit = {}
    private var session = 0
    private var startedAt = 0L
    private var segments = 0
    private var held = false

    override var lastVoice: VoiceKind? = null
        private set
    private var mic: MicTap? = null
    private var vote = VoiceVote()
    private var pipe: ParcelFileDescriptor? = null
    /** Sesi biz verelim: aynı sesten erkek/kadın da anlaşılır. Telefon kabul etmezse eski yola dönülür. */
    private var ownMic = true
    @Volatile private var loudBlocks = 0

    private fun closeMic() {
        mic?.stop()
        mic = null
        try {
            pipe?.close()
        } catch (_: Throwable) {
        }
        pipe = null
    }

    /** Ses verme bu telefonda çalışmadı: servis mikrofonu kendisi açsın */
    private fun giveUpOwnMic() {
        ownMic = false
        lastVoice = null
        closeMic()
        restart(200)
    }

    private fun openMic(my: Int): ParcelFileDescriptor? = try {
        closeMic()
        val (read, write) = ParcelFileDescriptor.createPipe()
        pipe = read
        val out = ParcelFileDescriptor.AutoCloseOutputStream(write)
        val v = VoiceVote()
        vote = v
        loudBlocks = 0
        var bytes = ByteArray(0)
        var broken = false
        val m = MicTap(
            onAudio = { b, n ->
                v.add(b, n)
                if (bytes.size != n * 2) bytes = ByteArray(n * 2)
                var peak = 0
                for (i in 0 until n) {
                    val x = b[i].toInt()
                    peak = maxOf(peak, kotlin.math.abs(x))
                    bytes[i * 2] = x.toByte()
                    bytes[i * 2 + 1] = (x shr 8).toByte()
                }
                if (peak > 2500) loudBlocks++
                if (!broken) try {
                    out.write(bytes)
                } catch (_: Exception) {
                    broken = true // servis bu oturumu kapattı
                }
                // 8 saniyelik belirgin sese rağmen hiç yazı gelmedi
                if (loudBlocks == 40) main.post {
                    if (my == session && segments == 0 && partial.isBlank()) {
                        session++
                        giveUpOwnMic()
                    }
                }
            },
            onFail = { main.post { if (my == session) { session++; giveUpOwnMic() } } },
            onEnd = {
                try {
                    out.close()
                } catch (_: Exception) {
                }
            }
        )
        mic = m
        m.start()
        read
    } catch (_: Throwable) {
        null
    }

    /** Bu dil için kullanılabilir mi? (Android 13+, telefonda Google paketi yüklü) */
    fun canUse(tag: String): Boolean =
        Build.VERSION.SDK_INT >= 33 &&
            OnDevicePacks.serviceAvailable(context) &&
            OnDevicePacks.statusOf(tag) == OdStatus.INSTALLED &&
            !failedTags.contains(tag)

    override fun start(language: String, onFinal: (String) -> Unit) {
        stop()
        this.tag = language
        this.onFinal = onFinal
        error = null
        running = true
        segments = 0
        startedAt = SystemClock.elapsedRealtime()
        listen()
    }

    override fun setHold(hold: Boolean) {
        if (hold) {
            if (running) {
                held = true
                stop()
            }
        } else if (held) {
            held = false
            start(tag, onFinal)
        }
    }

    override fun stop() {
        running = false
        session++
        main.removeCallbacksAndMessages(null)
        closeMic()
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        recognizer = null
        partial = ""
    }

    private fun restart(delay: Long) {
        if (!running) return
        val my = session
        main.postDelayed({ if (running && my == session) listen() }, delay)
    }

    private fun fail(reason: String) {
        // İlk denemede hiç çalışmadıysa: bu dilde eski yönteme geç
        failedTags = failedTags + tag
        error = null
        stop()
        android.util.Log.w("KonusSeg", "Bölümlü dinleme çalışmadı: $reason")
    }

    private fun listen() {
        if (!running) return
        if (Build.VERSION.SDK_INT < 33) {
            fail("Android 13 gerekli")
            return
        }
        try {
            recognizer?.destroy()
        } catch (_: Throwable) {
        }
        val r = OnDevicePacks.createRecognizer(context)
        if (r == null) {
            fail("servis yok")
            return
        }
        recognizer = r
        val my = session
        val source = if (ownMic) openMic(my) else null
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                if (my != session) return
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!p.isNullOrBlank()) partial = p
            }

            override fun onSegmentResults(segmentResults: Bundle) {
                if (my != session) return
                val t = segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                partial = ""
                if (!t.isNullOrBlank()) {
                    segments++
                    if (source != null) lastVoice = vote.take()
                    onFinal(t.trim())
                }
            }

            override fun onEndOfSegmentedSession() {
                if (my != session) return
                partial = ""
                restart(50) // oturum bitti (uzun sessizlik): hemen yeniden
            }

            override fun onResults(results: Bundle?) {
                if (my != session) return
                // Bazı telefonlar bölüm yerine tek sonuç verir
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                partial = ""
                if (!t.isNullOrBlank()) {
                    segments++
                    if (source != null) lastVoice = vote.take()
                    onFinal(t.trim())
                }
                restart(50)
            }

            override fun onError(code: Int) {
                if (my != session) return
                val half = partial
                partial = ""
                if (half.isNotBlank()) onFinal(half)
                if (source != null && segments == 0) {
                    // Dışarıdan ses verme desteklenmiyor olabilir: eski yolu dene
                    giveUpOwnMic()
                    return
                }
                val early = segments == 0 && SystemClock.elapsedRealtime() - startedAt < 4000
                when (code) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        error = "Mikrofon izni gerekli."
                        stop()
                    }
                    // Dil desteklenmiyor / bu mod desteklenmiyor: eski yönteme geç
                    12, 13, SpeechRecognizer.ERROR_CLIENT -> if (early) fail("hata $code") else restart(300)
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> restart(600)
                    else -> restart(150) // sessizlik vb.: dinlemeye devam
                }
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Bölümlü oturum: 60 sn hiç ses olmazsa biter, yoksa durmadan dinler
            putExtra(
                RecognizerIntent.EXTRA_SEGMENTED_SESSION,
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS
            )
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 60000L)
            if (source != null) {
                putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, source)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT)
                putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, 16000)
            }
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        try {
            r.startListening(intent)
        } catch (t: Throwable) {
            fail(t.message ?: "başlatılamadı")
        }
    }
}
