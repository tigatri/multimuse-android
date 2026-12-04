package com.multimuse.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Palet Material 3 Expressive — lihat mockup di
 * workspace/multimuse-android/redesign/media-generation-multimuse-m3e-*.webp.
 *
 * Warna netral mengikuti skema M3: latar terang keunguan,
 * permukaan kartu arang gelap. Warna aksen mengikuti pilihan "warna tema"
 * di Pengaturan (ungu = palet mockup yang disetujui).
 */

/** Teks utama di atas latar terang. */
val Ink = Color(0xFF1D1B20)

/** Teks sekunder di atas latar terang. */
val MutedText = Color(0xFF49454F)

/** Warna seed tema yang bisa dipilih di Pengaturan > tab Umum. */
val ThemeSeedBlue = Color(0xFF0B57D0)
val ThemeSeedPurple = Color(0xFF6750A4)
val ThemeSeedGreen = Color(0xFF146C2E)
val ThemeSeedOrange = Color(0xFFB54708)

/** Daftar pilihan warna tema (kunci, label resource, warna seed). */
val ThemeColorChoices = listOf("blue", "purple", "green", "orange")

fun themeSeedColor(name: String): Color = when (name) {
    "purple" -> ThemeSeedPurple
    "green" -> ThemeSeedGreen
    "orange" -> ThemeSeedOrange
    else -> ThemeSeedBlue
}
