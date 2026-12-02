package com.ozdemir.konusbakalim.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Kullanıcı profili ve erişilebilirlik ayarları (telefonda saklanır).
 * audience = null ise ilk açılışta "Seni tanıyalım" ekranı gösterilir.
 */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("konus_profil", Context.MODE_PRIVATE)

    var audience by mutableStateOf(prefs.getString("audience", null))
        private set
    var topic by mutableStateOf(prefs.getString("topic", null) ?: "temel")
        private set
    var bigText by mutableStateOf(prefs.getBoolean("bigText", false))
        private set
    var slowVoice by mutableStateOf(prefs.getBoolean("slowVoice", false))
        private set

    fun saveProfile(audienceId: String, big: Boolean, slow: Boolean) {
        val a = AUDIENCES.firstOrNull { it.id == audienceId }
        audience = audienceId
        bigText = big
        slowVoice = slow
        if (a != null) topic = a.topic
        prefs.edit()
            .putString("audience", audienceId)
            .putString("topic", topic)
            .putBoolean("bigText", big)
            .putBoolean("slowVoice", slow)
            .apply()
    }

    fun selectTopic(id: String) {
        topic = id
        prefs.edit().putString("topic", id).apply()
    }

    fun setBig(v: Boolean) {
        bigText = v
        prefs.edit().putBoolean("bigText", v).apply()
    }

    fun setSlow(v: Boolean) {
        slowVoice = v
        prefs.edit().putBoolean("slowVoice", v).apply()
    }

    fun recommendedTopic(): String? = AUDIENCES.firstOrNull { it.id == audience }?.topic
}
