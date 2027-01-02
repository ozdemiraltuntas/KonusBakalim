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
import com.ozdemir.konusbakalim.avatar.AvatarEngine
import com.ozdemir.konusbakalim.avatar.readWav16k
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

    /** Takılıysa İngilizce cümleleri gerçek insan görüntüsü söyler (ağzı sesle birlikte oynar). */
    var avatar: AvatarEngine? = null
        set(v) {
            stop()
            field?.onDone = null
            field = v
            v?.onDone = { speaking = false }
        }
    /** Derslerde arkadaşın sesi: kadın / erkek */
    var teacherFemale: Boolean? = null
    private var fileId = 0
    private val files = java.util.concurrent.Executors.newSingleThreadExecutor()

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
                if (utteranceId?.startsWith("dosya_") == true) return
                main.post { speaking = true }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId?.startsWith("dosya_") == true) {
                    playFile(utteranceId.removePrefix("dosya_").toInt())
                    return
                }
                main.post { speaking = false }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                android.util.Log.i("Arkadas", "TTS HATA $utteranceId")
                if (utteranceId?.startsWith("dosya_") == true) {
                    waveFile(utteranceId.removePrefix("dosya_").toInt()).writeBytes(context.assets.open("deneme.wav").readBytes())
                    playFile(utteranceId.removePrefix("dosya_").toInt())
                    return
                }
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
    private fun pickVoice(engine: TextToSpeech, locale: Locale, female: Boolean? = null) {
        val voices = try {
            engine.voices
        } catch (_: Exception) {
            null
        } ?: return
        val best = voices
            .filter { it.locale.language == locale.language }
            .sortedWith(
                compareByDescending<Voice> { isInstalled(it) && !it.isNetworkConnectionRequired }
                    .thenByDescending { female != null && isFemale(it) == female }
                    .thenByDescending { it.locale.country == locale.country }
                    .thenByDescending { it.quality }
            )
            .firstOrNull() ?: return
        try {
            engine.setVoice(best)
        } catch (_: Exception) {
        }
    }

    /** Google'ın İngilizce seslerinden hangisi kadın, hangisi erkek (bilinmiyorsa null). */
    private fun isFemale(v: Voice): Boolean? = when (Regex("x-([a-z]{3})").find(v.name)?.groupValues?.get(1)) {
        "tpf", "sfg", "iob", "iog", "tpc", "fis", "gba", "gbc", "gbg" -> true
        "tpd", "iol", "iom", "rjs", "gbb", "gbd" -> false
        else -> null
    }

    /** Telefonda o cinsiyetten hazır ses varsa olduğu gibi; yoksa ses kalınlaştırılır / inceltilir. */
    private fun pitchFor(engine: TextToSpeech, voice: VoiceKind?): Float {
        if (voice == null) return 1.0f
        val now = try {
            engine.voice?.let { isFemale(it) }
        } catch (_: Exception) {
            null
        }
        return when {
            now == (voice == VoiceKind.FEMALE) -> 1.0f
            voice == VoiceKind.MALE -> 0.72f
            else -> 1.12f
        }
    }

    private fun waveFile(id: Int) = java.io.File(context.cacheDir, "arkadas_${id % 2}.wav")

    private fun playFile(id: Int) {
        files.execute {
            val pcm = try {
                readWav16k(waveFile(id))
            } catch (_: Exception) {
                null
            }
            android.util.Log.i("Arkadas", "dosya $id boyut=${waveFile(id).length()} pcm=${pcm?.size}")
            main.post {
                val a = avatar
                if (id != fileId || a == null || !speaking) return@post
                if (pcm == null) {
                    speaking = false
                    return@post
                }
                a.begin()
                a.push(pcm)
                a.end()
            }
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
        val teacherVoice = voice == null && locale.language == "en"
        pickVoice(engine, locale, if (teacherVoice) teacherFemale else voice?.let { it == VoiceKind.FEMALE })
        engine.setSpeechRate(if (slow) 0.7f else 1.0f)
        // Konuşan erkekse kalın, kadınsa ince ses
        engine.setPitch(pitchFor(engine, voice))
        val a = avatar
        if (a != null && teacherVoice) {
            a.stop()
            engine.stop()
            val id = ++fileId
            speaking = true
            android.util.Log.i("Arkadas", "konus '$text' hazir=${a.ready} ses=${engine.voice?.name} motor=$enginePackage")
            if (engine.synthesizeToFile(text, null, waveFile(id), "dosya_$id") == TextToSpeech.SUCCESS) return true
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "leo_" + System.nanoTime())
        return true
    }

    /**
     * Sıraya ekleyerek seslendir (öncekini kesmez). Sesli tercüman için.
     */
    fun speakQueued(text: String, locale: Locale, voice: VoiceKind? = null): Boolean {
        val engine = tts ?: return false
        if (!ready || text.isBlank()) return false
        val r = engine.setLanguage(locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) return false
        pickVoice(engine, locale, voice?.let { it == VoiceKind.FEMALE })
        engine.setSpeechRate(1.15f)
        engine.setPitch(pitchFor(engine, voice))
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
        fileId++
        avatar?.stop()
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
