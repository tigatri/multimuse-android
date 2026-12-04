package com.multimuse.app.web

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.multimuse.app.R
import com.multimuse.app.data.Account
import com.multimuse.app.data.AccountRepository
import com.multimuse.app.data.LocaleHelper
import com.multimuse.app.ui.MainActivity
import com.multimuse.app.ui.MainViewModel
import com.multimuse.app.ui.SettingsScreen
import com.multimuse.app.ui.theme.GlassBorder
import com.multimuse.app.ui.theme.GlassSurface
import com.multimuse.app.ui.theme.MultiMuseTheme
import com.multimuse.app.ui.theme.resolveDarkTheme
import com.multimuse.app.ui.theme.useGlassTheme
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking

/**
 * Activity WebView untuk SATU akun.
 *
 * Dijalankan di proses :webview_N (lewat activity-alias WebViewSlotN di
 * Manifest) dan HANYA menampilkan akun yang dikirim lewat Intent.
 * Login dilakukan pengguna sendiri di halaman muse.ai asli — aplikasi
 * tidak pernah meminta, membaca, atau menyimpan kredensial.
 *
 * Menu navigasi (drawer) tampil di atas halaman WebView ini dan bisa
 * dibuka/ditutup dari tombol menu di bar browser, tombol ✕ di drawer,
 * atau dengan mengetuk area gelap di luar drawer. Isinya: daftar akun
 * (pindah akun), Add Account, Muse Home, Reload, Pengaturan, Cek IP.
 *
 * Urutan penting di onCreate():
 *   1. baca accountId dari Intent,
 *   2. WebView.setDataDirectorySuffix() — HARUS sebelum WebView pertama
 *      dibuat di proses ini (sebelum setContentView),
 *   3. baru inflate layout yang berisi WebView.
 */
class AccountWebActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private lateinit var repository: AccountRepository
    private lateinit var drawerPanel: View
    private lateinit var drawerScrim: View
    private var accountId: String = ""
    private var accountName: String = ""
    private var privateMode: Boolean = false
    private var drawerOpen = false
    // ViewModel Pengaturan untuk overlay di halaman ini (proses WebView).
    private val settingsViewModel: MainViewModel by viewModels()
    private var showSettings by mutableStateOf(false)
    private lateinit var settingsOverlay: ComposeView
    // Geseran jam JavaScript (ms) supaya halaman mengikuti zona waktu
    // pilihan, bukan zona waktu sistem HP. 0 = sama dengan sistem.
    private var tzShiftMs: Long = 0
    private var tzOffsetMin: Int = 0

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        accountId = intent.getStringExtra(EXTRA_ACCOUNT_ID).orEmpty()
        accountName = intent.getStringExtra(EXTRA_ACCOUNT_NAME).orEmpty()
        if (accountId.isBlank()) {
            Toast.makeText(this, getString(R.string.account_not_found), Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        repository = AccountRepository(this@AccountWebActivity)

        // Zona waktu pilihan: hitung geseran terhadap zona waktu sistem
        // HP. Dipakai shim Date di WebView (lihat injectTimezoneShift).
        runCatching {
            val zone = ZoneId.of(runBlocking { repository.settings() }.timezone)
            val now = Instant.now()
            val targetOffsetMs = zone.rules.getOffset(now).totalSeconds * 1000L
            val deviceOffsetMs =
                ZoneId.systemDefault().rules.getOffset(now).totalSeconds * 1000L
            tzShiftMs = targetOffsetMs - deviceOffsetMs
            tzOffsetMin = zone.rules.getOffset(now).totalSeconds / 60
        }

        // Mode browsing akun ini (Normal/Private) dari DataStore.
        // runBlocking di sini aman: DataStore read pertama cepat (file kecil),
        // dan suffix WebView harus diputuskan sebelum WebView pertama dibuat.
        // runCatching: baca dari proses WebView tidak boleh menggagalkan login.
        privateMode = runCatching {
            runBlocking {
                repository.accounts().firstOrNull { it.id == accountId }
                    ?.browsingMode == "private"
            }
        }.getOrDefault(false)

        // LANGKAH ISOLASI (2): suffix direktori data untuk akun ini.
        // Bila proses ini sudah pernah memakai suffix lain, panggilannya
        // melempar IllegalStateException — itu tanda prosesnya tidak bersih.
        try {
            WebView.setDataDirectorySuffix(WebViewHelper.dataDirectorySuffix(accountId))
        } catch (e: IllegalStateException) {
            Toast.makeText(
                this,
                getString(R.string.webview_busy),
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        setContentView(R.layout.activity_web)

        drawerPanel = findViewById(R.id.drawer_panel)
        drawerScrim = findViewById(R.id.drawer_scrim)
        settingsOverlay = findViewById(R.id.settings_overlay)
        settingsOverlay.setContent {
            val settings by settingsViewModel.settings.collectAsState()
            // Notifikasi perubahan pengaturan tampil sebagai Toast agar
            // muncul DI DEPAN overlay, bukan tertutup di belakangnya.
            val settingsMessage = settingsViewModel.message
            val overlayContext = LocalContext.current
            LaunchedEffect(settingsMessage) {
                if (settingsMessage != null) {
                    Toast.makeText(
                        overlayContext,
                        settingsMessage,
                        Toast.LENGTH_SHORT
                    ).show()
                    settingsViewModel.clearMessage()
                }
            }
            MultiMuseTheme(
                themeColor = settings.themeColor,
                darkTheme = resolveDarkTheme(settings.themeMode)
            ) {
                // Tema kaca hanya untuk mode terang; mode gelap tetap seperti semula.
                val glass = useGlassTheme()
                if (showSettings) {
                    Dialog(onDismissRequest = { hideSettingsOverlay() }) {
                        Surface(
                            shape = if (glass) RoundedCornerShape(24.dp)
                            else RoundedCornerShape(20.dp),
                            color = if (glass) GlassSurface
                            else MaterialTheme.colorScheme.surface,
                            border = if (glass) BorderStroke(1.dp, GlassBorder) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.92f)
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 16.dp,
                                            top = 8.dp,
                                            end = 8.dp
                                        )
                                ) {
                                    Text(
                                        stringResource(R.string.settings),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { hideSettingsOverlay() }) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = stringResource(R.string.action_close)
                                        )
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    SettingsScreen(
                                        viewModel = settingsViewModel,
                                        showTitle = false,
                                        onRecreate = { recreate() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        // Drawer mulai tersembunyi di luar layar kiri (tetap ter-layout agar
        // lebarnya diketahui saat pertama dibuka).
        drawerPanel.post { drawerPanel.translationX = -drawerPanel.width.toFloat() }
        drawerScrim.setOnClickListener { setDrawer(false) }
        findViewById<Button>(R.id.drawer_btn_close).setOnClickListener { setDrawer(false) }

        findViewById<TextView>(R.id.web_account_title).text = accountName
        findViewById<TextView>(R.id.web_tab_pill).text = "$accountName · muse.ai"
        findViewById<Button>(R.id.web_btn_menu).setOnClickListener {
            setDrawer(!drawerOpen)
        }
        findViewById<Button>(R.id.web_btn_back).setOnClickListener {
            if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        }
        findViewById<Button>(R.id.web_btn_forward).setOnClickListener {
            if (::webView.isInitialized && webView.canGoForward()) webView.goForward()
        }
        findViewById<Button>(R.id.web_btn_reload).setOnClickListener {
            webView.reload()
        }

        // Aksi cepat di drawer.
        findViewById<Button>(R.id.drawer_btn_add).setOnClickListener {
            // Akun baru dibuat lalu kembali ke daftar akun — WebView-nya
            // TIDAK langsung dibuka; pengguna memilih sendiri dari daftar.
            val account = runCatching {
                runBlocking { repository.addAccount() }
            }.getOrNull()
            if (account != null) {
                finish()
            } else {
                Toast.makeText(
                    this,
                    getString(R.string.msg_account_add_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        findViewById<Button>(R.id.drawer_btn_home).setOnClickListener {
            // Kembali ke halaman depan aplikasi (daftar akun).
            finish()
        }
        findViewById<Button>(R.id.drawer_btn_reload).setOnClickListener {
            // Refresh halaman yang sedang dibuka.
            setDrawer(false)
            webView.reload()
        }
        findViewById<Button>(R.id.drawer_btn_settings).setOnClickListener {
            // Pengaturan tampil sebagai OVERLAY di atas WebView — tidak
            // kembali ke halaman depan aplikasi.
            setDrawer(false)
            showSettingsOverlay()
        }
        findViewById<Button>(R.id.drawer_btn_ip).setOnClickListener {
            openMain("ip_check")
        }

        webView = findViewById(R.id.webview)
        WebViewHelper.configure(webView, privateMode = privateMode)
        webView.webViewClient = object : WebViewClient() {
            // Biarkan semua navigasi tetap di dalam WebView ini.
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: android.webkit.WebResourceRequest?
            ): Boolean = false

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                injectTimezoneShift(view)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                injectTimezoneShift(view)
                findViewById<Button>(R.id.web_btn_back).isEnabled =
                    view?.canGoBack() == true
                findViewById<Button>(R.id.web_btn_forward).isEnabled =
                    view?.canGoForward() == true
            }
        }
        webView.webChromeClient = WebChromeClient()
        webView.loadUrl(WebViewHelper.MUSE_HOME_URL)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    showSettings -> hideSettingsOverlay()
                    drawerOpen -> setDrawer(false)
                    ::webView.isInitialized && webView.canGoBack() -> webView.goBack()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    /** Tampilkan / sembunyikan menu navigasi dengan animasi geser. */
    /** Tampilkan overlay Pengaturan di atas WebView. */
    private fun showSettingsOverlay() {
        showSettings = true
        settingsOverlay.visibility = View.VISIBLE
    }

    /** Sembunyikan overlay Pengaturan dan kembalikan halaman WebView. */
    private fun hideSettingsOverlay() {
        showSettings = false
        settingsOverlay.visibility = View.GONE
    }

    private fun setDrawer(open: Boolean) {
        drawerOpen = open
        if (open) {
            drawerScrim.visibility = View.VISIBLE
            drawerPanel.animate().translationX(0f).setDuration(200).start()
        } else {
            drawerScrim.visibility = View.GONE
            drawerPanel.animate().translationX(-drawerPanel.width.toFloat())
                .setDuration(200).start()
        }
    }

    /** Pindah ke WebView akun lain (proses akun ini lalu dimatikan). */
    private fun openAccount(account: Account) {
        startActivity(
            createIntent(this, account.id, account.name, account.slot)
        )
        finish()
    }

    /** Kembali ke MainActivity dan minta tampilkan layar tertentu. */
    private fun openMain(screen: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_SCREEN, screen)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
        finish()
    }

    /**
     * Suntikkan shim Date supaya jam JavaScript di halaman mengikuti zona
     * waktu pilihan di Pengaturan, bukan zona waktu sistem HP.
     *
     * Cara kerja: setiap Date yang dibuat halaman digeser sebesar
     * [tzShiftMs], sehingga getHours()/toString()/toLocaleDateString()
     * menampilkan waktu lokal zona pilihan; getTimezoneOffset() juga
     * dilaporkan sesuai zona pilihan. Bila zona pilihan sama dengan
     * sistem (geseran 0), tidak ada yang disuntikkan.
     *
     * Batasan jujur: ini shim di level JavaScript. Bagian halaman yang
     * memformat tanggal lewat Intl.DateTimeFormat/toLocaleString tetap
     * memakai zona waktu sistem, dan stempel waktu absolut (getTime/
     * Date.now) ikut bergeser sebesar selisih zona. Bila shim gagal
     * (mis. halaman memblokir evaluasi), halaman tetap berjalan normal
     * dengan zona waktu sistem.
     */
    private fun injectTimezoneShift(view: WebView?) {
        if (tzShiftMs == 0L || view == null) return
        view.evaluateJavascript(timezoneShiftJs(tzShiftMs, tzOffsetMin), null)
    }

    private fun timezoneShiftJs(shiftMs: Long, targetOffsetMin: Int): String = """
        (function(){
          try {
            if (window.__multimuseTzShiftMs === $shiftMs) return;
            window.__multimuseTzShiftMs = $shiftMs;
            var SHIFT_MS = $shiftMs;
            var TARGET_OFFSET_MIN = $targetOffsetMin;
            var OrigDate = window.Date;
            var origNow = OrigDate.now;
            var origParse = OrigDate.parse;
            var origUTC = OrigDate.UTC;
            function ShiftedDate(){
              var d;
              if (arguments.length === 0) {
                d = new OrigDate(origNow() + SHIFT_MS);
              } else if (arguments.length === 1) {
                var a = arguments[0];
                if (typeof a === 'string') {
                  var t = origParse(a);
                  d = new OrigDate(isNaN(t) ? t : t + SHIFT_MS);
                } else {
                  d = new OrigDate((typeof a === 'number' && !isNaN(a)) ? a + SHIFT_MS : a);
                }
              } else {
                d = new OrigDate(arguments[0], arguments[1], arguments[2] || 0, arguments[3] || 0, arguments[4] || 0, arguments[5] || 0, arguments[6] || 0);
                d = new OrigDate(d.getTime() + SHIFT_MS);
              }
              return d;
            }
            ShiftedDate.prototype = OrigDate.prototype;
            ShiftedDate.now = function(){ return origNow() + SHIFT_MS; };
            ShiftedDate.parse = function(s){ var t = origParse(s); return isNaN(t) ? t : t + SHIFT_MS; };
            ShiftedDate.UTC = origUTC;
            OrigDate.prototype.getTimezoneOffset = function(){ return -TARGET_OFFSET_MIN; };
            window.Date = ShiftedDate;
          } catch (e) { /* shim gagal: halaman tetap pakai zona waktu sistem */ }
        })();
    """.trimIndent()

    override fun onDestroy() {
        // LANGKAH ISOLASI (3): saat Activity di-finish (pindah/tutup akun),
        // matikan proses WebView ini. Peluncuran akun berikutnya jadi selalu
        // start dari proses bersih dan bisa memakai suffix akun yang baru.
        // Tidak dilakukan saat rotasi layar (isFinishing == false).
        if (isFinishing && ::webView.isInitialized) {
            runCatching {
                webView.stopLoading()
                // Mode Private: jangan sisakan sesi — hapus cookie + cache
                // akun ini sebelum proses dimatikan.
                if (privateMode) {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    webView.clearCache(true)
                }
                (webView.parent as? android.view.ViewGroup)?.removeView(webView)
                webView.destroy()
            }
            Process.killProcess(Process.myPid())
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_ACCOUNT_ID = "account_id"
        const val EXTRA_ACCOUNT_NAME = "account_name"

        /** Intent untuk membuka akun lewat slot prosesnya (lihat Manifest). */
        fun createIntent(context: Context, accountId: String, accountName: String, slot: Int): Intent {
            // Nama alias di Manifest: ".WebViewSlot1" .. ".WebViewSlot4".
            val aliasClass = "${context.packageName}.WebViewSlot$slot"
            return Intent().apply {
                setClassName(context.packageName, aliasClass)
                putExtra(EXTRA_ACCOUNT_ID, accountId)
                putExtra(EXTRA_ACCOUNT_NAME, accountName)
            }
        }
    }
}
