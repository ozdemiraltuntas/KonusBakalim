package com.ozdemir.konusbakalim.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
                    onFinal(t.trim())
                }
                restart(50)
            }

            override fun onError(code: Int) {
                if (my != session) return
                val half = partial
                partial = ""
                if (half.isNotBlank()) onFinal(half)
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
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        try {
            r.startListening(intent)
        } catch (t: Throwable) {
            fail(t.message ?: "başlatılamadı")
        }
    }
}
