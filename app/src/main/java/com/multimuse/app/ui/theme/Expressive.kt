package com.multimuse.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * Bentuk dan warna pendukung Material 3 Expressive — lihat mockup di
 * workspace/multimuse-android/redesign/media-generation-multimuse-m3e-*.webp.
 *
 * - Sudut besar: kartu akun 28dp, dialog 32dp, drawer kanan 32dp,
 *   tombol utama dan tab berbentuk pil (50%).
 * - Avatar akun: lingkaran besar berisi huruf M putih, warna berbeda
 *   per akun (ungu, teal, pink, berulang).
 * - Chip ikon drawer: latar tint pastel + ikon lebih gelap.
 */

/** Kartu akun: sudut 28dp. */
val ExpressiveCardShape = RoundedCornerShape(28.dp)

/** Lebar drawer persisten: diperluas 280dp, diminimalkan jadi rel ikon 76dp.
 *  Dipakai SAMA di halaman awal (Compose) dan halaman WebView (XML/kode). */
val ExpressiveDrawerExpandedWidth = 280.dp
val ExpressiveDrawerRailWidth = 76.dp

/** Dialog Pengaturan: sudut 32dp. */
val ExpressiveDialogShape = RoundedCornerShape(32.dp)

/** Drawer: sudut kanan atas + bawah 32dp. */
val ExpressiveDrawerShape = RoundedCornerShape(topEnd = 32.dp, bottomEnd = 32.dp)

/** Pil penuh (tombol utama, tab, lencana status). */
val ExpressivePillShape = RoundedCornerShape(50)

/** Field teks dan tombol sekunder: sudut 16dp. */
val ExpressiveFieldShape = RoundedCornerShape(16.dp)

/** Avatar akun: ungu, teal, pink — berulang per indeks akun. */
val AvatarColors = listOf(
    Color(0xFF7C4DFF),
    Color(0xFF009688),
    Color(0xFFEC407A)
)

fun avatarColorFor(index: Int): Color = AvatarColors[index % AvatarColors.size]

/** Chip ikon drawer: latar tint + warna ikon. */
data class ChipTint(val background: Color, val icon: Color)

val DrawerChipGreen = ChipTint(Color(0xFFC8E6C9), Color(0xFF2E7D32))
val DrawerChipBlue = ChipTint(Color(0xFFBBDEFB), Color(0xFF1565C0))
val DrawerChipOrange = ChipTint(Color(0xFFFFE0B2), Color(0xFFE65100))
val DrawerChipPurple = ChipTint(Color(0xFFE1BEE7), Color(0xFF6A1B9A))
val DrawerChipTeal = ChipTint(Color(0xFFB2DFDB), Color(0xFF00695C))

/**
 * True bila skema gelap aktif — membaca skema warna yang sudah di-resolve
 * MultiMuseTheme (termasuk mode Terang/Gelap paksa di Pengaturan).
 */
@Composable
fun isExpressiveDark(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * Warna lencana status (latar, teks): hijau terang untuk Aktif,
 * abu-abu untuk Tidur — menyesuaikan mode terang/gelap.
 */
@Composable
fun statusPillColors(isActive: Boolean): Pair<Color, Color> {
    val dark = isExpressiveDark()
    return if (isActive) {
        if (dark) Color(0xFF4ADE80) to Color(0xFF052E16)
        else Color(0xFF22C55E) to Color.White
    } else {
        if (dark) Color(0xFF3F3F46) to Color(0xFFD4D4D8)
        else Color(0xFFE5E7EB) to Color(0xFF4B5563)
    }
}
