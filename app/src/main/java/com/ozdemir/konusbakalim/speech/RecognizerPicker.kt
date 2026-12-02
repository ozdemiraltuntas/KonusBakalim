package com.ozdemir.konusbakalim.speech

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Ses tanıma servisi seçimi.
 * 1. Önce telefonun varsayılan servisi (Honor'da Türkçe internetsiz çalışır).
 * 2. O servis bir dili bilmiyorsa Google'ın servisi (telefonda varsa).
 * Hangi dilin hangi serviste çalıştığı hatırlanır.
 */
object RecognizerPicker {

    private const val GOOGLE_APP = "com.google.android.googlequicksearchbox"

    /** Varsayılan servisin bilmediği diller ("en", "de" …) -> Google servisiyle dene. */
    private val useGoogleFor = mutableSetOf<String>()

    /** Hiçbir telefon servisinin çalışmadığı diller -> doğrudan uygulamanın paketi. */
    private val systemFailedFor = mutableSetOf<String>()

    /** Telefon servisinin İNTERNETSİZ çalıştığı görülen diller (Honor'da Türkçe gibi). */
    private val worksOfflineFor = mutableSetOf<String>()

    private var prefs: android.content.SharedPreferences? = null

    /** Uygulama açılırken bir kez çağır: öğrenilenler telefonda saklanır. */
    fun init(context: Context) {
        val p = context.getSharedPreferences("konus_ses_servis", Context.MODE_PRIVATE)
        prefs = p
        useGoogleFor.addAll(p.getStringSet("google", emptySet()) ?: emptySet())
        systemFailedFor.addAll(p.getStringSet("failed", emptySet()) ?: emptySet())
        worksOfflineFor.addAll(p.getStringSet("offline", emptySet()) ?: emptySet())
    }

    private fun save() {
        prefs?.edit()
            ?.putStringSet("google", useGoogleFor.toSet())
            ?.putStringSet("failed", systemFailedFor.toSet())
            ?.putStringSet("offline", worksOfflineFor.toSet())
            ?.apply()
    }

    fun worksOffline(lang: String): Boolean = worksOfflineFor.contains(lang)

    private fun googleComponent(context: Context): ComponentName? {
        val services = try {
            context.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
        } catch (_: Exception) {
            emptyList()
        }
        val g = services.firstOrNull { it.serviceInfo.packageName == GOOGLE_APP }
            ?: services.firstOrNull { it.serviceInfo.packageName.startsWith("com.google.") }
            ?: return null
        return ComponentName(g.serviceInfo.packageName, g.serviceInfo.name)
    }

    fun hasGoogle(context: Context): Boolean = googleComponent(context) != null

    fun prefersGoogle(lang: String): Boolean = useGoogleFor.contains(lang)

    fun systemFailed(lang: String): Boolean = systemFailedFor.contains(lang)

    /** Bu dilde varsayılan servis çalışmadı: bir dahaki sefere Google'ı dene. */
    fun markDefaultFailed(lang: String) {
        useGoogleFor.add(lang)
        save()
    }

    /** Bu dilde telefon servislerinin hiçbiri çalışmadı. */
    fun markSystemFailed(lang: String) {
        systemFailedFor.add(lang)
        save()
    }

    /** Bu dilde telefon servisi çalıştı: kayıtları temizle. */
    fun markWorked(lang: String, offline: Boolean) {
        systemFailedFor.remove(lang)
        if (offline) worksOfflineFor.add(lang)
        save()
    }

    fun create(context: Context, lang: String): SpeechRecognizer {
        if (useGoogleFor.contains(lang)) {
            val c = googleComponent(context)
            if (c != null) {
                try {
                    return SpeechRecognizer.createSpeechRecognizer(context, c)
                } catch (_: Exception) {
                }
            }
        }
        return SpeechRecognizer.createSpeechRecognizer(context)
    }
}
