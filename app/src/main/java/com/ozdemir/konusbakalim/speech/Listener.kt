package com.ozdemir.konusbakalim.speech

import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import org.vosk.Recognizer
import org.vosk.android.SpeechService

/**
 * Kullanıcıyı dinler (tek cümle).
 * - İnternet varsa: telefonun ses tanıması (Google) – en doğru sonuç.
 * - İnternet yoksa ya da Google'ın paketi yoksa: uygulamanın kendi
 *   internetsiz dinleme paketi (Vosk) – Altyazı sekmesinden indirilir.
 */
private const val TAG = "KonusListener"

class Listener(private val context: Context, private val models: VoskModels) {

    var listening by mutableStateOf(false)
        private set

    /** Son konuşanın sesi: erkek mi kadın mı (yapay zeka ile dinlenince bulunur) */
    var lastVoice by mutableStateOf<VoiceKind?>(null)
        private set
    var partial by mutableStateOf("")
        private set

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var voskService: SpeechService? = null
    /** Yapay zeka (Whisper) kaydı sürüyorsa: true -> "bitir" denildi */
    @Volatile private var whisperStop = false
    @Volatile private var whisperActive = false
    private var session = 0

    /** Google ses tanıması ya da internetsiz paket var mı? */
    fun isAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context) || models.installed.isNotEmpty() || WhisperPack.installed

    private fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun start(
        onText: (List<String>) -> Unit,
        onFail: (String) -> Unit,
        language: String = "en-US"
    ) {
        cancel()
        lastVoice = null
        val code = language.substringBefore('-')
        val voskReady = models.isInstalled(code)
        val googleReady = SpeechRecognizer.isRecognitionAvailable(context)
        val online = isOnline()
        // Telefonun kendi dili (Türkçe) telefonun servisinde genelde internetsiz de çalışır
        val phoneLanguage = java.util.Locale.getDefault().language == code
        // Yapay zeka ses paketi: bizim küçük paketimizin olmadığı diller (Yunanca gibi)
        val whisperReady = !voskReady && WhisperPack.installed && WhisperPack.supports(code)
        when {
            // İnternet yok ve telefon servisinin bu dilde internetsiz çalıştığı bilinmiyor:
            // vakit kaybetmeden doğrudan kendi paketimiz
            voskReady && !online && !phoneLanguage && !RecognizerPicker.worksOffline(code) ->
                startVosk(code, onText, onFail)
            // Telefon servisi bu dilde daha önce çalışmadıysa: doğrudan kendi paketimiz
            voskReady && (!googleReady || RecognizerPicker.systemFailed(code)) -> startVosk(code, onText, onFail)
            // Yunanca gibi diller, internet yok: yapay zeka ses paketi
            whisperReady && !phoneLanguage && (!online || !googleReady || RecognizerPicker.systemFailed(code)) ->
                startWhisper(code, onText, onFail)
            // Bizim paketimiz yok (Yunanca gibi), internet yok: telefonun internetsiz servisi
            !voskReady && !online && !phoneLanguage && OnDevicePacks.serviceAvailable(context) ->
                startGoogle(language, code, false, onText, onFail, onDevice = true)
            googleReady -> startGoogle(language, code, voskReady, onText, onFail)
            voskReady -> startVosk(code, onText, onFail)
            whisperReady -> startWhisper(code, onText, onFail)
            WhisperPack.supports(code) && !models.supports(code) -> onFail(
                "Bu dili internetsiz anlamak için Yolculuğa hazırlık ekranından \"Yapay zeka ses paketi\"ni indir (bir kez, Wi-Fi ile)."
            )
            else -> onFail(
                "Bu dil için internetsiz dinleme paketi yok. Çevirmen > Altyazı sekmesinden \"Kesintisiz dinleme\" paketini indir."
            )
        }
    }

    // ------------------------------------------------------------------ Google

    private fun startGoogle(
        language: String,
        code: String,
        voskReady: Boolean,
        onText: (List<String>) -> Unit,
        onFail: (String) -> Unit,
        onDevice: Boolean = false
    ) {
        try {
            startGoogleUnsafe(language, code, voskReady, onText, onFail, onDevice)
        } catch (t: Throwable) {
            Log.e(TAG, "Telefon ses tanıması açılamadı", t)
            releaseGoogle()
            listening = false
            if (voskReady) {
                RecognizerPicker.markSystemFailed(code)
                startVosk(code, onText, onFail)
            } else {
                onFail("Ses tanıma başlatılamadı: ${t.message ?: t.javaClass.simpleName}")
            }
        }
    }

    private fun startGoogleUnsafe(
        language: String,
        code: String,
        voskReady: Boolean,
        onText: (List<String>) -> Unit,
        onFail: (String) -> Unit,
        onDevice: Boolean
    ) {
        val usingGoogle = onDevice || RecognizerPicker.prefersGoogle(code)
        val mySession = session
        val r = (if (onDevice) OnDevicePacks.createRecognizer(context) else null)
            ?: RecognizerPicker.create(context, code)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                listening = true
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                listening = false
            }

            override fun onError(error: Int) {
                listening = false
                releaseGoogle()
                val offlineProblem = error == SpeechRecognizer.ERROR_NETWORK ||
                    error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT ||
                    error == SpeechRecognizer.ERROR_SERVER ||
                    error == 12 || error == 13
                when {
                    // Telefon bu dili tanımadı ama yapay zeka paketi var (internet olsa da olmasa da)
                    offlineProblem && WhisperPack.installed && WhisperPack.supports(code) && !voskReady -> {
                        RecognizerPicker.markSystemFailed(code)
                        main.postDelayed({ if (session == mySession) startWhisper(code, onText, onFail) }, 500)
                    }
                    // Telefonun internetsiz servisinde bu dilin paketi yok
                    onDevice && offlineProblem -> onFail(
                        "Telefonda bu dilin internetsiz konuşma paketi yok. İnternet varken Yolculuğa hazırlık ekranından indir."
                    )
                    // Varsayılan servis bu dili bilmiyor: Google servisiyle tekrar dene
                    offlineProblem && !usingGoogle && RecognizerPicker.hasGoogle(context) -> {
                        RecognizerPicker.markDefaultFailed(code)
                        // Önceki servisin tamamen kapanması için kısa bekle
                        main.postDelayed({ if (session == mySession) startGoogle(language, code, voskReady, onText, onFail) }, 250)
                    }
                    // Telefon servisleri olmadı: uygulamanın kendi paketi
                    offlineProblem && voskReady -> {
                        RecognizerPicker.markSystemFailed(code)
                        main.postDelayed({ if (session == mySession) startVosk(code, onText, onFail) }, 700)
                    }
                    else -> onFail(messageFor(error, code))
                }
            }

            override fun onResults(results: Bundle?) {
                listening = false
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.toList() ?: emptyList()
                if (list.isEmpty()) {
                    onFail("Seni duyamadım, tekrar dene.")
                } else {
                    RecognizerPicker.markWorked(code, !isOnline())
                    onText(list)
                }
                releaseGoogle()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                if (!p.isNullOrBlank()) partial = p
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        partial = ""
        listening = true
        r.startListening(intent)
    }

    // ------------------------------------------------------------------ Vosk (internetsiz)

    private fun startVosk(code: String, onText: (List<String>) -> Unit, onFail: (String) -> Unit) {
        val mySession = ++session
        partial = ""
        listening = true
        var delivered = false

        fun deliver(json: String?) {
            if (delivered) return
            val t = try {
                JSONObject(json ?: "{}").optString("text", "").trim()
            } catch (_: Exception) {
                ""
            }
            if (t.isBlank()) return
            delivered = true
            stopVosk()
            listening = false
            partial = ""
            onText(listOf(t))
        }

        // Bekçi: motor sessizce durursa 15 sn sonra dinlemeyi kapat
        main.postDelayed({
            if (session == mySession && listening && !delivered) {
                stopVosk()
                listening = false
                partial = ""
                onFail("Mikrofon okunamadı, tekrar dene.")
            }
        }, 15000)

        Thread {
            try {
                val model = models.model(code)
                val rec = Recognizer(model, 16000f)
                main.post {
                    if (mySession != session) {
                        rec.close()
                        return@post
                    }
                    try {
                        val s = SpeechService(rec, 16000f)
                        voskService = s
                        s.startListening(object : org.vosk.android.RecognitionListener {
                            override fun onPartialResult(hypothesis: String?) {
                                val p = try {
                                    JSONObject(hypothesis ?: "{}").optString("partial", "")
                                } catch (_: Exception) {
                                    ""
                                }
                                if (p.isNotBlank()) partial = p
                            }

                            override fun onResult(hypothesis: String?) = deliver(hypothesis)

                            override fun onFinalResult(hypothesis: String?) {
                                deliver(hypothesis)
                                if (!delivered) {
                                    stopVosk()
                                    listening = false
                                    partial = ""
                                    onFail("Seni duyamadım, tekrar dene.")
                                }
                            }

                            override fun onError(exception: Exception?) {
                                stopVosk()
                                listening = false
                                onFail("Mikrofon hatası: ${exception?.message ?: ""}")
                            }

                            override fun onTimeout() {
                                stopVosk()
                                listening = false
                                partial = ""
                                if (!delivered) onFail("Seni duyamadım, tekrar dene.")
                            }
                        }, 12000)
                    } catch (t: Throwable) {
                        Log.e(TAG, "Mikrofon açılamadı", t)
                        listening = false
                        onFail("Mikrofon açılamadı: ${t.message ?: t.javaClass.simpleName}")
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Vosk başlatılamadı", t)
                main.post {
                    listening = false
                    if (mySession != session) return@post
                    // Paket açılamadı: telefonun kendi servisini dene
                    if (SpeechRecognizer.isRecognitionAvailable(context) && !RecognizerPicker.systemFailed(code)) {
                        startGoogle(langTag(code), code, false, onText, onFail)
                    } else {
                        onFail("İnternetsiz dinleme paketi açılamadı. Yolculuğa hazırlık ekranından paketi silip tekrar indir.")
                    }
                }
            }
        }.start()
    }

    /** Önce motoru durdur (okuma bitsin), sonra mikrofonu bırak. Sıra önemli! */
    private fun stopVosk() {
        val s = voskService ?: return
        voskService = null
        try {
            s.cancel()
        } catch (_: Throwable) {
        }
        try {
            s.shutdown()
        } catch (_: Throwable) {
        }
    }

    // ------------------------------------------------------------------ Yapay zeka (Whisper, internetsiz)

    /**
     * Mikrofonu kendimiz kaydederiz; konuşma bitince (1,2 sn sessizlik ya da "bitir")
     * kaydı yapay zekaya verip yazıya çeviririz. Yazı 1-3 saniyede gelir.
     */
    private fun startWhisper(code: String, onText: (List<String>) -> Unit, onFail: (String) -> Unit) {
        val mySession = beginWhisper(code)
        Thread {
            try {
                val samples = recordUtterance(mySession, giveUpChunks = 80)
                if (session != mySession) return@Thread
                if (samples == null) {
                    endWhisper(mySession) { onFail("Seni duyamadım, tekrar dene.") }
                    return@Thread
                }
                main.post { if (session == mySession) partial = "Anlıyorum…" }
                val text = WhisperPack.transcribe(samples, code)
                endWhisper(mySession) {
                    if (text.isBlank()) onFail("Seni anlayamadım, tekrar dene.") else onText(listOf(text))
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Whisper hatası", t)
                endWhisper(mySession) { onFail(whisperError(t)) }
            }
        }.start()
    }

    /**
     * Otomatik karşılıklı konuşma: hangi dilde konuşulduğunu yapay zeka anlar.
     * onText(yazı, birinci dil mi?) — onQuiet: kimse konuşmadı (tekrar dinlemek için).
     */
    fun startAuto(
        first: String,
        second: String,
        lastWasFirst: Boolean?,
        onText: (String, Boolean) -> Unit,
        onQuiet: () -> Unit,
        onFail: (String) -> Unit
    ) {
        cancel()
        if (!WhisperPack.installed) {
            onFail("Otomatik mod için Yapay zeka ses paketi gerekli.")
            return
        }
        val mySession = beginWhisper("")
        Thread {
            try {
                val samples = recordUtterance(mySession, giveUpChunks = 150)
                if (session != mySession) return@Thread
                if (samples == null) {
                    endWhisper(mySession) { onQuiet() }
                    return@Thread
                }
                main.post { if (session == mySession) partial = "Anlıyorum…" }
                val text = WhisperPack.transcribe(samples, "")
                if (text.isBlank()) {
                    endWhisper(mySession) { onQuiet() }
                    return@Thread
                }
                // Sırayla konuşulur: emin olamazsak son konuşanın karşısı
                val fallback = if (lastWasFirst == true) second else first
                LangGuess.pick(text, first, second, fallback) { picked ->
                    endWhisper(mySession) { onText(text, picked == first) }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Otomatik mod hatası", t)
                endWhisper(mySession) { onFail(whisperError(t)) }
            }
        }.start()
    }

    private fun beginWhisper(code: String): Int {
        val mySession = ++session
        whisperStop = false
        whisperActive = true
        partial = "Dinliyorum…"
        listening = true
        // Yapay zekayı kayıtla aynı anda hafızaya yükle (ilk sefer birkaç saniye sürer)
        Thread {
            try {
                WhisperPack.load(code)
            } catch (t: Throwable) {
                Log.e(TAG, "Whisper yüklenemedi", t)
            }
        }.start()
        return mySession
    }

    private fun endWhisper(mySession: Int, then: () -> Unit) {
        main.post {
            if (session != mySession) return@post
            whisperActive = false
            listening = false
            partial = ""
            then()
        }
    }

    private fun whisperError(t: Throwable): String =
        if (t is OutOfMemoryError) "Telefonun hafızası yetmedi. Diğer uygulamaları kapatıp tekrar dene."
        else "Yapay zeka ses paketi çalışmadı: ${t.message ?: t.javaClass.simpleName}"

    /**
     * Mikrofondan bir cümle kaydet (ARKA PLANDA). Konuşma başlayıp 1,2 sn susulunca biter.
     * Hiç konuşulmazsa (giveUpChunks x 0,1 sn) null döner.
     */
    private fun recordUtterance(mySession: Int, giveUpChunks: Int): FloatArray? {
        val rate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)
        val rec = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, rate,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf * 4
        )
        try {
            if (rec.state != AudioRecord.STATE_INITIALIZED) throw IllegalStateException("Mikrofon açılamadı")
            rec.startRecording()

            val chunk = ShortArray(1600) // 0,1 sn
            val all = ArrayList<Short>(rate * 20)
            var noise = 0.0
            var chunks = 0
            var speechStartChunk = -1
            var silentChunks = 0
            val maxChunks = 250 // en fazla 25 sn

            while (!whisperStop && session == mySession && chunks < maxChunks) {
                val n = rec.read(chunk, 0, chunk.size)
                if (n <= 0) continue
                var sum = 0.0
                for (i in 0 until n) {
                    val v = chunk[i].toDouble()
                    sum += v * v
                }
                val rms = Math.sqrt(sum / n)
                chunks++
                if (chunks <= 3) {
                    noise = if (chunks == 1) rms else (noise + rms) / 2
                    for (i in 0 until n) all.add(chunk[i])
                    continue
                }
                val threshold = maxOf(noise * 2.5, 350.0)
                if (rms > threshold) {
                    if (speechStartChunk < 0) {
                        speechStartChunk = chunks
                        main.post { if (session == mySession) partial = "Dinliyorum… (konuşuluyor)" }
                    }
                    silentChunks = 0
                } else {
                    if (speechStartChunk < 0) noise = noise * 0.9 + rms * 0.1
                    silentChunks++
                }
                if (speechStartChunk < 0) {
                    // Konuşma başlamadan: sadece son 0,3 sn'yi tut (hafıza dolmasın)
                    all.clear()
                }
                for (i in 0 until n) all.add(chunk[i])
                if (speechStartChunk >= 0 && silentChunks >= 12) break // 1,2 sn sustu
                if (speechStartChunk < 0 && chunks >= giveUpChunks) break // kimse konuşmadı
            }
            if (speechStartChunk < 0 || all.isEmpty()) return null
            val samples = FloatArray(all.size)
            for (i in samples.indices) samples[i] = all[i] / 32768f
            val kind = VoicePitch.detect(samples, rate)
            main.post { if (session == mySession) lastVoice = kind }
            return samples
        } finally {
            try {
                rec.stop()
            } catch (_: Throwable) {
            }
            rec.release()
        }
    }

    // ------------------------------------------------------------------ ortak

    private fun langTag(code: String): String = when (code) {
        "en" -> "en-US"
        "tr" -> "tr-TR"
        "pt" -> "pt-PT"
        "zh" -> "zh-CN"
        else -> code + "-" + code.uppercase()
    }

    /** Kullanıcı konuşmayı bitirdi: sonucu hemen iste. */
    fun finish() {
        if (whisperActive) {
            whisperStop = true
            return
        }
        val v = voskService
        if (v != null) {
            try {
                v.stop() // son sonucu onFinalResult ile verir
            } catch (_: Exception) {
            }
        } else {
            recognizer?.stopListening()
        }
    }

    /** Dinlemeyi tamamen iptal et. */
    fun cancel() {
        session++
        whisperStop = true
        whisperActive = false
        try {
            recognizer?.cancel()
        } catch (_: Exception) {
        }
        releaseGoogle()
        voskService?.let {
            try {
                it.cancel()
                it.shutdown()
            } catch (_: Exception) {
            }
        }
        voskService = null
        listening = false
    }

    private fun releaseGoogle() {
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private fun messageFor(code: Int, lang: String): String = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Seni duyamadım, tekrar dene."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Mikrofon izni gerekli."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER, 12, 13 ->
            if (models.supports(lang))
                "Telefonun ses tanıması bu dili tanımadı. Çevirmen > Altyazı sekmesindeki \"Kesintisiz dinleme\" kartından bu dilin paketini indir (bir kez); sonra internetsiz de çalışır."
            else if (WhisperPack.supports(lang))
                "Telefonun ses tanıması bu dili tanımadı. Yolculuğa hazırlık ekranından \"Yapay zeka ses paketi\"ni indir (bir kez, Wi-Fi ile); sonra bu dili anlar."
            else
                "Telefonun ses tanıması bu dili tanımadı ve bu dil için internetsiz paket bulunmuyor."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Mikrofon meşgul, birkaç saniye sonra tekrar dene."
        SpeechRecognizer.ERROR_AUDIO -> "Mikrofondan ses alınamadı."
        else -> "Ses tanıma hatası ($code). Tekrar dene."
    }
}
