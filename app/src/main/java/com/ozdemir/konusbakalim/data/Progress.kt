package com.ozdemir.konusbakalim.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

const val DAILY_GOAL = 2

/** Biten dersler, en iyi puanlar, günlük seri ve günlük hedef telefonda saklanır. */
class Progress(context: Context) {

    private val prefs = context.getSharedPreferences("konus_bakalim", Context.MODE_PRIVATE)

    var completed by mutableStateOf<Set<Int>>(emptySet())
        private set
    var todayCount by mutableIntStateOf(0)
        private set
    var streak by mutableIntStateOf(0)
        private set
    var bestScores by mutableStateOf<Map<Int, Int>>(emptyMap())
        private set

    init {
        refresh()
    }

    private fun today(): Long = LocalDate.now().toEpochDay()

    fun refresh() {
        completed = (prefs.getStringSet("completed", emptySet()) ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()
        bestScores = LESSONS.associate { it.id to prefs.getInt("best_${it.id}", -1) }
            .filterValues { it >= 0 }
        val t = today()
        todayCount = if (prefs.getLong("countDay", -1L) == t) prefs.getInt("count", 0) else 0
        val last = prefs.getLong("streakDay", -10L)
        streak = if (last == t || last == t - 1) prefs.getInt("streak", 0) else 0
    }

    /** Konusunun ilk dersi ya da bir önceki ders bittiyse açık. */
    fun isUnlocked(id: Int): Boolean {
        if (completed.contains(id)) return true
        val lesson = LESSONS.firstOrNull { it.id == id } ?: return false
        val list = lessonsOf(lesson.topic)
        val i = list.indexOfFirst { it.id == id }
        return i <= 0 || completed.contains(list[i - 1].id)
    }

    fun nextLesson(topic: String): Lesson? = lessonsOf(topic).firstOrNull { !completed.contains(it.id) }

    fun doneCount(topic: String): Int = lessonsOf(topic).count { completed.contains(it.id) }

    fun complete(id: Int, score: Int) {
        val t = today()
        val e = prefs.edit()
        e.putStringSet("completed", (completed + id).map { it.toString() }.toSet())
        if (score > prefs.getInt("best_$id", -1)) e.putInt("best_$id", score)

        val count = if (prefs.getLong("countDay", -1L) == t) prefs.getInt("count", 0) + 1 else 1
        e.putLong("countDay", t).putInt("count", count)

        bumpStreak(e, t)
        e.commit()
        refresh()
    }

    /** Arkadaşla yapılan sohbet de günlük seriyi sürdürür. */
    fun practiced() {
        val e = prefs.edit()
        bumpStreak(e, today())
        e.commit()
        refresh()
    }

    private fun bumpStreak(e: android.content.SharedPreferences.Editor, t: Long) {
        val last = prefs.getLong("streakDay", -10L)
        val old = prefs.getInt("streak", 0)
        val newStreak = when (last) {
            t -> maxOf(old, 1)
            t - 1 -> old + 1
            else -> 1
        }
        e.putLong("streakDay", t).putInt("streak", newStreak)
    }
}
