package com.ozdemir.konusbakalim.speech

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import org.vosk.Recognizer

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
    private var mic: MicTap? = null
    @Volatile private var held = false
    private var vote = VoiceVote()
    override var lastVoice: VoiceKind? = null
        private set
    @Volatile private var session = 0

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
        held = false
        lastVoice = null
        vote = VoiceVote()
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
                    listen(rec, mySession, onFinal)
                }
            } catch (t: Throwable) {
                main.post {
                    error = "İnternetsiz dinleme motoru açılamadı: ${t.javaClass.simpleName} ${t.message ?: ""}"
                    running = false
                }
            }
        }.start()
    }

    /** Mikrofonu kendimiz okuyoruz: aynı sesten hem yazı hem erkek/kadın bilgisi çıkar. */
    private fun listen(rec: Recognizer, mySession: Int, onFinal: (String) -> Unit) {
        val v = vote
        // Tanıyıcı yalnız mikrofon ipliğinde kullanılır; o iplik bitince kapanır
        val m = MicTap(
            onAudio = { b, n ->
                if (mySession == session) {
                    if (held) {
                        // Bekletirken telefonun kendi sesi yazıya karışmasın
                    } else {
                        v.add(b, n)
                        if (rec.acceptWaveForm(b, n)) {
                            val t = parse(rec.result, "text")
                            main.post { if (mySession == session) finish(t, onFinal) }
                        } else {
                            val p = parse(rec.partialResult, "partial")
                            if (p.isNotBlank()) main.post { if (mySession == session) grow(p, onFinal) }
                        }
                    }
                }
            },
            onFail = { msg ->
                main.post {
                    if (mySession == session) {
                        error = "Mikrofon açılamadı: $msg"
                        stop()
                    }
                }
            },
            onEnd = {
                try {
                    rec.close()
                } catch (_: Throwable) {
                }
            }
        )
        mic = m
        m.start()
    }

    private fun say(text: String, onFinal: (String) -> Unit) {
        lastVoice = vote.take()
        onFinal(text)
    }

    private fun grow(p: String, onFinal: (String) -> Unit) {
        val words = p.split(' ').filter { it.isNotBlank() }
        if (committed > words.size) committed = 0
        val now = android.os.SystemClock.elapsedRealtime()
        // Son 2 kelime henüz değişebilir: onları bekletiyoruz
        val ripe = words.size - 2 - committed
        if (ripe >= chunkWords || (ripe >= 4 && now - lastCommitAt > 5000)) {
            val chunk = words.subList(committed, words.size - 2).joinToString(" ")
            committed = words.size - 2
            lastCommitAt = now
            say(chunk, onFinal)
        }
        partial = words.drop(committed).joinToString(" ")
    }

    private fun finish(t: String, onFinal: (String) -> Unit) {
        val words = t.split(' ').filter { it.isNotBlank() }
        val rest = if (committed < words.size) words.drop(committed).joinToString(" ") else ""
        committed = 0
        lastCommitAt = android.os.SystemClock.elapsedRealtime()
        partial = ""
        if (rest.isNotBlank()) say(rest, onFinal)
    }

    private fun parse(json: String?, key: String): String = try {
        JSONObject(json ?: "{}").optString(key, "").trim()
    } catch (_: Exception) {
        ""
    }

    override fun setHold(hold: Boolean) {
        held = hold
    }

    override fun stop() {
        running = false
        session++
        mic?.stop()
        mic = null
        partial = ""
    }

    fun release() {
        stop()
        models.releaseModel()
    }
}
