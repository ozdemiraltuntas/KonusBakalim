package com.ozdemir.konusbakalim.speech

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Bir dilin sesli okuma durumu. */
enum class VoiceStatus { OK, NEEDS_DOWNLOAD, NOT_SUPPORTED, UNKNOWN }

private const val GOOGLE_TTS = "com.google.android.tts"

/**
 * Leo'nun ve çevirmenin sesi: Android seslendirme motoru (internetsiz çalışır).
 * Telefonda Google'ın seslendirme motoru varsa onu kullanır (en çok dil onda var).
 * Her dil için önce telefona inmiş (internetsiz) sesi seçer.
 */
class Speaker(private val context: Context) : TextToSpeech.OnInitListener {

    var ready by mutableStateOf(false)
        private set
    var speaking by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Ses paketleri değişince artar; ekranlar durumu yeniden okusun diye. */
    var version by mutableIntStateOf(0)
        private set

    /** Kullanılan seslendirme motorunun paket adı. */
    var enginePackage: String? = null
        private set

    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null

    init {
        val engines = try {
            context.packageManager
                .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
                .map { it.serviceInfo.packageName }
        } catch (_: Exception) {
            emptyList()
        }
        enginePackage = if (engines.contains(GOOGLE_TTS)) GOOGLE_TTS else engines.firstOrNull()
        tts = if (enginePackage == GOOGLE_TTS) {
            TextToSpeech(context.applicationContext, this, GOOGLE_TTS)
        } else {
            TextToSpeech(context.applicationContext, this)
        }
    }

    fun hasGoogleEngine(): Boolean = enginePackage == GOOGLE_TTS

    override fun onInit(status: Int) {
        main.post { setup(status) }
    }

    private fun setup(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            error = "Seslendirme motoru başlatılamadı. Telefon ayarlarından \"Metin okuma\" motorunu kontrol et."
            return
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                main.post { speaking = true }
            }

            override fun onDone(utteranceId: String?) {
                main.post { speaking = false }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post { speaking = false }
            }
        })
        ready = true
        error = if (voiceStatus(Locale.US) == VoiceStatus.OK) null
        else "Telefonunda İngilizce ses paketi yok. Çevirmen > dil seç bölümünden sesi indirebilirsin."
        version++
    }

    /** Uygulamaya geri dönülünce (ses paketi indirilmiş olabilir) durumu tazele. */
    fun refresh() {
        if (!ready) return
        error = if (voiceStatus(Locale.US) == VoiceStatus.OK) null
        else "Telefonunda İngilizce ses paketi yok. Çevirmen > dil seç bölümünden sesi indirebilirsin."
        version++
    }

    /** Bu dil sesli okunabilir mi? */
    fun voiceStatus(locale: Locale): VoiceStatus {
        val engine = tts ?: return VoiceStatus.UNKNOWN
        if (!ready) return VoiceStatus.UNKNOWN
        val r = try {
            engine.isLanguageAvailable(locale)
        } catch (_: Exception) {
            return VoiceStatus.UNKNOWN
        }
        if (r == TextToSpeech.LANG_NOT_SUPPORTED) return VoiceStatus.NOT_SUPPORTED
        if (r == TextToSpeech.LANG_MISSING_DATA) return VoiceStatus.NEEDS_DOWNLOAD
        val voices = try {
            engine.voices
        } catch (_: Exception) {
            null
        }
        if (voices.isNullOrEmpty()) return VoiceStatus.OK
        val matching = voices.filter { it.locale.language == locale.language }
        if (matching.isEmpty()) return VoiceStatus.OK
        val installed = matching.any { isInstalled(it) }
        return if (installed) VoiceStatus.OK else VoiceStatus.NEEDS_DOWNLOAD
    }

    private fun isInstalled(v: Voice): Boolean =
        !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)

    /** Dil için en iyi sesi seç: önce telefona inmiş, aynı ülke, yüksek kalite. */
    private fun pickVoice(engine: TextToSpeech, locale: Locale) {
        val voices = try {
            engine.voices
        } catch (_: Exception) {
            null
        } ?: return
        val best = voices
            .filter { it.locale.language == locale.language }
            .sortedWith(
                compareByDescending<Voice> { isInstalled(it) && !it.isNetworkConnectionRequired }
                    .thenByDescending { it.locale.country == locale.country }
                    .thenByDescending { it.quality }
            )
            .firstOrNull() ?: return
        try {
            engine.setVoice(best)
        } catch (_: Exception) {
        }
    }

    /**
     * Metni seslendirir. Dil sesi telefonda yoksa false döner.
     */
    fun speak(text: String, slow: Boolean, locale: Locale = Locale.US, voice: VoiceKind? = null): Boolean {
        val engine = tts ?: return false
        if (!ready || text.isBlank()) return false
        val r = engine.setLanguage(locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return false
        pickVoice(engine, locale)
        engine.setSpeechRate(if (slow) 0.7f else 1.0f)
        // Konuşan erkekse kalın, kadınsa ince ses
        engine.setPitch(
            when (voice) {
                VoiceKind.MALE -> 0.72f
                VoiceKind.FEMALE -> 1.12f
                null -> 1.0f
            }
        )
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "leo_" + System.nanoTime())
        return true
    }

    /**
     * Sıraya ekleyerek seslendir (öncekini kesmez). Sesli tercüman için.
     */
    fun speakQueued(text: String, locale: Locale): Boolean {
        val engine = tts ?: return false
        if (!ready || text.isBlank()) return false
        val r = engine.setLanguage(locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return false
        pickVoice(engine, locale)
        engine.setSpeechRate(1.15f)
        engine.setPitch(1.0f)
        engine.speak(text, TextToSpeech.QUEUE_ADD, null, "tercuman_" + System.nanoTime())
        return true
    }

    /**
     * Ses paketi indirme ekranını aç.
     * Google seslendirme motoru yoksa Play Store'da onu açar.
     */
    fun openVoiceDownload() {
        val tries = mutableListOf<Intent>()
        if (enginePackage == GOOGLE_TTS) {
            tries.add(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage(GOOGLE_TTS))
        } else {
            tries.add(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$GOOGLE_TTS")))
            tries.add(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$GOOGLE_TTS")))
        }
        tries.add(Intent("com.android.settings.TTS_SETTINGS"))
        tries.add(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        for (i in tries) {
            try {
                context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
    }

    fun stop() {
        tts?.stop()
        speaking = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
        speaking = false
    }
}
