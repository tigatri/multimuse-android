package com.multimuse.app.web

import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Process
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.multimuse.app.R
import com.multimuse.app.data.Account
import com.multimuse.app.data.AccountRepository
import com.multimuse.app.data.LocaleHelper
import com.multimuse.app.ui.MainActivity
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
            val account = runCatching {
                runBlocking { repository.addAccount() }
            }.getOrNull()
            if (account != null) {
                openAccount(account)
            } else {
                Toast.makeText(
                    this,
                    getString(R.string.msg_account_add_failed),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        findViewById<Button>(R.id.drawer_btn_home).setOnClickListener {
            setDrawer(false)
            webView.loadUrl(WebViewHelper.MUSE_HOME_URL)
        }
        findViewById<Button>(R.id.drawer_btn_reload).setOnClickListener {
            setDrawer(false)
            webView.reload()
        }
        findViewById<Button>(R.id.drawer_btn_settings).setOnClickListener {
            openMain("settings")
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

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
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
    private fun setDrawer(open: Boolean) {
        drawerOpen = open
        if (open) {
            refreshDrawerAccounts()
            drawerScrim.visibility = View.VISIBLE
            drawerPanel.animate().translationX(0f).setDuration(200).start()
        } else {
            drawerScrim.visibility = View.GONE
            drawerPanel.animate().translationX(-drawerPanel.width.toFloat())
                .setDuration(200).start()
        }
    }

    /** Isi ulang daftar akun di drawer (status Aktif/Tidur ikut diperbarui). */
    private fun refreshDrawerAccounts() {
        val container = findViewById<LinearLayout>(R.id.drawer_accounts)
        container.removeAllViews()
        val accounts = runCatching { runBlocking { repository.accounts() } }
            .getOrDefault(emptyList())
        val activeId = runCatching { runBlocking { repository.activeAccountId() } }
            .getOrNull()
        for (account in accounts) {
            val isActive = account.id == activeId
            val row = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
                text = "${if (isActive) "●" else "○"}  ${account.name} — " +
                    getString(
                        if (isActive) R.string.status_active
                        else R.string.status_sleeping
                    )
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setTypeface(null, if (isActive) Typeface.BOLD else Typeface.NORMAL)
                setOnClickListener {
                    if (account.id == accountId) {
                        setDrawer(false)
                    } else {
                        openAccount(account)
                    }
                }
            }
            container.addView(row)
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
