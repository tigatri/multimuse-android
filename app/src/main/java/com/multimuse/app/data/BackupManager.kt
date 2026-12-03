package com.multimuse.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Isi satu file backup (.json). Tidak berisi kredensial atau cookie. */
data class BackupData(
    val settings: AppSettings,
    val accounts: List<Account>,
    val activeAccountId: String?
)

object BackupManager {
    const val BACKUP_VERSION = 1

    /** Susun dokumen backup lengkap sebagai string JSON. */
    fun buildExport(data: BackupData): String {
        val accountsArr = JSONArray()
        data.accounts.forEach { accountsArr.put(it.toJson()) }
        return JSONObject().apply {
            put("format", "multimuse-backup")
            put("version", BACKUP_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("settings", data.settings.toJson())
            put("accounts", accountsArr)
            put("activeAccountId", data.activeAccountId ?: JSONObject.NULL)
        }.toString(2)
    }

    /**
     * Baca dan validasi file backup. Mengembalikan null bila format tidak
     * dikenal / rusak — UI menampilkan pesan error, tidak ada data yang diubah.
     */
    fun parseImport(json: String): BackupData? {
        return runCatching {
            val root = JSONObject(json)
            if (root.optString("format") != "multimuse-backup") return null
            if (root.optInt("version", -1) != BACKUP_VERSION) return null
            val accountsArr = root.optJSONArray("accounts") ?: return null
            if (accountsArr.length() == 0) return null
            val accounts = List(accountsArr.length()) { i ->
                Account.fromJson(accountsArr.getJSONObject(i))
            }
            // Slot harus valid; perbaiki bila di luar 1..4.
            val fixed = accounts.mapIndexed { index, acc ->
                val slot = if (acc.slot in 1..AccountRepository.MAX_WEBVIEW_SLOTS) acc.slot
                else (index % AccountRepository.MAX_WEBVIEW_SLOTS) + 1
                acc.copy(slot = slot)
            }
            val settings = AppSettings.fromJson(root.optJSONObject("settings"))
            val activeId = root.optString("activeAccountId", "").takeIf { it.isNotBlank() }
            BackupData(settings = settings, accounts = fixed, activeAccountId = activeId)
        }.getOrNull()
    }
}
