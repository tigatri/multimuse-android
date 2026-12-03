package com.multimuse.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.multimuse.app.data.LocaleHelper
import com.multimuse.app.ui.theme.MultiMuseTheme
import com.multimuse.app.ui.theme.resolveDarkTheme
import com.multimuse.app.web.AccountWebActivity

/**
 * Activity utama (proses utama): daftar akun + pengaturan + cek IP.
 * WebView login TIDAK tinggal di sini — tiap akun dibuka lewat
 * AccountWebActivity di proses :webview_N-nya sendiri.
 *
 * Halaman utama aplikasi = daftar akun: aplikasi dibuka langsung ke daftar
 * akun, TIDAK langsung membuka WebView. Pengguna memilih sendiri akun yang
 * dibuka; begitu pula setelah menambah akun baru.
 *
 * Tema (warna + mode Terang/Gelap) dibaca dari pengaturan tersimpan dan
 * diterapkan di sini lewat MultiMuseTheme; bahasa diterapkan lewat
 * attachBaseContext (LocaleHelper) sebelum layout pertama dibuat.
 *
 * Extra [EXTRA_OPEN_SCREEN] ("settings" / "ip_check") dipakai halaman
 * WebView untuk meminta MainActivity menampilkan Pengaturan (overlay) atau
 * Cek IP alih-alih langsung membuka WebView lagi.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /** Dipanggil saat MainActivity sudah berjalan dan menerima Intent baru. */
    private var onOpenScreen: ((String?) -> Unit)? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        onOpenScreen?.invoke(intent.getStringExtra(EXTRA_OPEN_SCREEN))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialScreen = intent.getStringExtra(EXTRA_OPEN_SCREEN)
        setContent {
            val settings by viewModel.settings.collectAsState()
            // Bila dibuka dengan extra open_screen, tampilkan layar yang
            // diminta (mis. overlay Pengaturan).
            onOpenScreen = { name ->
                when (name) {
                    "settings" -> viewModel.showScreen(Screen.SETTINGS)
                    "ip_check" -> viewModel.showScreen(Screen.IP_CHECK)
                }
            }
            LaunchedEffect(initialScreen) {
                when (initialScreen) {
                    "settings" -> viewModel.showScreen(Screen.SETTINGS)
                    "ip_check" -> viewModel.showScreen(Screen.IP_CHECK)
                }
            }
            // Halaman utama TIDAK langsung membuka WebView: pengguna melihat
            // daftar akun dulu dan memilih sendiri akun yang dibuka.
            MultiMuseTheme(
                themeColor = settings.themeColor,
                darkTheme = resolveDarkTheme(settings.themeMode)
            ) {
                MainScreen(
                    viewModel = viewModel,
                    onOpenAccount = { account ->
                        startActivity(
                            AccountWebActivity.createIntent(
                                this,
                                account.id,
                                account.name,
                                account.slot
                            )
                        )
                    }
                )
            }
        }
    }

    companion object {
        /** Extra Intent: layar yang dibuka MainActivity ("settings"/"ip_check"). */
        const val EXTRA_OPEN_SCREEN = "open_screen"
    }
}
