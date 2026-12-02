package com.ozdemir.konusbakalim.speech

import java.util.Locale

/**
 * Telaffuz puanı: söylenen cümle ile beklenen cümleyi kelime kelime karşılaştırır.
 * Doğru kelimeler yeşil, eksik/yanlış kelimeler turuncu gösterilir.
 */
object Scoring {

    data class Mark(val word: String, val ok: Boolean)
    data class Result(val score: Int, val marks: List<Mark>, val heard: String)

    private val numbers = mapOf(
        "0" to "zero", "1" to "one", "2" to "two", "3" to "three", "4" to "four",
        "5" to "five", "6" to "six", "7" to "seven", "8" to "eight", "9" to "nine",
        "10" to "ten", "18" to "eighteen", "20" to "twenty", "25" to "twenty five",
        "30" to "thirty"
    )

    private val contractions = mapOf(
        "i'm" to "i am", "i'd" to "i would", "i'll" to "i will", "it's" to "it is",
        "that's" to "that is", "what's" to "what is", "don't" to "do not",
        "can't" to "can not", "cannot" to "can not", "you're" to "you are",
        "here's" to "here is", "where's" to "where is", "we're" to "we are",
        "let's" to "let us", "i've" to "i have"
    )

    fun tokens(text: String): List<String> {
        val cleaned = text.lowercase(Locale.US)
            .replace('’', '\'')
            .replace(Regex("wi[- ]?fi"), "wifi")
            .replace(Regex("[^a-z0-9' ]"), " ")
        return cleaned.split(" ")
            .filter { it.isNotBlank() }
            .flatMap { w ->
                val x = contractions[w] ?: numbers[w] ?: w.trim('\'')
                x.split(" ")
            }
            .filter { it.isNotBlank() }
    }

    fun check(expected: String, alternatives: List<String>): Result {
        val display = expected.split(" ").filter { it.isNotBlank() }
        val exp = mutableListOf<String>()
        val owner = mutableListOf<Int>()
        display.forEachIndexed { i, w ->
            tokens(w).forEach {
                exp.add(it)
                owner.add(i)
            }
        }
        if (exp.isEmpty()) return Result(0, emptyList(), "")

        var best: Result? = null
        val alts = if (alternatives.isEmpty()) listOf("") else alternatives
        for (alt in alts) {
            val matched = lcsMatched(exp, tokens(alt))
            val okWords = BooleanArray(display.size) { true }
            for (k in exp.indices) {
                if (!matched[k]) okWords[owner[k]] = false
            }
            val score = matched.count { it } * 100 / exp.size
            val r = Result(score, display.mapIndexed { i, w -> Mark(w, okWords[i]) }, alt)
            if (best == null || r.score > best.score) best = r
        }
        return best ?: Result(0, emptyList(), "")
    }

    private fun lcsMatched(a: List<String>, b: List<String>): BooleanArray {
        val n = a.size
        val m = b.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
        val res = BooleanArray(n)
        var i = 0
        var j = 0
        while (i < n && j < m) {
            if (a[i] == b[j]) {
                res[i] = true
                i++
                j++
            } else if (dp[i + 1][j] >= dp[i][j + 1]) {
                i++
            } else {
                j++
            }
        }
        return res
    }
}
