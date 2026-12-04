package com.multimuse.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Skema warna Material 3 Expressive (terang + gelap).
 *
 * Pilihan "ungu" adalah palet mockup yang disetujui Siman, nilainya persis
 * spesifikasi: primary #6750A4 / #D0BCFF, container #EADDFF / #4F378B,
 * latar #F6F2FA / #141218. Pilihan warna lain diturunkan dari seed-nya
 * dengan pencampuran yang sama, supaya tetap terasa Expressive.
 */

/** Campur dua warna: t=0 → a, t=1 → b. */
private fun mix(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t
)

private fun lightScheme(seed: Color): ColorScheme {
    val isPurple = seed == ThemeSeedPurple
    return lightColorScheme(
        primary = seed,
        onPrimary = Color.White,
        primaryContainer = if (isPurple) Color(0xFFEADDFF)
        else mix(seed, Color.White, 0.85f),
        onPrimaryContainer = if (isPurple) Color(0xFF21005D)
        else mix(seed, Color.Black, 0.45f),
        secondary = seed,
        background = if (isPurple) Color(0xFFF6F2FA)
        else mix(seed, Color.White, 0.95f),
        onBackground = Ink,
        surface = Color.White,
        onSurface = Ink,
        surfaceVariant = mix(seed, Color.White, 0.90f),
        onSurfaceVariant = MutedText,
        outline = Color(0xFF79747E)
    )
}

private fun darkScheme(seed: Color): ColorScheme {
    val isPurple = seed == ThemeSeedPurple
    val bright = if (isPurple) Color(0xFFD0BCFF) else mix(seed, Color.White, 0.62f)
    return darkColorScheme(
        primary = bright,
        onPrimary = if (isPurple) Color(0xFF381E72) else Color(0xFF1D1B20),
        primaryContainer = if (isPurple) Color(0xFF4F378B)
        else mix(seed, Color.Black, 0.45f),
        onPrimaryContainer = if (isPurple) Color(0xFFEADDFF)
        else mix(seed, Color.White, 0.85f),
        secondary = bright,
        background = Color(0xFF141218),
        onBackground = Color(0xFFE6E0E9),
        surface = Color(0xFF211F26),
        onSurface = Color(0xFFE6E0E9),
        surfaceVariant = Color(0xFF49454F),
        onSurfaceVariant = Color(0xFFCAC4D0),
        outline = Color(0xFF938F99)
    )
}

/**
 * @param themeColor Kunci warna tema ("blue" | "purple" | "green" | "orange").
 * @param darkTheme Null = ikuti sistem; true = gelap; false = terang.
 */
@Composable
fun MultiMuseTheme(
    themeColor: String = "purple",
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit
) {
    val dark = darkTheme ?: isSystemInDarkTheme()
    val seed = themeSeedColor(themeColor)
    MaterialTheme(
        colorScheme = if (dark) darkScheme(seed) else lightScheme(seed),
        typography = Typography,
        content = content
    )
}

/** Selesaikan mode tampilan tersimpan ("light"|"dark"|"system") jadi boolean. */
@Composable
fun resolveDarkTheme(themeMode: String): Boolean = when (themeMode) {
    "light" -> false
    "dark" -> true
    else -> isSystemInDarkTheme()
}
