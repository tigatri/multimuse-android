package com.multimuse.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Skema warna mengikuti warna tema yang dipilih di Pengaturan > tab Umum.
 * Terang memakai latar lavender ala replika web; gelap memakai latar
 * gelap dengan primary yang lebih terang agar tetap terbaca.
 */
private fun lightScheme(seed: Color): ColorScheme = lightColorScheme(
    primary = seed,
    onPrimary = Color.White,
    primaryContainer = LavenderSurface,
    onPrimaryContainer = Ink,
    secondary = seed,
    background = LavenderBackground,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = LavenderSurface,
    onSurfaceVariant = MutedText
)

private fun darkScheme(seed: Color): ColorScheme {
    // Primary gelap: seed dicerahkan (dicampur putih) agar kontras di latar gelap.
    val bright = Color(
        red = (seed.red + 1f) / 2f,
        green = (seed.green + 1f) / 2f,
        blue = (seed.blue + 1f) / 2f
    )
    return darkColorScheme(
        primary = bright,
        onPrimary = Color(0xFF0B1E3A),
        primaryContainer = Color(0xFF2A2A3D),
        onPrimaryContainer = Color(0xFFEDEDF2),
        secondary = bright,
        background = Color(0xFF14141F),
        onBackground = Color(0xFFEDEDF2),
        surface = Color(0xFF1E1E2E),
        onSurface = Color(0xFFEDEDF2),
        surfaceVariant = Color(0xFF2A2A3D),
        onSurfaceVariant = Color(0xFFB9B9C9)
    )
}

/**
 * @param themeColor Kunci warna tema ("blue" | "purple" | "green" | "orange").
 * @param darkTheme Null = ikuti sistem; true = gelap; false = terang.
 */
@Composable
fun MultiMuseTheme(
    themeColor: String = "blue",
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
