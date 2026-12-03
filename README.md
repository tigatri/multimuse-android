# MultiMuse — Aplikasi Android Multi-Akun untuk muse.ai

Aplikasi Android (Kotlin, Material 3) untuk login **muse.ai** dengan banyak akun.
Tiap akun dibuka di WebView-nya sendiri dan — ini intinya — **cookie, cache,
localStorage, dan data WebView tiap akun terpisah**.

> **Bukan jalan pintas login.** Login berjalan lewat WebView ke muse.ai asli
> dan pengguna memasukkan kredensialnya sendiri di halaman muse.ai.
> Aplikasi ini tidak pernah meminta, membaca, atau menyimpan password/token.
> Aplikasi ini juga **tidak bisa melewati pemblokiran** muse.ai — bila
> muse.ai tidak bisa dibuka dari jaringan/perangkat, WebView akan menampilkan
> hal yang sama seperti browser biasa.

## Fitur

- **Daftar akun** di drawer/sidebar ala replika web MultiMuse (lavender):
  nama default **"Muse"**, **"Muse 2"**, dst., bisa di-rename.
- **Add Account**, **pindah antar akun**, **hapus akun** (minimal 1 akun tersisa).
- **Muse Home** dan **Reload Page** per akun.
- **Pengaturan lengkap (3 tab, ala aplikasi muse.ai)**: buka lewat ikon roda
  gigi — semua tersimpan di DataStore dan tetap ada setelah restart:
  - **Tab Umum**: nama akun default, **bahasa** (Indonesia / English,
    langsung diterapkan), **warna tema** (Biru/Ungu/Hijau/Oranye) + mode
    **Terang / Gelap / Sistem** (langsung diterapkan).
  - **Tab Browser**: proxy (host + port), **Check IP** (IP, bendera + negara,
    kota, wilayah, ISP, latensi, kesimpulan proxy bekerja/tidak),
    **mode Normal / Private per akun**, **Hapus Cookie** akun aktif
    (dengan konfirmasi).
  - **Tab Kontrol Data**: **Import Data**, **Ekspor Data** (backup JSON),
    **Atur Ulang Aplikasi** (reset ke satu akun "Muse" + pengaturan
    default, dengan konfirmasi).
- **Cek IP Saya**: menampilkan IP publik + negara/kota/ISP untuk koneksi
  langsung dan lewat proxy, plus kesimpulan apakah proxy bekerja
  (sumber: `https://ipwho.is/`, gratis, tanpa kunci).
- **Mode Private per akun**: WebView tanpa cache (LOAD_NO_CACHE) dan cookie
  dihapus saat akun ditutup — diatur di Pengaturan > tab Browser.
- **Penyimpanan persisten**: daftar akun + pengaturan disimpan di
  **DataStore Preferences** (JSON), tetap ada setelah aplikasi ditutup.

## Cara build

### Android Studio (disarankan)

1. Buka Android Studio → **Open** → pilih folder proyek ini.
2. Biarkan Gradle sync selesai (butuh internet untuk mengunduh AGP 8.5.2,
   Kotlin 2.0.20, dan dependensi Compose/Material 3).
3. Sambungkan HP Android (USB debugging) atau jalankan emulator (API 28+).
4. Klik **Run ▶** (atau `Shift+F10`).

### Terminal

```bash
./gradlew installDebug
# atau: ./gradlew assembleDebug   -> APK di app/build/outputs/apk/debug/
```

Persyaratan: JDK 17, Android SDK dengan `compileSdk 34` (Android 14),
`minSdk 28` (Android 9 — syarat `WebView.setDataDirectorySuffix`).

## Isolasi per akun — cara kerja

Tiga lapis, semuanya dijelaskan juga di komentar kode (`web/WebViewHelper.kt`,
`web/AccountWebActivity.kt`, `AndroidManifest.xml`):

### 1. Proses terpisah
`AccountWebActivity` (yang berisi WebView) berjalan di proses `:webview_N`,
terpisah dari proses utama aplikasi. Nama proses di Manifest bersifat
**statis** — Android tidak bisa membuat proses `:webview_<idAkun>` secara
dinamis. Karena itu dipakai **activity-alias sebagai slot proses**:
`WebViewSlot1..4` → `:webview_1` .. `:webview_4`. Tiap akun mendapat satu
slot saat dibuat (maks. 4 proses berbeda; akun ke-5+ mendaur ulang slot).

### 2. Data directory suffix (ini yang benar-benar mengisolasi data)
Sebelum WebView pertama dibuat di proses itu, Activity memanggil:

```kotlin
WebView.setDataDirectorySuffix("acc<idAkun>")
```

Sejak itu semua data WebView — **cookie, cache HTTP, localStorage,
IndexedDB, database** — disimpan di direktori `app_webview_acc<idAkun>`
milik akun itu saja. Akun lain memakai suffix berbeda, jadi datanya tidak
tercampur, meskipun dua akun kebetulan memakai slot proses yang sama
(di waktu yang berbeda).

### 3. Proses didaur ulang saat pindah akun
Suffix hanya boleh di-set **satu kali per proses**. Karena itu, saat
Activity WebView di-finish (pindah akun / tutup), `onDestroy()` memanggil
`Process.killProcess(Process.myPid())`. Peluncuran akun berikutnya selalu
start dari proses bersih dan bisa memakai suffix akun yang baru.
Rotasi layar tidak memicu ini (`isFinishing == false`).

