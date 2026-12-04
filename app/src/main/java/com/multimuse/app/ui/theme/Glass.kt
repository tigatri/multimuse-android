package com.multimuse.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Tema kaca (glassmorphism) untuk MODE TERANG — lihat mockup di
 * workspace/multimuse-android/redesign/media-generation-multimuse-redesign-glass-*.webp.
 *
 * - Latar: gradien pastel lembut biru muda → ungu → pink.
 * - Permukaan: putih semi-transparan (alpha ~0,60) + border putih tipis 1dp.
 * - Tombol utama: biru Muse semi-transparan (alpha ~0,75), teks putih.
 *
 * Mode GELAP tidak disentuh: [useGlassTheme] false saat skema warna gelap,
 * dan semua pemakaian kaca di bawah bercabang ke warna lama bila false.
 * Efek blur latar asli (backdrop blur) sengaja tidak dipakai — butuh
 * RenderEffect (API 31+) sementara minSdk aplikasi 28.
 */

/** Gradien pastel latar aplikasi (biru muda → ungu → pink). */
val GlassGradientColors = listOf(
    Color(0xFFBFE0F7), // biru muda
    Color(0xFFDCD4F5), // ungu muda
    Color(0xFFF7D2E6) // pink muda
)

/** Kuas gradien latar — dipakai sebagai background Box paling luar. */
fun glassGradientBrush(): Brush = Brush.verticalGradient(GlassGradientColors)

/** Permukaan kaca: putih 60% — cukup tembus agar gradien terlihat. */
val GlassSurface = Color(0x99FFFFFF)

/** Border kaca: putih 65%, garis 1dp. */
val GlassBorder = Color(0xA6FFFFFF)

/** Tombol kaca biru: MuseBlue 75%, teks putih. */
val GlassBlue = Color(0xBF2563EB)

/** Pil status Aktif: hijau muda kaca + teks hijau gelap. */
val GlassActivePill = Color(0xB3BBF7D0)
val GlassActiveText = Color(0xFF166534)

/** Pil status Tidur: abu-abu muda kaca + teks abu gelap. */
val GlassSleepPill = Color(0xB3E5E7EB)
val GlassSleepText = Color(0xFF4B5563)

/** Avatar kaca: biru Muse 45% + border putih + huruf M putih. */
val GlassAvatar = Color(0x732563EB)

/**
 * True bila tema terang aktif — hanya saat itu tema kaca dipakai.
 * Membaca skema warna yang sudah di-resolve MultiMuseTheme (termasuk mode
 * Terang/Gelap paksa di Pengaturan), jadi akurat tanpa mengulang logika tema.
 */
@Composable
fun useGlassTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() >= 0.5f

/** Panel kaca: latar tembus pandang + border putih tipis + sudut membulat. */
fun Modifier.glassPanel(shape: Shape = RoundedCornerShape(20.dp)): Modifier =
    this.background(GlassSurface, shape).border(1.dp, GlassBorder, shape)
