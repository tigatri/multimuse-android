package com.multimuse.app.web

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import com.multimuse.app.data.Account
import java.io.File

/**
 * Utilitas WebView + inti isolasi per akun.
 *
 * CARA KERJA ISOLASI (tiga lapis):
 *  1. PROSES TERPISAH — WebView akun berjalan di proses :webview_N
 *     (lihat AndroidManifest: AccountWebActivity + activity-alias
 *     WebViewSlot1..4). Proses ini terpisah dari proses utama aplikasi.
 *  2. DATA DIRECTORY SUFFIX — sebelum WebView pertama dibuat di proses
 *     itu, AccountWebActivity memanggil
 *     WebView.setDataDirectorySuffix(suffixAkun). Semua data WebView
 *     (cookie, cache HTTP, localStorage, IndexedDB, database) lalu
 *     disimpan di direktori "app_webview_<suffix>" milik akun itu saja.
 *     Akun lain memakai suffix berbeda -> data tidak tercampur.
 *  3. PROSES DIDAUR ULANG — suffix hanya boleh di-set SATU kali per
 *     proses. Karena itu saat Activity WebView di-finish (pindah akun /
 *     tutup), prosesnya dimatikan (AccountWebActivity.onDestroy).
 *     Peluncuran akun berikutnya selalu start dari proses bersih.
 *
 * BATASAN (jujur, lihat juga README):
 *  - Nama proses di Manifest statis: tidak bisa ada proses
 *    ":webview_<idAkun>" yang dibuat dinamis. Slot 1..4 adalah kompromi
 *    yang benar-benar bisa di-build; suffix-lah yang menjamin isolasi
 *    datanya, bukan nama prosesnya.
 *  - CookieManager adalah singleton per proses — tapi karena tiap proses
 *    hanya melayani SATU akun dalam satu waktu, ini aman.
 *  - Cache: WebView memakai direktori datanya sendiri untuk cache; tidak
 *    ada API publik untuk memindah cache WebView ke folder lain.
 */
object WebViewHelper {

    const val MUSE_HOME_URL = "https://muse.ai"

    /** Suffix direktori data WebView untuk sebuah akun (huruf/angka saja). */
    fun dataDirectorySuffix(accountId: String): String {
        val clean = accountId.filter { it.isLetterOrDigit() }.take(24)
        return "acc$clean"
    }

    fun dataDirectorySuffix(account: Account): String =
        dataDirectorySuffix(account.id)

    /**
     * Terapkan pengaturan WebView standar untuk login muse.ai.
     *
     * @param privateMode Bila true (mode Private akun): jangan simpan cache
     *   HTTP (LOAD_NO_CACHE). Cookie sesi tetap dipakai selama Activity
     *   hidup, tapi dihapus saat akun ditutup (lihat AccountWebActivity).
     */
    fun configure(webView: WebView, privateMode: Boolean = false) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = if (privateMode) WebSettings.LOAD_NO_CACHE
            else WebSettings.LOAD_DEFAULT
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            // Login modern butuh ini; tanpa JavaScript + DOM storage,
            // halaman login muse.ai tidak berfungsi.
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
    }

    /**
     * Hapus data WebView milik satu akun (dipanggil saat akun dihapus).
     * Best-effort: direktori "app_webview_<suffix>" dihapus; cookie juga
     * dihapus lewat CookieManager (hanya berlaku di proses pemanggil).
     */
    fun clearAccountWebData(context: Context, account: Account) {
        runCatching {
            val appData = context.applicationInfo.dataDir
            val webViewDir = File(appData, "app_webview_" + dataDirectorySuffix(account))
            if (webViewDir.exists()) webViewDir.deleteRecursively()
            val cacheDir = File(context.cacheDir, "webview_" + dataDirectorySuffix(account))
            if (cacheDir.exists()) cacheDir.deleteRecursively()
        }
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }
}
