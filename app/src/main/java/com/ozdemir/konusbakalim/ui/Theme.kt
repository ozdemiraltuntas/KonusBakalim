package com.ozdemir.konusbakalim.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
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

    // İki temada aynı (modern indigo + mercan)
    val Blue = Color(0xFF5B5BF0)
    val Violet = Color(0xFF8B5CF6)
    val Orange = Color(0xFFFF8A5C)
    val Pink = Color(0xFFFF6B8B)
    val White = Color.White
    val Black = Color.Black
    /** Turuncu / beyaz zemin üstündeki koyu yazı */
    val OnAccent = Color(0xFF1B1636)

    /** Büyük kartların renk geçişi (indigo -> mor) */
    val Hero: Brush get() = Brush.linearGradient(
        if (dark) listOf(Color(0xFF3F3FC8), Color(0xFF6D3FD6)) else listOf(Color(0xFF5B5BF0), Color(0xFF8B5CF6))
    )
    /** Ana düğme renk geçişi (şeftali -> mercan) */
    val Accent: Brush = Brush.horizontalGradient(listOf(Color(0xFFFFA25C), Color(0xFFFF7A6B)))

    // Temaya göre değişen (beyaz göz yormasın, koyu iç karartmasın)
    val Bg: Color get() = pick(0xFFF3F4FA, 0xFF141933)
    val Card: Color get() = pick(0xFFFFFFFF, 0xFF1F2546)
    val Ink: Color get() = pick(0xFF1B1F3B, 0xFFF0F1FA)
    val Muted: Color get() = pick(0xFF646A86, 0xFFA9AFCB)
    val Line: Color get() = pick(0xFFE6E8F2, 0xFF2E3560)
    val Border: Color get() = pick(0xFFDADDEC, 0xFF39416E)
    val GreySoft: Color get() = pick(0xFFEEF0F8, 0xFF272E56)
    val UserBubble: Color get() = pick(0xFF5B5BF0, 0xFF5B5BF0)

    val BlueSoft: Color get() = pick(0xFFECEBFF, 0xFF2D2F6B)
    val BlueDark: Color get() = pick(0xFF3730A3, 0xFFD3D2FF)
    val OrangeSoft: Color get() = pick(0xFFFFF0E8, 0xFF3D2A2E)
    val OrangeText: Color get() = pick(0xFFA3401C, 0xFFFFC2A6)
    val TipBg: Color get() = pick(0xFFFFF6EE, 0xFF33283A)
    val TipText: Color get() = pick(0xFF4A1D0B, 0xFFFDDCC8)
    val TipIcon: Color get() = pick(0xFFE0612F, 0xFFFF9B6E)
    val Green: Color get() = pick(0xFF0E9F6E, 0xFF4ADE9B)
    val GreenSoft: Color get() = pick(0xFFE3F8EF, 0xFF1A3A3A)
    val GreenText: Color get() = pick(0xFF0B5A3F, 0xFFA7F3CF)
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
