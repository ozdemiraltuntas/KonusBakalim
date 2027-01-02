package com.ozdemir.konusbakalim.buddy

import android.os.Handler
import android.os.Looper
import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Gemini Live ile sesli bağlantı. Olaylar ana iplikte gelir. */
class LiveSession(
    private val apiKey: String,
    private val model: String,
    private val voice: String,
    private val prompt: String,
    private val resumeHandle: String?,
    private val events: Events
) {
    interface Events {
        fun onReady()
        fun onAudio(pcm: ByteArray, rate: Int)
        fun onTeacherText(text: String)
        fun onUserText(text: String)
        fun onInterrupted()
        fun onTurnComplete()
        fun onCorrection(c: Correction)
        fun onHandle(handle: String)
        fun onGoAway()
        fun onClosed(code: Int, reason: String, wasReady: Boolean)
    }

    private val main = Handler(Looper.getMainLooper())
    private var ws: WebSocket? = null
    @Volatile private var ready = false
    @Volatile private var closed = false

    fun connect() {
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent")
            .header("x-goog-api-key", apiKey)
            .build()
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(setup().toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) = handle(text)
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = handle(bytes.utf8())
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                over(code, reason)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = over(code, reason)
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) =
                over(response?.code ?: 0, response?.message?.takeIf { it.isNotBlank() } ?: (t.message ?: ""))
        })
    }

    private fun over(code: Int, reason: String) {
        if (closed) return
        closed = true
        val was = ready
        main.post { events.onClosed(code, reason, was) }
    }

    fun close() {
        closed = true
        ws?.close(1000, null)
        ws = null
    }

    private fun setup(): JSONObject {
        val str = { d: String -> JSONObject().put("type", "STRING").put("description", d) }
        val tool = JSONObject()
            .put("name", "show_correction")
            .put("description", "Shows a correction card on the learner's screen. Call it every time the learner makes a grammar, word choice or clear pronunciation mistake.")
            .put(
                "parameters", JSONObject()
                    .put("type", "OBJECT")
                    .put(
                        "properties", JSONObject()
                            .put("said", str("What the learner said, in English"))
                            .put("correct", str("The correct, natural English sentence"))
                            .put("why_turkish", str("One short, kind explanation in Turkish"))
                    )
                    .put("required", JSONArray().put("said").put("correct").put("why_turkish"))
            )
        val s = JSONObject()
            .put("model", "models/$model")
            .put(
                "generationConfig", JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig", JSONObject().put(
                            "voiceConfig", JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice))
                        )
                    )
            )
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt))))
            .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", JSONArray().put(tool))))
            // Öğrenen düşünürken sözü kesilmesin: biraz daha uzun bekle
            .put(
                "realtimeInputConfig", JSONObject().put(
                    "automaticActivityDetection", JSONObject()
                        .put("endOfSpeechSensitivity", "END_SENSITIVITY_LOW")
                        .put("silenceDurationMs", 1100)
                )
            )
            .put("inputAudioTranscription", JSONObject())
            .put("outputAudioTranscription", JSONObject())
            .put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))
            .put("sessionResumption", JSONObject().apply { if (resumeHandle != null) put("handle", resumeHandle) })
        return JSONObject().put("setup", s)
    }

    fun sendAudio(pcm16k: ByteArray) {
        if (!ready) return
        send(
            JSONObject().put(
                "realtimeInput", JSONObject().put(
                    "audio", JSONObject()
                        .put("data", Base64.encodeToString(pcm16k, Base64.NO_WRAP))
                        .put("mimeType", "audio/pcm;rate=16000")
                )
            )
        )
    }

    fun audioPaused() {
        if (ready) send(JSONObject().put("realtimeInput", JSONObject().put("audioStreamEnd", true)))
    }

    fun sendText(text: String) {
        if (ready) send(JSONObject().put("realtimeInput", JSONObject().put("text", text)))
    }

    private fun send(o: JSONObject) {
        ws?.send(o.toString())
    }

    private fun post(f: () -> Unit) {
        main.post { if (!closed) f() }
    }

    private fun handle(text: String) {
        val m = try {
            JSONObject(text)
        } catch (_: Exception) {
            return
        }
        if (m.has("setupComplete")) {
            ready = true
            post { events.onReady() }
        }
        m.optJSONObject("sessionResumptionUpdate")?.let { u ->
            val h = u.optString("newHandle")
            if (u.optBoolean("resumable") && h.isNotBlank()) post { events.onHandle(h) }
        }
        if (m.has("goAway")) post { events.onGoAway() }
        m.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { calls ->
            val answers = JSONArray()
            for (i in 0 until calls.length()) {
                val c = calls.getJSONObject(i)
                val a = c.optJSONObject("args")
                if (c.optString("name") == "show_correction" && a != null && a.optString("correct").isNotBlank()) {
                    val k = Correction(a.optString("said"), a.optString("correct"), a.optString("why_turkish"))
                    post { events.onCorrection(k) }
                }
                answers.put(
                    JSONObject()
                        .put("id", c.optString("id"))
                        .put("name", c.optString("name"))
                        // SILENT: kart gösterildi diye ayrıca konuşmasın
                        .put("response", JSONObject().put("result", "shown").put("scheduling", "SILENT"))
                )
            }
            send(JSONObject().put("toolResponse", JSONObject().put("functionResponses", answers)))
        }
        val sc = m.optJSONObject("serverContent") ?: return
        if (sc.optBoolean("interrupted")) post { events.onInterrupted() }
        sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { t -> post { events.onUserText(t) } }
        sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
            for (i in 0 until parts.length()) {
                val d = parts.getJSONObject(i).optJSONObject("inlineData") ?: continue
                val mime = d.optString("mimeType")
                if (!mime.startsWith("audio/")) continue
                val rate = Regex("rate=(\\d+)").find(mime)?.groupValues?.get(1)?.toIntOrNull() ?: 24000
                val pcm = Base64.decode(d.optString("data"), Base64.DEFAULT)
                post { events.onAudio(pcm, rate) }
            }
        }
        sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { t -> post { events.onTeacherText(t) } }
        if (sc.optBoolean("turnComplete")) post { events.onTurnComplete() }
    }

    companion object {
        private val client by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.SECONDS)
                .pingInterval(20, TimeUnit.SECONDS)
                .build()
        }
    }
}
