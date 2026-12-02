package com.ozdemir.konusbakalim.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Altyazı modu için kesintisiz dinleme.
 * Telefonun ses tanıması her cümleden sonra durur; bu sınıf onu hemen yeniden başlatır.
 * Böylece film / haber boyunca sürekli dinler.
 */
class CaptionListener(private val context: Context) : CaptionEngine {

    override var running by mutableStateOf(false)
        private set
    override var partial by mutableStateOf("")
        private set
    override var error by mutableStateOf<String?>(null)
        private set

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var language = "en-US"
    private var onFinal: (String) -> Unit = {}
    private var failCount = 0

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    override fun start(language: String, onFinal: (String) -> Unit) {
        stop()
        this.language = language
        this.onFinal = onFinal
        error = null
        failCount = 0
        running = true
        listenOnce()
    }

    /** Beklet: dinlemeyi durdur; devam: aynı dil ve aynı işlemle yeniden başlat. */
    override fun setHold(hold: Boolean) {
        if (hold) {
            if (running) {
                held = true
                stop()
            }
        } else if (held) {
            held = false
            start(language, onFinal)
        }
    }

    private var held = false

    override fun stop() {
        running = false
        main.removeCallbacksAndMessages(null)
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        partial = ""
    }

    private fun restart(delay: Long) {
        if (!running) return
        main.removeCallbacksAndMessages(null)
        main.postDelayed({ listenOnce() }, delay)
    }

    private fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private fun listenOnce() {
        if (!running) return
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        val langCode = language.substringBefore('-')
        // İnternet yokken telefonun internetsiz servisini kullan (Yunanca gibi diller için)
        val offline = !isOnline()
        val phoneLanguage = java.util.Locale.getDefault().language == langCode
        val onDevice = offline && !phoneLanguage && OnDevicePacks.serviceAvailable(context)
        val usingGoogle = onDevice || RecognizerPicker.prefersGoogle(langCode)
        val r = (if (onDevice) OnDevicePacks.createRecognizer(context) else null)
            ?: RecognizerPicker.create(context, langCode)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!p.isNullOrBlank()) partial = p
            }

            override fun onResults(results: Bundle?) {
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?: partial
                partial = ""
                failCount = 0
                if (t.isNotBlank()) onFinal(t)
                restart(80)
            }

            override fun onError(code: Int) {
                // Yarım kalan cümleyi kaybetme
                val half = partial
                partial = ""
                if (half.isNotBlank()) onFinal(half)
                when (code) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        error = "Mikrofon izni gerekli."
                        stop()
                    }
                    12, 13 -> if (onDevice) {
                        error = "Telefonda bu dilin internetsiz konuşma paketi yok. İnternet varken Çevirmen > Yolculuğa hazırlık ekranından indir."
                        stop()
                    } else if (!usingGoogle && RecognizerPicker.hasGoogle(context)) {
                        // Varsayılan servis bu dili bilmiyor: Google servisiyle devam et
                        RecognizerPicker.markDefaultFailed(langCode)
                        restart(150)
                    } else {
                        error = "Telefonun ses tanıması bu dili bilmiyor. Geri dön, Altyazı sekmesindeki \"Kesintisiz dinleme\" kartından bu dilin paketini indir; uygulama onu kullanır."
                        stop()
                    }
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER -> {
                        failCount++
                        if (failCount >= 3) {
                            error = "İnternet yok. Geri dön, Altyazı sekmesindeki \"Kesintisiz dinleme\" kartından bu dilin paketini indir; internetsiz çalışır."
                            stop()
                        } else {
                            restart(1000)
                        }
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> restart(600)
                    else -> restart(150) // sessizlik / anlaşılamadı: dinlemeye devam
                }
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 8000L)
        }
        try {
            r.startListening(intent)
        } catch (_: Exception) {
            restart(500)
        }
    }
}
