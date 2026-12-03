package com.multimuse.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Palet meniru replika web MultiMuse: sidebar lavender + biru Muse. */
val LavenderBackground = Color(0xFFF3F0FA)
val LavenderSurface = Color(0xFFE9E4F8)
val LavenderBorder = Color(0xFFD9D2F0)
val MuseBlue = Color(0xFF2563EB)
val MuseBlueDark = Color(0xFF1D4ED8)
val Ink = Color(0xFF1A1A2E)
val MutedText = Color(0xFF6B6B7B)
val ActiveGreen = Color(0xFF16A34A)
val SleepingGray = Color(0xFF9CA3AF)

/** Warna seed tema yang bisa dipilih di Pengaturan > tab Umum. */
val ThemeSeedBlue = MuseBlue
val ThemeSeedPurple = Color(0xFF7C3AED)
val ThemeSeedGreen = Color(0xFF16A34A)
val ThemeSeedOrange = Color(0xFFEA580C)

/** Daftar pilihan warna tema (kunci, label resource, warna seed). */
val ThemeColorChoices = listOf("blue", "purple", "green", "orange")

fun themeSeedColor(name: String): Color = when (name) {
    "purple" -> ThemeSeedPurple
    "green" -> ThemeSeedGreen
    "orange" -> ThemeSeedOrange
    else -> ThemeSeedBlue
}
