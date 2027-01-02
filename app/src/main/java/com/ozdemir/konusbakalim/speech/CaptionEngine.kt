package com.ozdemir.konusbakalim.speech

/**
 * Altyazı / sesli tercüman için dinleme motoru.
 * İki motor var:
 *  - VoskCaption: mikrofon hiç kapanmaz, kesintisiz (dil paketi indirilir)
 *  - CaptionListener: telefonun ses tanıması (her cümleden sonra yeniden başlar)
 */
interface CaptionEngine {
    val running: Boolean
    val partial: String
    val error: String?

    /** Son cümleyi söyleyen: erkek / kadın (bilinmiyorsa null) */
    val lastVoice: VoiceKind? get() = null

    /** Sürekli dinlemeye başla. language: "en-US" gibi etiket. */
    fun start(language: String, onFinal: (String) -> Unit)

    /** Sesli okuma sırasında dinlemeyi kısa süre beklet (true) / devam ettir (false). */
    fun setHold(hold: Boolean)

    fun stop()
}
