package com.ozdemir.konusbakalim.speech

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService

/**
 * Kesintisiz dinleme: mikrofon hiç kapanmaz, konuşma kaçmaz.
 * Telefonda çalışır, internet gerekmez (dil paketi bir kez indirilir).
 */
class VoskCaption(private val models: VoskModels) : CaptionEngine {

    override var running by mutableStateOf(false)
        private set
    override var partial by mutableStateOf("")
        private set
    override var error by mutableStateOf<String?>(null)
        private set

    private val main = Handler(Looper.getMainLooper())
    private var service: SpeechService? = null
    private var session = 0

    /**
     * Haber/film gibi durmadan konuşulan seslerde cümle sonu (sessizlik) gelmez;
     * beklersek çeviri çok gecikir. Bu yüzden uzayan cümleyi parça parça gönderiyoruz.
     * committed: bu cümlede çevrilmek üzere gönderilmiş kelime sayısı.
     */
    private var committed = 0
    private var lastCommitAt = 0L
    private val chunkWords = 16

    /** Bu dil için kesintisiz paket hazır mı? */
    fun canUse(code: String): Boolean = models.isInstalled(code)

    override fun start(language: String, onFinal: (String) -> Unit) {
        stop()
        val code = language.substringBefore('-')
        val dir = models.modelDir(code)
        if (dir == null) {
            error = "Kesintisiz dinleme paketi yüklü değil."
            return
        }
        error = null
        running = true
        committed = 0
        lastCommitAt = android.os.SystemClock.elapsedRealtime()
        val mySession = ++session

        // Model yüklemek birkaç saniye sürebilir: arka planda yap
        Thread {
            try {
                val m = models.model(code)
                val rec = Recognizer(m, 16000f)
                main.post {
                    if (!running || mySession != session) {
                        rec.close()
                        return@post
                    }
                    try {
                        val s = SpeechService(rec, 16000f)
                        service = s
                        s.startListening(object : RecognitionListener {
                            override fun onPartialResult(hypothesis: String?) {
                                val p = parse(hypothesis, "partial")
                                if (p.isBlank()) return
                                val words = p.split(' ').filter { it.isNotBlank() }
                                if (committed > words.size) committed = 0
                                val now = android.os.SystemClock.elapsedRealtime()
                                // Son 2 kelime henüz değişebilir: onları bekletiyoruz
                                val ripe = words.size - 2 - committed
                                if (ripe >= chunkWords || (ripe >= 4 && now - lastCommitAt > 5000)) {
                                    val chunk = words.subList(committed, words.size - 2).joinToString(" ")
                                    committed = words.size - 2
                                    lastCommitAt = now
                                    onFinal(chunk)
                                }
                                partial = words.drop(committed).joinToString(" ")
                            }

                            private fun finish(t: String) {
                                val words = t.split(' ').filter { it.isNotBlank() }
                                val rest = if (committed < words.size) words.drop(committed).joinToString(" ") else ""
                                committed = 0
                                lastCommitAt = android.os.SystemClock.elapsedRealtime()
                                partial = ""
                                if (rest.isNotBlank()) onFinal(rest)
                            }

                            override fun onResult(hypothesis: String?) {
                                finish(parse(hypothesis, "text"))
                            }

                            override fun onFinalResult(hypothesis: String?) {
                                finish(parse(hypothesis, "text"))
                            }

                            override fun onError(exception: Exception?) {
                                error = "Mikrofon hatası: ${exception?.message ?: "bilinmiyor"}"
                                stop()
                            }

                            override fun onTimeout() {}
                        })
                    } catch (t: Throwable) {
                        error = "Mikrofon açılamadı: ${t.message ?: t.javaClass.simpleName}"
                        running = false
                    }
                }
            } catch (t: Throwable) {
                main.post {
                    error = "İnternetsiz dinleme motoru açılamadı: ${t.javaClass.simpleName} ${t.message ?: ""}"
                    running = false
                }
            }
        }.start()
    }

    private fun parse(json: String?, key: String): String = try {
        JSONObject(json ?: "{}").optString(key, "").trim()
    } catch (_: Exception) {
        ""
    }

    override fun setHold(hold: Boolean) {
        try {
            service?.setPause(hold)
        } catch (_: Exception) {
        }
    }

    override fun stop() {
        running = false
        session++
        val s = service
        if (s != null) {
            try {
                s.stop()
            } catch (_: Throwable) {
            }
            try {
                s.shutdown()
            } catch (_: Throwable) {
            }
        }
        service = null
        partial = ""
    }

    fun release() {
        stop()
        models.releaseModel()
    }
}
