package com.ozdemir.konusbakalim.speech

import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions

/**
 * Yazının hangi dilde olduğunu bulur (internetsiz, ML Kit).
 * Sadece konuşmadaki iki dil arasından seçer.
 */
object LangGuess {

    private val client by lazy {
        LanguageIdentification.getClient(
            LanguageIdentificationOptions.Builder()
                .setConfidenceThreshold(0.01f)
                .build()
        )
    }

    /** Bu harflerle yazılıyorsa dil kesin bellidir */
    private fun scriptOf(text: String): String? {
        for (ch in text) {
            when (Character.UnicodeBlock.of(ch)) {
                Character.UnicodeBlock.GREEK -> return "el"
                Character.UnicodeBlock.GEORGIAN -> return "ka"
                Character.UnicodeBlock.HANGUL_SYLLABLES -> return "ko"
                else -> {}
            }
        }
        return null
    }

    fun pick(text: String, a: String, b: String, fallback: String, done: (String) -> Unit) {
        val script = scriptOf(text)
        if (script == a || script == b) {
            done(script!!)
            return
        }
        // Konuşmada Yunanca var ama yazıda hiç Yunan harfi yok: diğer dil konuşulmuş
        if ((a == "el") != (b == "el") && script == null) {
            done(if (a == "el") b else a)
            return
        }
        ask(text, a, b, fallback, done)
    }

    private fun ask(text: String, a: String, b: String, fallback: String, done: (String) -> Unit) {
        try {
            client.identifyPossibleLanguages(text)
                .addOnSuccessListener { list ->
                    var ca = 0f
                    var cb = 0f
                    for (l in list) {
                        val tag = l.languageTag.substringBefore('-')
                        if (tag == a && l.confidence > ca) ca = l.confidence
                        if (tag == b && l.confidence > cb) cb = l.confidence
                    }
                    done(
                        when {
                            ca == 0f && cb == 0f -> fallback
                            ca >= cb -> a
                            else -> b
                        }
                    )
                }
                .addOnFailureListener { done(fallback) }
        } catch (_: Throwable) {
            done(fallback)
        }
    }
}
