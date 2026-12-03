package com.multimuse.app.web

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.multimuse.app.R
import com.multimuse.app.data.AccountRepository
import com.multimuse.app.data.LocaleHelper
import kotlinx.coroutines.runBlocking

/**
 * Activity WebView untuk SATU akun.
 *
 * Dijalankan di proses :webview_N (lewat activity-alias WebViewSlotN di
 * Manifest) dan HANYA menampilkan akun yang dikirim lewat Intent.
 * Login dilakukan pengguna sendiri di halaman muse.ai asli — aplikasi
 * tidak pernah meminta, membaca, atau menyimpan kredensial.
 *
 * Urutan penting di onCreate():
 *   1. baca accountId dari Intent,
 *   2. WebView.setDataDirectorySuffix() — HARUS sebelum WebView pertama
 *      dibuat di proses ini (sebelum setContentView),
 *   3. baru inflate layout yang berisi WebView.
 */
class AccountWebActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private var accountId: String = ""
    private var accountName: String = ""
    private var privateMode: Boolean = false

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

        // Mode browsing akun ini (Normal/Private) dari DataStore.
        // runBlocking di sini aman: DataStore read pertama cepat (file kecil),
        // dan suffix WebView harus diputuskan sebelum WebView pertama dibuat.
        // runCatching: baca dari proses WebView tidak boleh menggagalkan login.
        privateMode = runCatching {
            runBlocking {
                AccountRepository(this@AccountWebActivity)
                    .accounts().firstOrNull { it.id == accountId }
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

        findViewById<TextView>(R.id.web_account_title).text = accountName
        findViewById<TextView>(R.id.web_tab_pill).text = "$accountName · muse.ai"
        findViewById<Button>(R.id.web_btn_menu).setOnClickListener {
            // Kembali ke daftar akun / sidebar (MainActivity).
            finish()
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
                if (::webView.isInitialized && webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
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
