package com.ozdemir.konusbakalim.translate

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions

/**
 * İnternetsiz çeviri (Google ML Kit).
 * Her dil paketi (~30 MB) bir kez internetle indirilir, sonra tamamen telefonda çalışır.
 */
class OfflineTranslator {

    var downloaded by mutableStateOf(setOf(TranslateLanguage.ENGLISH))
        private set
    var downloading by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Son indirme hatası (dil kodu -> mesaj). */
    var failures by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    private val startedAt = mutableMapOf<String, Long>()
    private val manager = RemoteModelManager.getInstance()

    init {
        refresh()
    }

    /** Telefondaki paketleri kontrol et. İnmiş olanlar "indiriliyor" listesinden çıkar. */
    fun refresh() {
        manager.getDownloadedModels(TranslateRemoteModel::class.java)
            .addOnSuccessListener { models ->
                val now = models.map { it.language }.toSet() + TranslateLanguage.ENGLISH
                downloaded = now
                val finished = downloading.filter { now.contains(it) }
                if (finished.isNotEmpty()) {
                    downloading = downloading - finished.toSet()
                    finished.forEach { startedAt.remove(it) }
                }
            }
    }

    fun isReady(code: String): Boolean = code == TranslateLanguage.ENGLISH || downloaded.contains(code)

    /** İndirme kaç saniyedir sürüyor. */
    fun secondsSince(code: String): Int {
        val t = startedAt[code] ?: return 0
        return ((SystemClock.elapsedRealtime() - t) / 1000).toInt()
    }

    fun download(code: String, onDone: (Boolean) -> Unit = {}) {
        if (downloading.contains(code)) return
        failures = failures - code
        downloading = downloading + code
        startedAt[code] = SystemClock.elapsedRealtime()
        val model = TranslateRemoteModel.Builder(code).build()
        manager.download(model, DownloadConditions.Builder().build())
            .addOnSuccessListener {
                downloading = downloading - code
                startedAt.remove(code)
                downloaded = downloaded + code
                refresh()
                onDone(true)
            }
            .addOnFailureListener { e ->
                downloading = downloading - code
                startedAt.remove(code)
                failures = failures + (code to explain(e))
                refresh()
                onDone(false)
            }
    }

    /** "İndiriliyor" durumunu sıfırla (tekrar denemek için). */
    fun resetDownload(code: String) {
        downloading = downloading - code
        startedAt.remove(code)
        refresh()
    }

    fun delete(code: String, onDone: () -> Unit = {}) {
        if (code == TranslateLanguage.ENGLISH) return
        val model = TranslateRemoteModel.Builder(code).build()
        manager.deleteDownloadedModel(model).addOnCompleteListener {
            downloaded = downloaded - code
            closeTranslator()
            refresh()
            onDone()
        }
    }

    private fun explain(e: Exception): String {
        val msg = (e.message ?: "").lowercase()
        return when {
            "network" in msg || "internet" in msg || "host" in msg || "timeout" in msg ->
                "İnternet bağlantısı koptu. Wi-Fi'ye bağlanıp tekrar dene."
            "space" in msg || "storage" in msg ->
                "Telefonda yeterli boş yer yok."
            "play" in msg || "gms" in msg || "service" in msg ->
                "Google Play Hizmetleri güncel değil. Play Store'dan güncelleyip tekrar dene."
            else -> "İndirilemedi. Wi-Fi'ye bağlanıp tekrar dene. (${e.message ?: "bilinmeyen hata"})"
        }
    }

    fun translate(
        text: String,
        from: String,
        to: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (text.isBlank()) {
            onResult("")
            return
        }
        if (from == to) {
            onResult(text)
            return
        }
        if (!isReady(from) || !isReady(to)) {
            onError("Önce dil paketini indir.")
            return
        }
        val cacheKey = "$from|$to|$text"
        results[cacheKey]?.let {
            onResult(it)
            return
        }
        translatorFor(from, to).translate(text)
            .addOnSuccessListener {
                results[cacheKey] = it
                onResult(it)
            }
            .addOnFailureListener { onError("Çeviri yapılamadı. Dil paketini tekrar indirmeyi dene.") }
    }

    /** Birden fazla metni sırayla çevirir (kamera için). */
    fun translateAll(
        texts: List<String>,
        from: String,
        to: String,
        onResult: (List<String>) -> Unit,
        onError: (String) -> Unit
    ) {
        val out = MutableList(texts.size) { "" }
        fun step(i: Int) {
            if (i >= texts.size) {
                onResult(out)
                return
            }
            translate(
                texts[i], from, to,
                onResult = { r ->
                    out[i] = r
                    step(i + 1)
                },
                onError = onError
            )
        }
        step(0)
    }

    /**
     * HIZ: her dil yönü için çevirmen hazır tutulur (karşılıklı konuşmada
     * TR→EL, EL→TR arasında gidip gelirken her seferinde yeniden yüklenmez).
     */
    private val translators = LinkedHashMap<Pair<String, String>, Translator>()

    /** HIZ: aynı yazı bir daha çevrilmez (kamera sürekli aynı yazıları görür). */
    private val results = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 400
    }

    private fun translatorFor(from: String, to: String): Translator {
        val key = from to to
        translators[key]?.let { return it }
        // En fazla 4 yön açık kalsın (hafıza)
        if (translators.size >= 4) {
            val first = translators.keys.first()
            translators.remove(first)?.close()
        }
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(from)
            .setTargetLanguage(to)
            .build()
        val t = Translation.getClient(options)
        translators[key] = t
        return t
    }

    private fun closeTranslator() {
        translators.values.forEach { it.close() }
        translators.clear()
        results.clear()
    }

    fun close() {
        closeTranslator()
    }
}
