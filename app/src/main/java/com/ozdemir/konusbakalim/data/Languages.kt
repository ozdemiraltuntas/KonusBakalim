package com.ozdemir.konusbakalim.data

import com.google.mlkit.nl.translate.TranslateLanguage
import java.util.Locale

/**
 * Çevirmende kullanılan diller.
 * code = ML Kit çeviri kodu, tag = ses tanıma ve seslendirme için dil etiketi.
 * cameraOk = kamera ile yazı okuma bu alfabeyi destekliyor mu (şimdilik Latin alfabesi).
 */
data class Lang(
    val code: String,
    val name: String,
    val tag: String,
    val cameraOk: Boolean
) {
    val locale: Locale get() = Locale.forLanguageTag(tag)
}

val LANGS: List<Lang> = listOf(
    Lang(TranslateLanguage.TURKISH, "Türkçe", "tr-TR", true),
    Lang(TranslateLanguage.ENGLISH, "İngilizce", "en-US", true),
    Lang(TranslateLanguage.GERMAN, "Almanca", "de-DE", true),
    Lang(TranslateLanguage.FRENCH, "Fransızca", "fr-FR", true),
    Lang(TranslateLanguage.SPANISH, "İspanyolca", "es-ES", true),
    Lang(TranslateLanguage.ITALIAN, "İtalyanca", "it-IT", true),
    Lang(TranslateLanguage.DUTCH, "Felemenkçe", "nl-NL", true),
    Lang(TranslateLanguage.PORTUGUESE, "Portekizce", "pt-PT", true),
    Lang(TranslateLanguage.POLISH, "Lehçe", "pl-PL", true),
    Lang(TranslateLanguage.CROATIAN, "Hırvatça", "hr-HR", true),
    Lang(TranslateLanguage.ROMANIAN, "Romence", "ro-RO", true),
    Lang(TranslateLanguage.HUNGARIAN, "Macarca", "hu-HU", true),
    Lang(TranslateLanguage.CZECH, "Çekçe", "cs-CZ", true),
    Lang(TranslateLanguage.SWEDISH, "İsveççe", "sv-SE", true),
    Lang(TranslateLanguage.RUSSIAN, "Rusça", "ru-RU", false),
    Lang(TranslateLanguage.UKRAINIAN, "Ukraynaca", "uk-UA", false),
    Lang(TranslateLanguage.BULGARIAN, "Bulgarca", "bg-BG", false),
    Lang(TranslateLanguage.GREEK, "Yunanca", "el-GR", false),
    Lang(TranslateLanguage.GEORGIAN, "Gürcüce", "ka-GE", false),
    Lang(TranslateLanguage.ARABIC, "Arapça", "ar-SA", false),
    Lang(TranslateLanguage.PERSIAN, "Farsça", "fa-IR", false),
    Lang(TranslateLanguage.JAPANESE, "Japonca", "ja-JP", false),
    Lang(TranslateLanguage.CHINESE, "Çince", "zh-CN", false),
    Lang(TranslateLanguage.KOREAN, "Korece", "ko-KR", false)
)

fun langOf(code: String): Lang = LANGS.firstOrNull { it.code == code } ?: LANGS[1]
