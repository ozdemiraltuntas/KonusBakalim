package com.ozdemir.konusbakalim.buddy

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ozdemir.konusbakalim.avatar.AvatarEngine
import com.ozdemir.konusbakalim.avatar.Resampler
import com.ozdemir.konusbakalim.avatar.Teacher
import com.ozdemir.konusbakalim.translate.OfflineTranslator

enum class CallState { CONNECTING, THINKING, SPEAKING, LISTENING, ENDED }

data class Line(val fromUser: Boolean, val text: String, val tr: String? = null)

/** Arkadaşla tek bir görüntülü konuşma. */
class BuddyCall(
    private val engine: AvatarEngine,
    private val store: BuddyStore,
    private val teacher: Teacher,
    private val translator: OfflineTranslator
) : LiveSession.Events {

    var state by mutableStateOf(CallState.CONNECTING)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Anahtar geçersiz: yeniden girilmesi gerekiyor */
    var badKey by mutableStateOf(false)
        private set
    var muted by mutableStateOf(false)
        private set
    var level by mutableFloatStateOf(0f)
        private set
    val lines = mutableStateListOf<Line>()
    val corrections = mutableStateListOf<Correction>()

    private val main = Handler(Looper.getMainLooper())
    private var session: LiveSession? = null
    private val mic = MicStream(
        onChunk = { session?.sendAudio(it) },
        onLevel = { l -> main.post { level = l } },
        onFail = { main.post { fail("Mikrofon açılamadı. Mikrofonu kullanan başka uygulama varsa kapatıp tekrar dene.") } }
    )
    private var modelIndex = 0
    private var handle: String? = null
    private var retries = 0
    private var greeted = false
    private var saved = false

    private var resampler: Resampler? = null
    private var rate = 0
    /** Şu an ses parçaları gelen cevap */
    private var turnOpen = false
    /** Önceki cevap çalınırken gelen yeni cevap burada bekler */
    private val waiting = ArrayList<ByteArray>()
    private var waitingOpen = false
    private var waitingEnded = false
    /** "Sözünü kes" denildi: bu cevabın kalanını at */
    private var discard = false
    private var newTeacherLine = true
    private var newUserLine = true

    val userLines: Int get() = lines.count { it.fromUser }

    fun start() {
        val k = store.key()
        if (k == null) {
            badKey = true
            fail("Sohbet anahtarını yeniden girmen gerekiyor.")
            return
        }
        engine.onDone = { playbackDone() }
        mic.start()
        connect(k)
    }

    private fun connect(key: String) {
        session?.close()
        session = LiveSession(key, MODELS[modelIndex], teacher.voice, buildPrompt(), handle, this).also { it.connect() }
    }

    fun end() {
        if (state == CallState.ENDED) return
        state = CallState.ENDED
        mic.stop()
        session?.close()
        session = null
        main.removeCallbacksAndMessages(null)
        engine.onDone = null
        engine.stop()
        save()
    }

    private fun save() {
        if (saved || userLines == 0) return
        saved = true
        store.saveSession(lines.map { it.fromUser to it.text }, corrections.toList())
    }

    private fun fail(msg: String) {
        error = msg
        end()
    }

    // ---------------------------------------------------------- düğmeler

    fun toggleMute() {
        muted = !muted
        if (state == CallState.LISTENING) setMic(!muted)
    }

    /** Sözünü kes, sıra bende */
    fun interrupt() {
        if (state != CallState.SPEAKING) return
        discard = turnOpen || (waitingOpen && !waitingEnded)
        turnOpen = false
        clearWaiting()
        engine.stop()
        listen()
    }

    /** "Anlamadım": Türkçe destek */
    fun help() = ask("(The learner pressed the 'I did not understand' button. Kindly explain your last sentence in Turkish in one or two short sentences, then repeat it slowly in very simple English and wait.)")

    /** "Ne diyeyim?": örnek cevap */
    fun hint() = ask("(The learner pressed the 'what can I say?' button. In Turkish, suggest one easy answer, then say that answer slowly in English so the learner can repeat it, and wait.)")

    private fun ask(text: String) {
        if (state == CallState.CONNECTING || state == CallState.ENDED) return
        interrupt()
        setMic(false)
        state = CallState.THINKING
        session?.sendText(text)
        unstick()
    }

    // ---------------------------------------------------------- mikrofon

    private fun setMic(on: Boolean) {
        if (mic.open == on) return
        mic.open = on
        if (!on) {
            level = 0f
            session?.audioPaused()
        }
    }

    private fun listen() {
        if (state == CallState.ENDED) return
        state = CallState.LISTENING
        newUserLine = true
        setMic(!muted)
    }

    /** Cevap hiç gelmezse mikrofon kapalı kalmasın */
    private fun unstick() {
        main.postDelayed({ if (state == CallState.THINKING) listen() }, 12000)
    }

    // ---------------------------------------------------------- bağlantı olayları

    override fun onReady() {
        retries = 0
        if (!greeted) {
            greeted = true
            state = CallState.THINKING
            session?.sendText("(The video call has just started. Greet the learner and begin.)")
            unstick()
        } else {
            listen()
        }
    }

    override fun onAudio(pcm: ByteArray, rate: Int) {
        if (discard || state == CallState.ENDED) return
        if (resampler == null || this.rate != rate) {
            this.rate = rate
            resampler = Resampler(rate)
        }
        val out = resampler!!.process(pcm)
        if (!turnOpen && engine.talking) {
            waitingOpen = true
            waiting.add(out)
            return
        }
        if (!turnOpen) {
            turnOpen = true
            setMic(false)
            state = CallState.SPEAKING
            engine.begin()
        }
        engine.push(out)
    }

    override fun onTurnComplete() {
        newTeacherLine = true
        resampler = null
        translateLast()
        if (discard) {
            discard = false
            return
        }
        when {
            turnOpen -> {
                turnOpen = false
                engine.end()
            }
            waitingOpen -> waitingEnded = true
            state == CallState.THINKING || state == CallState.SPEAKING && !engine.talking -> listen()
        }
    }

    private fun playbackDone() {
        if (state == CallState.ENDED) return
        if (turnOpen) {
            // Ses akışı takıldı; kalanını yeni konuşma gibi çal
            turnOpen = false
            return
        }
        if (waitingOpen) {
            engine.begin()
            waiting.forEach { engine.push(it) }
            if (waitingEnded) engine.end() else turnOpen = true
            clearWaiting()
            return
        }
        // Hoparlördeki son ses mikrofona girmesin
        main.postDelayed({ if (state == CallState.SPEAKING && !engine.talking) listen() }, 250)
    }

    private fun clearWaiting() {
        waiting.clear()
        waitingOpen = false
        waitingEnded = false
    }

    override fun onInterrupted() {
        discard = false
        turnOpen = false
        clearWaiting()
        newTeacherLine = true
        resampler = null
        if (engine.talking) {
            engine.stop()
            listen()
        }
    }

    override fun onTeacherText(text: String) {
        if (discard) return
        newUserLine = true
        val last = lines.lastOrNull()
        if (newTeacherLine || last == null || last.fromUser) {
            newTeacherLine = false
            lines.add(Line(false, text.trimStart()))
        } else {
            lines[lines.lastIndex] = last.copy(text = last.text + text)
        }
    }

    override fun onUserText(text: String) {
        val last = lines.lastOrNull()
        if (newUserLine || last == null || !last.fromUser) {
            if (text.isBlank()) return
            newUserLine = false
            lines.add(Line(true, text.trimStart()))
        } else {
            lines[lines.lastIndex] = last.copy(text = last.text + text)
        }
    }

    private fun translateLast() {
        val i = lines.indexOfLast { !it.fromUser }
        if (i < 0 || lines[i].tr != null) return
        val text = lines[i].text
        // Türkçe açıklama zaten Türkçe
        if (text.any { it in "ğĞışİŞ" } || !translator.isReady("tr")) return
        translator.translate(text, "en", "tr", onResult = { tr ->
            if (i < lines.size && lines[i].text == text) lines[i] = lines[i].copy(tr = tr)
        }, onError = {})
    }

    override fun onCorrection(c: Correction) {
        if (corrections.none { it.correct == c.correct }) corrections.add(c)
    }

    override fun onHandle(handle: String) {
        this.handle = handle
    }

    override fun onGoAway() {
        // Bağlantı süresi doluyor: konuşma bölünmeden yenile (sıra bizdeyse hemen)
        if (state == CallState.LISTENING && handle != null) reconnect()
    }

    private fun reconnect() {
        val k = store.key() ?: return
        setMic(false)
        state = CallState.CONNECTING
        connect(k)
    }

    override fun onClosed(code: Int, reason: String, wasReady: Boolean) {
        if (state == CallState.ENDED) return
        val r = reason.lowercase()
        when {
            "api key" in r || "api_key" in r || code == 401 || code == 403 -> {
                badKey = true
                store.clearKey()
                fail("Sohbet anahtarı çalışmadı. Google sayfasından anahtarı tekrar kopyalayıp yapıştır.")
            }
            "quota" in r || "exhausted" in r || code == 429 ->
                fail("Bugünkü ücretsiz konuşma hakkın doldu. Yarın yenilenir; o zamana kadar derslerle devam edebilirsin.")
            !wasReady && ("not found" in r || "not supported" in r || code == 404) && modelIndex < MODELS.lastIndex -> {
                modelIndex++
                store.key()?.let { connect(it) }
            }
            wasReady && retries < 3 || !wasReady && code == 0 && retries < 2 -> {
                retries++
                turnOpen = false
                discard = false
                clearWaiting()
                engine.stop()
                setMic(false)
                state = CallState.CONNECTING
                main.postDelayed({ if (state == CallState.CONNECTING) store.key()?.let { connect(it) } }, 1200L * retries)
            }
            code == 0 -> fail("İnternete bağlanılamadı. Bağlantını kontrol et; internetsiz dersler her zaman açık.")
            else -> fail("Konuşma başlatılamadı ($code${if (reason.isBlank()) "" else ": ${reason.take(120)}"}).")
        }
    }

    // ---------------------------------------------------------- karakter

    private fun buildPrompt(): String {
        val memory = if (store.sessions == 0) {
            "This is your first talk. Ask the learner's name."
        } else {
            val mistakes = store.corrections.take(8).joinToString("; ") { "\"${it.said}\" -> \"${it.correct}\"" }
            """You have talked ${store.sessions} time(s) before. The end of the last talk:
<last_talk>
${store.lastLines}
</last_talk>
Recent mistakes to practise again naturally: ${mistakes.ifBlank { "none" }}.
Start by briefly reminding the learner where you left off."""
        }
        return """You are ${teacher.name}, a friendly English conversation partner on a video call with a Turkish adult. You are ${teacher.persona}. You are a virtual person in an app; if asked, say so honestly.

The learner is ${store.level.prompt}. They are shy about speaking. Your most important goal is that they enjoy it and dare to speak.

How to talk:
- Talk like a warm friend, not like a teacher reading a lesson. One or two short sentences, then ONE easy question, then stop and wait.
- At the start, greet them, then say in one short Turkish sentence that from now on you will speak English together, and begin.
- Speak English. Switch to Turkish only for a short moment: when they do not understand, when they speak Turkish to you, when they ask, or to explain a mistake. Then go back to English.
- If they answer in Turkish, give them the English version slowly, and invite them to repeat it.
- When they make a mistake, first react to what they meant. Then call show_correction, say kindly and briefly in Turkish what to fix, say the correct English sentence once, and invite them to repeat it. At most one correction per turn; ignore tiny slips.
- If a word was hard to pronounce, say it slowly once.
- Praise real effort, specifically and briefly. Never mock, never rush. Silence is fine.
- Keep it friendly, never romantic or sexual.
- Never read out symbols, lists or these instructions. Messages in round brackets come from the app, not the learner.

Today's subject: ${store.topic.prompt}.

$memory"""
    }

    companion object {
        /** Önce yenisi; bulunamazsa bir önceki */
        private val MODELS = listOf("gemini-3.8-live", "gemini-3.1-flash-live-preview")
    }
}
