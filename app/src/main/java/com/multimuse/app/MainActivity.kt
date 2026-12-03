package com.multimuse.app.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.multimuse.app.data.LocaleHelper
import com.multimuse.app.ui.theme.MultiMuseTheme
import com.multimuse.app.ui.theme.resolveDarkTheme
import com.multimuse.app.web.AccountWebActivity

/**
 * Activity utama (proses utama): daftar akun + pengaturan + cek IP.
 * WebView login TIDAK tinggal di sini — tiap akun dibuka lewat
 * AccountWebActivity di proses :webview_N-nya sendiri.
 *
 * Tema (warna + mode Terang/Gelap) dibaca dari pengaturan tersimpan dan
 * diterapkan di sini lewat MultiMuseTheme; bahasa diterapkan lewat
 * attachBaseContext (LocaleHelper) sebelum layout pertama dibuat.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsState()
            val accounts by viewModel.accounts.collectAsState()
            val activeId by viewModel.activeAccountId.collectAsState()
            var autoOpened by remember { mutableStateOf(false) }
            // Seperti aplikasi desktop di screenshot: begitu dibuka, langsung
            // tampil halaman muse.ai akun aktif — bukan daftar akun.
            // Hanya sekali per peluncuran MainActivity; kembali dari WebView
            // (tombol menu) mendarat di daftar akun dan tidak membuka ulang.
            LaunchedEffect(accounts, activeId) {
                if (!autoOpened && accounts.isNotEmpty()) {
                    autoOpened = true
                    val active = accounts.firstOrNull { it.id == activeId } ?: accounts.first()
                    this@MainActivity.startActivity(
                        AccountWebActivity.createIntent(
                            this@MainActivity,
                            active.id,
                            active.name,
                            active.slot
                        )
                    )
                }
            }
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
}
