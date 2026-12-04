package com.multimuse.app.data

import org.json.JSONObject

/**
 * Satu akun Muse.
 *
 * @param id        UUID stabil akun — dipakai untuk suffix direktori WebView.
 * @param name      Nama tampil di sidebar ("Muse", "Muse 2", dst; bisa di-rename).
 * @param slot      Slot proses WebView (1..4) — lihat AndroidManifest dan README.
 * @param email     Email/nomor yang terakhir dipakai login (hanya untuk
 *                  ditampilkan kembali di form; kredensial TIDAK disimpan).
 * @param createdAt Waktu pembuatan (epoch ms).
 * @param browsingMode Mode browsing akun ini: "normal" atau "private".
 *                  Private = WebView tanpa cache dan cookie dihapus saat
 *                  akun ditutup (diatur di Pengaturan > tab Browser).
 */
data class Account(
    val id: String,
    val name: String,
    val slot: Int,
    val email: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val browsingMode: String = "normal"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("slot", slot)
        put("email", email)
        put("createdAt", createdAt)
        put("browsingMode", browsingMode)
    }

    companion object {
        fun fromJson(o: JSONObject): Account = Account(
            id = o.getString("id"),
            name = o.getString("name"),
            slot = o.optInt("slot", 1),
            email = o.optString("email", ""),
            createdAt = o.optLong("createdAt", 0L),
            browsingMode = o.optString("browsingMode", "normal")
                .takeIf { it == "private" } ?: "normal"
        )
    }
}

/**
 * Pengaturan aplikasi (tersimpan persisten di DataStore).
 *
 * @param language Bahasa antarmuka: "id" (Indonesia) atau "en" (English).
 * @param themeColor Warna tema: "blue" | "purple" | "green" | "orange".
 * @param themeMode Mode tampilan: "light" | "dark" | "system".
 */
data class AppSettings(
    val defaultAccountName: String = "Muse",
    val proxyEnabled: Boolean = false,
    val proxyHost: String = "",
    val proxyPort: Int = 8080,
    val language: String = "id",
    val themeColor: String = "purple",
    val themeMode: String = "system",
    val timezone: String = "Asia/Jakarta"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("defaultAccountName", defaultAccountName)
        put("proxyEnabled", proxyEnabled)
        put("proxyHost", proxyHost)
        put("proxyPort", proxyPort)
        put("language", language)
        put("themeColor", themeColor)
        put("themeMode", themeMode)
        put("timezone", timezone)
    }

    companion object {
        /** Pilihan zona waktu di Pengaturan > Umum. */
        val TIMEZONE_OPTIONS = listOf(
            "Asia/Jakarta", "Asia/Makassar", "Asia/Jayapura", "Asia/Singapore", "UTC"
        )

        fun fromJson(o: JSONObject?): AppSettings {
            if (o == null) return AppSettings()
            return AppSettings(
                defaultAccountName = o.optString("defaultAccountName", "Muse")
                    .ifBlank { "Muse" },
                proxyEnabled = o.optBoolean("proxyEnabled", false),
                proxyHost = o.optString("proxyHost", ""),
                proxyPort = o.optInt("proxyPort", 8080),
                language = o.optString("language", "id").takeIf { it == "en" } ?: "id",
                themeColor = o.optString("themeColor", "purple").takeIf {
                    it in setOf("blue", "purple", "green", "orange")
                } ?: "purple",
                themeMode = o.optString("themeMode", "system").takeIf {
                    it in setOf("light", "dark", "system")
                } ?: "system",
                timezone = o.optString("timezone", "Asia/Jakarta").takeIf {
                    it in TIMEZONE_OPTIONS
                } ?: "Asia/Jakarta"
            )
        }
    }
}
