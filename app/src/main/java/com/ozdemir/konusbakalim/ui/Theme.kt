package com.ozdemir.konusbakalim.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** Tema seçimi: 0 = telefona göre (Sistem), 1 = Açık, 2 = Koyu */
const val THEME_SYSTEM = 0
const val THEME_LIGHT = 1
const val THEME_DARK = 2

/**
 * Uygulamanın renkleri. Açık ve koyu temada otomatik değişir.
 * Sabit renkler (Blue, Orange, White, OnAccent, Black) iki temada da aynıdır.
 */
object K {
    var dark by mutableStateOf(false)

    private fun pick(light: Long, darkColor: Long): Color = if (dark) Color(darkColor) else Color(light)

    // İki temada aynı
    val Blue = Color(0xFF2F5BEA)
    val Orange = Color(0xFFFF8A3D)
    val White = Color.White
    val Black = Color.Black
    /** Turuncu / beyaz zemin üstündeki koyu yazı */
    val OnAccent = Color(0xFF161B2E)

    // Temaya göre değişen
    val Bg: Color get() = pick(0xFFF5F6FA, 0xFF10141E)
    val Card: Color get() = pick(0xFFFFFFFF, 0xFF1C2232)
    val Ink: Color get() = pick(0xFF161B2E, 0xFFEEF0F6)
    val Muted: Color get() = pick(0xFF5B6178, 0xFFA6ADC2)
    val Line: Color get() = pick(0xFFE4E7EF, 0xFF2D3448)
    val Border: Color get() = pick(0xFFD5DAE6, 0xFF3A4359)
    val GreySoft: Color get() = pick(0xFFEEF0F5, 0xFF262D40)
    val UserBubble: Color get() = pick(0xFF161B2E, 0xFF2F5BEA)

    val BlueSoft: Color get() = pick(0xFFE6ECFF, 0xFF233057)
    val BlueDark: Color get() = pick(0xFF1E3A8A, 0xFFC9D6FF)
    val OrangeSoft: Color get() = pick(0xFFFFF1E6, 0xFF3A2719)
    val OrangeText: Color get() = pick(0xFF9A3412, 0xFFFDBA8C)
    val TipBg: Color get() = pick(0xFFFFF7ED, 0xFF2E2219)
    val TipText: Color get() = pick(0xFF431407, 0xFFFBD9BE)
    val TipIcon: Color get() = pick(0xFFC2410C, 0xFFFB923C)
    val Green: Color get() = pick(0xFF15803D, 0xFF4ADE80)
    val GreenSoft: Color get() = pick(0xFFE7F6EC, 0xFF17301F)
    val GreenText: Color get() = pick(0xFF14532D, 0xFFA7F0C2)
}

@Composable
fun isAppDark(themeMode: Int): Boolean = when (themeMode) {
    THEME_LIGHT -> false
    THEME_DARK -> true
    else -> isSystemInDarkTheme()
}

@Composable
fun KonusTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    if (K.dark != darkTheme) K.dark = darkTheme

    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = K.Blue,
            onPrimary = K.White,
            secondary = K.Orange,
            onSecondary = K.OnAccent,
            background = K.Bg,
            onBackground = K.Ink,
            surface = K.Card,
            onSurface = K.Ink,
            onSurfaceVariant = K.Muted,
            outline = K.Border
        )
    } else {
        lightColorScheme(
            primary = K.Blue,
            onPrimary = K.White,
            secondary = K.Orange,
            onSecondary = K.OnAccent,
            background = K.Bg,
            onBackground = K.Ink,
            surface = K.Card,
            onSurface = K.Ink,
            onSurfaceVariant = K.Muted,
            outline = K.Border
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
