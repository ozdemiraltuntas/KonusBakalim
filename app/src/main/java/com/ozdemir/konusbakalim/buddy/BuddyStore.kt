package com.ozdemir.konusbakalim.buddy

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Türkçe düzeltme: ne dedin, doğrusu ne, neden. */
data class Correction(val said: String, val correct: String, val why: String)

enum class Level(val title: String, val prompt: String) {
    BASIC("Yeni başlıyorum", "an absolute beginner (A1). Use very short, very simple sentences of at most 8 words, speak slowly and clearly"),
    MID("Biraz biliyorum", "a lower-intermediate learner (A2-B1). Use short everyday sentences at a relaxed pace"),
    GOOD("Rahat konuşuyorum", "an intermediate learner (B1-B2). Speak naturally, with everyday expressions")
}

data class ChatTopic(val id: String, val title: String, val prompt: String)

val CHAT_TOPICS = listOf(
    ChatTopic("gunluk", "Günlük sohbet", "practical daily life: how the day went, meals, family, shopping, plans"),
    ChatTopic("kafe", "Kafe ve restoran", "a role play where you are the waiter and the learner orders food and drinks"),
    ChatTopic("yolculuk", "Yolculuk", "travel situations: airport, hotel, taxi, asking for directions. Role play them"),
    ChatTopic("alisveris", "Alışveriş", "a role play where you are a shop assistant and the learner is buying something"),
    ChatTopic("doktor", "Doktor ve eczane", "a role play at a pharmacy or doctor's office, for language practice only"),
    ChatTopic("is", "İş hayatı", "work: introducing yourself, phone calls, meetings, a simple job interview"),
    ChatTopic("serbest", "Sen seç", "anything; ask the learner what they feel like talking about")
)

/** Arkadaşla sohbetin telefonda saklanan bilgileri: anahtar, seviye, nerede kalındığı, düzeltmeler. */
class BuddyStore(context: Context) {
    private val prefs = context.getSharedPreferences("konus_sohbet", Context.MODE_PRIVATE)

    var level by mutableStateOf(Level.entries.getOrElse(prefs.getInt("level", 0)) { Level.BASIC })
        private set
    var topic by mutableStateOf(CHAT_TOPICS.firstOrNull { it.id == prefs.getString("topic", null) } ?: CHAT_TOPICS.first())
        private set
    var hasKey by mutableStateOf(prefs.contains("key"))
        private set
    var corrections by mutableStateOf(readCorrections())
        private set
    var sessions by mutableStateOf(prefs.getInt("sessions", 0))
        private set
    var lastTopic by mutableStateOf(prefs.getString("lastTopic", null))
        private set
    /** Son konuşmanın son satırları (hatırlamak için) */
    var lastLines: String = prefs.getString("lastLines", "") ?: ""
        private set

    fun pickLevel(l: Level) {
        level = l
        prefs.edit().putInt("level", l.ordinal).apply()
    }

    fun pickTopic(t: ChatTopic) {
        topic = t
        prefs.edit().putString("topic", t.id).apply()
    }

    fun saveSession(lines: List<Pair<Boolean, String>>, fresh: List<Correction>) {
        val text = lines.takeLast(20).joinToString("\n") { (user, t) -> (if (user) "Learner: " else "You: ") + t.take(220) }
        val all = (fresh.reversed() + corrections).distinctBy { it.correct }.take(40)
        sessions += 1
        lastLines = text
        lastTopic = topic.title
        corrections = all
        val arr = JSONArray()
        all.forEach { arr.put(JSONObject().put("s", it.said).put("c", it.correct).put("w", it.why)) }
        prefs.edit()
            .putInt("sessions", sessions)
            .putString("lastLines", text)
            .putString("lastTopic", topic.title)
            .putString("corrections", arr.toString())
            .apply()
    }

    private fun readCorrections(): List<Correction> = try {
        val a = JSONArray(prefs.getString("corrections", "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Correction(o.optString("s"), o.optString("c"), o.optString("w"))
        }
    } catch (_: Exception) {
        emptyList()
    }

    // ------------------------------------------------ anahtar (şifreli saklanır)

    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("konus_sohbet", null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder("konus_sohbet", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return g.generateKey()
    }

    fun saveKey(value: String): Boolean = try {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, secret())
        val out = c.iv + c.doFinal(value.trim().toByteArray())
        prefs.edit().putString("key", Base64.encodeToString(out, Base64.NO_WRAP)).apply()
        hasKey = true
        true
    } catch (_: Exception) {
        false
    }

    fun key(): String? = try {
        val raw = Base64.decode(prefs.getString("key", null), Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, raw, 0, 12))
        String(c.doFinal(raw, 12, raw.size - 12))
    } catch (_: Exception) {
        // Yedekten dönen telefonda eski anahtar açılamaz: yeniden istenir
        clearKey()
        null
    }

    fun clearKey() {
        prefs.edit().remove("key").apply()
        hasKey = false
    }
}
