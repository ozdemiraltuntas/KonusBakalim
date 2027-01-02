package com.ozdemir.konusbakalim.avatar

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ozdemir.konusbakalim.R
import com.ozdemir.konusbakalim.data.Lesson

/** Konuşma arkadaşı: sanal ama gerçek insan görünümlü. */
data class Teacher(
    val id: String,
    val name: String,
    val female: Boolean,
    val photo: Int,
    /** Canlı sohbetteki ses */
    val voice: String,
    /** Kısa tanıtım (ekranda) */
    val about: String,
    /** Karakter (canlı sohbet için) */
    val persona: String
) {
    val modelUrl: String get() = "https://github.com/duixcom/Duix.mobile/releases/download/v2.0.1/$id.zip"
}

object Teachers {
    val ALL = listOf(
        Teacher(
            "Sofia", "Sofia", true, R.drawable.ogretmen_sofia, "Aoede",
            "Sakin ve sabırlı",
            "calm, patient and warm. You love coffee, books and cooking"
        ),
        Teacher(
            "Oliver", "Oliver", false, R.drawable.ogretmen_oliver, "Charon",
            "Net ve güven veren",
            "clear, encouraging and polite, with a dry sense of humour. You love travel and football"
        ),
        Teacher(
            "Lily", "Lily", true, R.drawable.ogretmen_lily, "Leda",
            "Neşeli ve enerjik",
            "cheerful and curious. You love music, films and trying new food"
        ),
        Teacher(
            "Leo", "Leo", false, R.drawable.ogretmen_leo, "Puck",
            "Rahat, arkadaş canlısı",
            "relaxed, funny and friendly. You love motorbikes, cities and street food"
        )
    )

    /** Seçili arkadaş; bütün ekranlar bunu gösterir. */
    var current by mutableStateOf(ALL.first())
        private set

    fun init(context: Context) {
        val id = context.getSharedPreferences("konus_arkadas", Context.MODE_PRIVATE).getString("teacher", null)
        current = ALL.firstOrNull { it.id == id } ?: ALL.first()
    }

    fun select(context: Context, t: Teacher) {
        current = t
        context.getSharedPreferences("konus_arkadas", Context.MODE_PRIVATE).edit().putString("teacher", t.id).apply()
    }
}

/** Derslerde yazan "Leo" adını seçili arkadaşın adıyla değiştirir. */
fun Lesson.withTeacher(name: String): Lesson {
    if (name == "Leo") return this
    fun String.n() = replace("Leo", name)
    return copy(
        role = role.n(),
        intro = intro.n(),
        turns = turns.map { it.copy(leoEn = it.leoEn.n(), leoTr = it.leoTr.n()) }
    )
}
