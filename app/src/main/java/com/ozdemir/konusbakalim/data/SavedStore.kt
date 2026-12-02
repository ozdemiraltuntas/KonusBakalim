package com.ozdemir.konusbakalim.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** Kaydedilen çeviri. */
data class SavedItem(val from: String, val to: String, val source: String, val target: String)

/** Kaydedilen çeviriler ve son seçilen diller telefonda saklanır. */
class SavedStore(context: Context) {

    private val prefs = context.getSharedPreferences("konus_ceviri", Context.MODE_PRIVATE)

    val items = mutableStateListOf<SavedItem>()

    var left by mutableStateOf(prefs.getString("left", "tr") ?: "tr")
        private set
    var right by mutableStateOf(prefs.getString("right", "en") ?: "en")
        private set

    init {
        load()
    }

    fun setLanguages(l: String, r: String) {
        left = l
        right = r
        prefs.edit().putString("left", l).putString("right", r).apply()
    }

    fun isSaved(from: String, to: String, source: String): Boolean =
        items.any { it.from == from && it.to == to && it.source.trim() == source.trim() }

    fun toggle(item: SavedItem) {
        val existing = items.firstOrNull {
            it.from == item.from && it.to == item.to && it.source.trim() == item.source.trim()
        }
        if (existing != null) items.remove(existing) else items.add(0, item)
        save()
    }

    fun remove(item: SavedItem) {
        items.remove(item)
        save()
    }

    private fun load() {
        items.clear()
        val raw = prefs.getString("items", null) ?: return
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                items.add(
                    SavedItem(
                        o.optString("f"),
                        o.optString("t"),
                        o.optString("s"),
                        o.optString("x")
                    )
                )
            }
        } catch (_: Exception) {
            // bozuk kayıt: boş başla
        }
    }

    private fun save() {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("f", it.from)
                    .put("t", it.to)
                    .put("s", it.source)
                    .put("x", it.target)
            )
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }
}