Hanya **satu** WebView yang tampil dalam satu waktu — ini disengaja dan
sesuai cara pakai aplikasi (pengguna membuka satu akun, lalu pindah).

## Batasan — dibaca dulu sebelum menilai

1. **Proxy WebView.** Android WebView **tidak punya API publik** untuk
   mengatur proxy per aplikasi. Proxy yang disimpan di Pengaturan dipakai
   untuk pengecekan IP oleh aplikasi ini (request `ipwho.is` dilewatkan
   `java.net.Proxy`), dan hasilnya dibandingkan dengan IP langsung untuk
   membuktikan proxy bekerja. Traffic WebView sendiri mengikuti **proxy
   sistem perangkat** (Pengaturan → Wi-Fi → proxy). Jangan percaya aplikasi
   yang mengklaim bisa memaksa proxy ke WebView lewat API publik — caranya
   hanya lewat reflection yang tidak stabil (sengaja tidak dipakai di sini).
2. **Slot proses maks. 4.** Lihat § Isolasi di atas. Menambah slot berarti
   menambah `activity-alias` di Manifest — gampang, tapi tiap slot adalah
   proses yang bisa memakan RAM.
3. **CookieManager itu singleton per proses.** Aman di sini karena tiap
   proses hanya melayani satu akun dalam satu waktu (lihat lapis 3).
4. **Cache WebView tidak bisa dipindah manual.** Tidak ada API publik untuk
   mengatur folder cache WebView; cache mengikuti direktori data (suffix).
5. **Login tetap butuh muse.ai bisa dibuka.** Bila muse.ai diblokir di
   jaringan/perangkat, WebView menampilkan halaman blokir yang sama seperti
   browser — aplikasi ini tidak mengakali itu.
6. **Hapus akun = hapus data WebView akun itu** (direktori
   `app_webview_<suffix>` dihapus best-effort). Bila proses akun itu sedang
   berjalan, datanya terhapus saat proses berikutnya dimatikan.

## Struktur proyek

```
MultiMuse/
├── settings.gradle.kts
├── build.gradle.kts            # AGP 8.5.2, Kotlin 2.0.20
├── gradle.properties
├── gradle/wrapper/             # Gradle 8.7
├── gradlew / gradlew.bat
└── app/
    ├── build.gradle.kts        # minSdk 28, targetSdk 34, Compose + DataStore
    └── src/main/
        ├── AndroidManifest.xml # MainActivity + AccountWebActivity + 4 slot alias
        ├── java/com/multimuse/app/
        │   ├── MultiMuseApp.kt
        │   ├── MainActivity.kt          # proses utama (Compose)
        │   ├── data/
        │   │   ├── Account.kt           # model Account + AppSettings (JSON)
        │   │   ├── AccountRepository.kt # DataStore: akun, pengaturan, akun aktif
        │   │   ├── LocaleHelper.kt      # terapkan bahasa tersimpan (ID/EN)
        │   │   └── BackupManager.kt     # backup / import JSON
        │   ├── network/
        │   │   └── IpChecker.kt         # ipwho.is, langsung vs lewat proxy
        │   ├── web/
        │   │   ├── WebViewHelper.kt     # suffix, konfigurasi WebView, hapus data
        │   │   └── AccountWebActivity.kt# WebView per akun (proses :webview_N)
        │   └── ui/
        │       ├── MainViewModel.kt
        │       ├── MainScreen.kt        # drawer + daftar akun
        │       ├── SettingsScreen.kt    # pengaturan 3 tab (Umum/Browser/Data)
        │       ├── IpCheckScreen.kt     # cek IP + bendera/negara/kota/ISP
        │       └── theme/               # Color.kt, Theme.kt, Type.kt (Material 3)
        └── res/
            ├── values/                  # strings (ID), colors, themes
            ├── values-en/               # strings (English)
            ├── layout/activity_web.xml  # bar atas + WebView
            └── mipmap-anydpi-v26/       # ikon launcher adaptif
```

## Alur pakai

1. Buka aplikasi → akun **"Muse"** sudah ada. Ketuk akun → WebView terbuka
   di `https://muse.ai` → login seperti biasa di halaman muse.ai.
2. **Add Account** → akun **"Muse 2"** dibuat → ketuk untuk login akun kedua.
   Sesi akun pertama tetap tersimpan di direktorinya sendiri.
3. Pindah akun dari drawer; akun aktif berstatus **Active** (titik hijau),
   lainnya **Sleeping**.
4. **Pengaturan** (ikon roda gigi): 3 tab — Umum (nama default, bahasa,
   warna tema, Terang/Gelap), Browser (proxy, Check IP, mode Normal/Private,
   Hapus Cookie), Kontrol Data (backup `.json`, import backup lama, reset).
5. **Cek IP Saya**: bandingkan IP langsung vs IP lewat proxy.

## Privasi

- Tidak ada kredensial, token, atau kunci apa pun di dalam proyek ini.
- Backup JSON hanya berisi daftar akun (id, nama, slot) + pengaturan —
  tanpa password dan tanpa cookie.
- Data WebView (termasuk sesi login) hanya ada di perangkat, di direktori
  per akun, dan ikut terhapus saat akun dihapus.
