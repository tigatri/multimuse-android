package com.multimuse.app.web

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.os.Process
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.multimuse.app.R
import com.multimuse.app.data.Account
import com.multimuse.app.data.AccountRepository
import com.multimuse.app.data.LocaleHelper
import com.multimuse.app.ui.MainViewModel
import com.multimuse.app.ui.SettingsScreen
import com.multimuse.app.ui.theme.ExpressiveDialogShape
import com.multimuse.app.ui.theme.MultiMuseTheme
import com.multimuse.app.ui.theme.resolveDarkTheme
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.system.exitProcess

/**
 * Activity WebView untuk SATU akun.
 *
 * Dijalankan di proses :webview_N (lewat activity-alias WebViewSlotN di
 * Manifest) dan HANYA menampilkan akun yang dikirim lewat Intent.
 * Login dilakukan pengguna sendiri di halaman muse.ai asli — aplikasi
 * tidak pernah meminta, membaca, atau menyimpan kredensial.
 *
 * Menu navigasi (drawer) PERSISTEN di kiri halaman WebView ini: selalu
 * tampil — diperluas 280dp (ikon + label) atau diminimalkan jadi rel
 * ikon 76dp — dan konten (bar atas + WebView) mengambil sisa lebar.
 * Tombol ☰ di bar atas dan chevron di kepala drawer adalah saklar
 * perluas/minimalkan, bukan buka/tutup. Isi drawer: Akun (daftar akun +
 * Tambah Akun), Muse Home, Pengaturan, Keluar. Halaman di-reload dengan
 * menarik layar ke bawah (pull-to-refresh).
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
    private lateinit var drawerHeader: LinearLayout
    private lateinit var drawerTitleTexts: LinearLayout
    private lateinit var drawerChevron: Button
    private lateinit var drawerQuickActionsLabel: TextView
    private lateinit var drawerAccountsLabel: TextView
    private lateinit var drawerHomeLabel: TextView
    private lateinit var drawerSettingsLabel: TextView
    private lateinit var drawerExitLabel: TextView
    private var accountId: String = ""
    private var accountName: String = ""
    private var privateMode: Boolean = false
    // Drawer persisten: tidak pernah hilang total — paling kecil adalah
    // rel ikon 76dp. Lebar harus sama dengan halaman awal (lihat
    // ExpressiveDrawerExpandedWidth / ExpressiveDrawerRailWidth).
    private var drawerExpanded = false
    private var drawerWidthAnimator: ValueAnimator? = null
    // Daftar akun di dalam drawer: expand/collapse lewat baris "Akun".
    private lateinit var accountsContainer: LinearLayout
    private lateinit var accountsChevron: TextView
    private var accountsExpanded = false
    // Penanda agar destroyWebView() aman dipanggil dua kali.
    private var webViewDestroyed = false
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
        drawerHeader = findViewById(R.id.drawer_header)
        drawerTitleTexts = findViewById(R.id.drawer_title_texts)
        drawerChevron = findViewById(R.id.drawer_btn_chevron)
        drawerQuickActionsLabel = findViewById(R.id.drawer_quick_actions_label)
        drawerAccountsLabel = findViewById(R.id.drawer_btn_accounts_label)
        drawerHomeLabel = findViewById(R.id.drawer_btn_home_label)
        drawerSettingsLabel = findViewById(R.id.drawer_btn_settings_label)
        drawerExitLabel = findViewById(R.id.drawer_btn_exit_label)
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
                if (showSettings) {
                    Dialog(onDismissRequest = { hideSettingsOverlay() }) {
                        Surface(
                            shape = ExpressiveDialogShape,
                            color = MaterialTheme.colorScheme.surface,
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
                                        style = MaterialTheme.typography.displaySmall,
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
        // Drawer persisten: default mengikuti lebar layar (>= 600dp
        // diperluas, HP diminimalkan jadi rel ikon) — sama seperti
        // halaman awal. Lebar awal dipasang tanpa animasi.
        drawerExpanded = resources.configuration.screenWidthDp >= 600
        drawerPanel.layoutParams.width = dp(if (drawerExpanded) 280 else 76)
        updateDrawerViews()
        // Chevron di kepala drawer = saklar perluas/minimalkan.
        drawerChevron.setOnClickListener { setDrawerExpanded(!drawerExpanded) }

        findViewById<TextView>(R.id.web_account_title).text = accountName
        findViewById<TextView>(R.id.web_tab_pill).text = "$accountName · muse.ai"
        // Tombol ☰ di bar atas = saklar perluas/minimalkan drawer.
        findViewById<Button>(R.id.web_btn_menu).setOnClickListener {
            setDrawerExpanded(!drawerExpanded)
        }

        // Daftar akun di dalam drawer.
        accountsContainer = findViewById(R.id.drawer_accounts_container)
        accountsChevron = findViewById(R.id.drawer_accounts_chevron)
        findViewById<View>(R.id.drawer_btn_accounts).setOnClickListener {
            toggleAccountsSection()
        }

        // Aksi cepat di drawer.
        findViewById<View>(R.id.drawer_btn_home).setOnClickListener {
            // Kembali ke halaman depan aplikasi (daftar akun).
            finish()
        }
        findViewById<View>(R.id.drawer_btn_settings).setOnClickListener {
            // Pengaturan tampil sebagai OVERLAY di atas WebView — tidak
            // kembali ke halaman depan aplikasi. Drawer tetap tampil.
            showSettingsOverlay()
        }
        findViewById<View>(R.id.drawer_btn_exit).setOnClickListener {
            // Keluar dari aplikasi: bersihkan WebView (termasuk cookie
            // mode Private), tutup semua activity, lalu matikan proses
            // WebView ini. MainActivity ikut tertutup karena satu task;
            // proses utama yang tersisa kosong tanpa activity.
            destroyWebView()
            finishAffinity()
            exitProcess(0)
        }

        webView = findViewById(R.id.webview)
        WebViewHelper.configure(webView, privateMode = privateMode)
        // Pull-to-refresh: tarik layar ke bawah me-reload halaman.
        // SwipeRefreshLayout hanya memicu saat halaman sudah di posisi
        // paling atas (canScrollVertically), jadi scroll normal halaman
        // tidak terganggu.
        val swipeRefresh = findViewById<SwipeRefreshLayout>(R.id.swipe_refresh)
        swipeRefresh.setColorSchemeResources(R.color.expressive_primary)
        swipeRefresh.setOnRefreshListener {
            if (::webView.isInitialized) webView.reload()
        }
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
                // Halaman selesai dimuat: hentikan indikator refresh.
                swipeRefresh.isRefreshing = false
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                // Halaman utama gagal dimuat: hentikan indikator refresh
                // supaya tidak berputar selamanya.
                if (request?.isForMainFrame == true) {
                    swipeRefresh.isRefreshing = false
                }
            }
        }
        webView.webChromeClient = WebChromeClient()
        webView.loadUrl(WebViewHelper.MUSE_HOME_URL)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    showSettings -> hideSettingsOverlay()
                    ::webView.isInitialized && webView.canGoBack() -> webView.goBack()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    /** Perluas/minimalkan drawer persisten dengan animasi lebar. */
    private fun setDrawerExpanded(expanded: Boolean) {
        if (drawerExpanded == expanded) return
        drawerExpanded = expanded
        updateDrawerViews()
        val target = dp(if (expanded) 280 else 76)
        val params = drawerPanel.layoutParams
        val start = params.width
        if (start == target) return
        drawerWidthAnimator?.cancel()
        drawerWidthAnimator = ValueAnimator.ofInt(start, target).apply {
            duration = 200
            addUpdateListener { anim ->
                drawerPanel.layoutParams.width = anim.animatedValue as Int
                drawerPanel.requestLayout()
            }
            start()
        }
    }

    /**
     * Sesuaikan isi drawer dengan keadaannya: diperluas = ikon + label
     * lengkap; diminimalkan = rel ikon saja (label disembunyikan, kepala
     * drawer ditumpuk vertikal, daftar akun jadi deretan avatar).
     */
    private fun updateDrawerViews() {
        val expanded = drawerExpanded
        // Logo 56dp butuh ruang: rel 76dp hanya muat padding horizontal 8dp.
        drawerPanel.setPadding(dp(if (expanded) 12 else 8), dp(12), dp(if (expanded) 12 else 8), dp(12))
        drawerHeader.orientation =
            if (expanded) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        drawerHeader.gravity =
            if (expanded) Gravity.CENTER_VERTICAL else Gravity.CENTER_HORIZONTAL
        drawerTitleTexts.visibility = if (expanded) View.VISIBLE else View.GONE
        drawerChevron.text = if (expanded) "‹" else "›"
        drawerChevron.contentDescription = getString(
            if (expanded) R.string.drawer_collapse else R.string.drawer_expand
        )
        drawerQuickActionsLabel.visibility = if (expanded) View.VISIBLE else View.GONE
        drawerAccountsLabel.visibility = if (expanded) View.VISIBLE else View.GONE
        drawerHomeLabel.visibility = if (expanded) View.VISIBLE else View.GONE
        drawerSettingsLabel.visibility = if (expanded) View.VISIBLE else View.GONE
        drawerExitLabel.visibility = if (expanded) View.VISIBLE else View.GONE
        // Daftar akun: diperluas menjorok 52dp, rel ikon tanpa jorokan.
        accountsContainer.setPadding(dp(if (expanded) 52 else 0), 0, 0, 0)
        // Daftar akun bisa berubah selagi drawer diminimalkan (mis. akun
        // baru ditambah dari layar utama) — gambar ulang bila sedang dibuka.
        if (accountsExpanded) refreshDrawerAccounts()
    }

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

    /** Expand/collapse daftar akun di dalam drawer. */
    private fun toggleAccountsSection() {
        accountsExpanded = !accountsExpanded
        accountsChevron.text = if (accountsExpanded) "▾" else "▸"
        accountsContainer.visibility = if (accountsExpanded) View.VISIBLE else View.GONE
        if (accountsExpanded) refreshDrawerAccounts()
    }

    // Warna chip avatar akun, digilir per akun (sama urutannya dengan
    // AvatarColors di tema Expressive Compose).
    private val avatarChips = listOf(
        R.drawable.drawer_chip_green to R.color.chip_green_icon,
        R.drawable.drawer_chip_blue to R.color.chip_blue_icon,
        R.drawable.drawer_chip_orange to R.color.chip_orange_icon,
        R.drawable.drawer_chip_purple to R.color.chip_purple_icon,
        R.drawable.drawer_chip_teal to R.color.chip_teal_icon
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    /**
     * Isi daftar akun di dalam drawer dari DataStore — sumber yang sama
     * dengan MainViewModel (repository.accounts()). Akun yang sedang aktif
     * ditandai centang + sorotan; ketuk baris akun lain = pindah ke
     * WebView akun itu lewat [openAccount] (mekanisme switch yang sudah
     * ada). Baris terakhir "+ Tambah Akun" memakai alur tambah akun lama
     * dari drawer ini. Saat drawer diminimalkan, daftar jadi deretan
     * avatar huruf saja (tetap bisa diketuk) dan "+ Tambah Akun" jadi
     * ikon "+" saja.
     */
    private fun refreshDrawerAccounts() {
        lifecycleScope.launch {
            val list = runCatching { repository.accounts() }.getOrDefault(emptyList())
            val minimized = !drawerExpanded
            accountsContainer.removeAllViews()
            list.forEachIndexed { index, account ->
                val isActive = account.id == accountId
                val (chipBg, chipIcon) = avatarChips[index % avatarChips.size]
                val row = LinearLayout(this@AccountWebActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dp(48)
                    )
                    isClickable = true
                    isFocusable = true
                    setPadding(dp(8), 0, dp(8), 0)
                    // Efek sentuh (ripple) standar.
                    val outValue = TypedValue()
                    theme.resolveAttribute(
                        android.R.attr.selectableItemBackground, outValue, true
                    )
                    foreground = getDrawable(outValue.resourceId)
                    if (isActive) {
                        setBackgroundResource(R.drawable.drawer_row_active_background)
                    }
                    // Nama akun sebagai deskripsi aksesibilitas (khususnya
                    // saat diminimalkan, saat nama tidak terlihat).
                    contentDescription = account.name
                    setOnClickListener {
                        // Drawer persisten: tidak menutup sendiri. Ketuk
                        // akun aktif tidak melakukan apa-apa.
                        if (!isActive) openAccount(account)
                    }
                }
                val avatar = TextView(this@AccountWebActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                    setBackgroundResource(chipBg)
                    gravity = android.view.Gravity.CENTER
                    text = account.name.firstOrNull()?.uppercase().orEmpty()
                    textSize = 16f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(getColor(chipIcon))
                }
                row.addView(avatar)
                if (!minimized) {
                    val name = TextView(this@AccountWebActivity).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                        )
                        setPadding(dp(12), 0, 0, 0)
                        text = account.name
                        textSize = 15f
                        setTextColor(getColor(R.color.expressive_on_surface))
                        if (isActive) typeface = Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    }
                    row.addView(name)
                    if (isActive) {
                        val check = TextView(this@AccountWebActivity).apply {
                            text = "✓"
                            textSize = 16f
                            typeface = Typeface.DEFAULT_BOLD
                            setTextColor(getColor(R.color.expressive_primary))
                        }
                        row.addView(check)
                    }
                }
                accountsContainer.addView(row)
            }
            // Baris "+ Tambah Akun" di bawah daftar.
            val addRow = LinearLayout(this@AccountWebActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(48)
                )
                isClickable = true
                isFocusable = true
                setPadding(dp(8), 0, dp(8), 0)
                val outValue = TypedValue()
                theme.resolveAttribute(
                    android.R.attr.selectableItemBackground, outValue, true
                )
                foreground = getDrawable(outValue.resourceId)
                contentDescription = getString(R.string.drawer_add_account)
                setOnClickListener { addAccountFromDrawer() }
            }
            val addIcon = ImageView(this@AccountWebActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                setBackgroundResource(R.drawable.drawer_chip_green)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setImageResource(R.drawable.ic_add)
                setColorFilter(getColor(R.color.chip_green_icon))
            }
            addRow.addView(addIcon)
            if (!minimized) {
                val addLabel = TextView(this@AccountWebActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
                    )
                    setPadding(dp(12), 0, 0, 0)
                    setText(R.string.drawer_add_account)
                    textSize = 15f
                    setTextColor(getColor(R.color.expressive_on_surface))
                }
                addRow.addView(addLabel)
            }
            accountsContainer.addView(addRow)
        }
    }

    /**
     * Alur tambah akun lama dari drawer WebView: akun baru dibuat lalu
     * kembali ke daftar akun — WebView-nya TIDAK langsung dibuka;
     * pengguna memilih sendiri dari daftar.
     */
    private fun addAccountFromDrawer() {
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

    /** Pindah ke WebView akun lain (proses akun ini lalu dimatikan). */
    private fun openAccount(account: Account) {
        startActivity(
            createIntent(this, account.id, account.name, account.slot)
        )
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

    /** Hancurkan WebView + bersihkan sesi Private. Dipakai onDestroy dan
     *  saat Keluar dari aplikasi; aman dipanggil dua kali. */
    private fun destroyWebView() {
        if (webViewDestroyed || !::webView.isInitialized) return
        webViewDestroyed = true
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
    }

    override fun onDestroy() {
        // LANGKAH ISOLASI (3): saat Activity di-finish (pindah/tutup akun),
        // matikan proses WebView ini. Peluncuran akun berikutnya jadi selalu
        // start dari proses bersih dan bisa memakai suffix akun yang baru.
        // Tidak dilakukan saat rotasi layar (isFinishing == false).
        if (isFinishing && ::webView.isInitialized) {
            destroyWebView()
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
