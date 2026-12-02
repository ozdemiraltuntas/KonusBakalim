package com.ozdemir.konusbakalim.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat

/** Telefonun kendi internetsiz ses tanıma paketinin durumu (dil başına). */
enum class OdStatus { UNKNOWN, INSTALLED, PENDING, AVAILABLE, UNSUPPORTED, NO_SERVICE }

/**
 * Android 13+ telefonlarda, telefonun içindeki internetsiz ses tanıma servisine
 * "bu dilin paketini indir" denebilir. Yunanca gibi bizim paketimizin olmadığı diller için.
 */
object OnDevicePacks {

    var status by mutableStateOf<Map<String, OdStatus>>(emptyMap())
        private set

    private val main = Handler(Looper.getMainLooper())

    private fun set(tag: String, s: OdStatus) {
        status = status + (tag to s)
    }

    fun statusOf(tag: String): OdStatus = status[tag] ?: OdStatus.UNKNOWN

    /** Telefonda internetsiz ses tanıma servisi var mı? (Android 12+) */
    fun serviceAvailable(context: Context): Boolean =
        Build.VERSION.SDK_INT >= 31 && try {
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        } catch (_: Throwable) {
            false
        }

    private fun intentFor(tag: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
    }

    private fun matches(a: String, tag: String): Boolean =
        a.equals(tag, ignoreCase = true) ||
            a.replace('_', '-').substringBefore('-').equals(tag.substringBefore('-'), ignoreCase = true)

    /** Bu dilin paketi telefonda var mı, indirilebilir mi? Sonuç [status] içine yazılır. */
    fun check(context: Context, tag: String) {
        if (!serviceAvailable(context)) {
            set(tag, OdStatus.NO_SERVICE)
            return
        }
        if (Build.VERSION.SDK_INT < 33) {
            set(tag, OdStatus.UNKNOWN)
            return
        }
        try {
            check33(context, tag)
        } catch (_: Throwable) {
            set(tag, OdStatus.UNKNOWN)
        }
    }

    @RequiresApi(33)
    private fun check33(context: Context, tag: String) {
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        r.checkRecognitionSupport(
            intentFor(tag),
            ContextCompat.getMainExecutor(context),
            object : RecognitionSupportCallback {
                override fun onSupportResult(s: RecognitionSupport) {
                    val st = when {
                        s.installedOnDeviceLanguages.any { matches(it, tag) } -> OdStatus.INSTALLED
                        s.pendingOnDeviceLanguages.any { matches(it, tag) } -> OdStatus.PENDING
                        s.supportedOnDeviceLanguages.any { matches(it, tag) } -> OdStatus.AVAILABLE
                        else -> OdStatus.UNSUPPORTED
                    }
                    set(tag, st)
                    try {
                        r.destroy()
                    } catch (_: Throwable) {
                    }
                }

                override fun onError(error: Int) {
                    set(tag, OdStatus.UNKNOWN)
                    try {
                        r.destroy()
                    } catch (_: Throwable) {
                    }
                }
            }
        )
    }

    /** Telefona "bu dilin internetsiz paketini indir" de (internet gerekir). */
    fun download(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT < 33) return
        try {
            download33(context, tag)
        } catch (_: Throwable) {
            set(tag, OdStatus.UNKNOWN)
        }
    }

    @RequiresApi(33)
    private fun download33(context: Context, tag: String) {
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        r.triggerModelDownload(intentFor(tag))
        set(tag, OdStatus.PENDING)
        // İndirme arka planda sürer; ara ara kontrol et
        var tries = 0
        fun poll() {
            tries++
            check(context, tag)
            if (tries < 40 && statusOf(tag) != OdStatus.INSTALLED) main.postDelayed({ poll() }, 5000)
        }
        main.postDelayed({
            try {
                r.destroy()
            } catch (_: Throwable) {
            }
            poll()
        }, 4000)
    }

    /** Konuşma tanıyıcıyı telefonun internetsiz servisinden oluştur. */
    fun createRecognizer(context: Context): SpeechRecognizer? =
        if (serviceAvailable(context)) {
            try {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
}
