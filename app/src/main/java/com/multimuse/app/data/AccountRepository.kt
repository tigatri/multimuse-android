package com.multimuse.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.multimuse.app.web.WebViewHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "multimuse")

/**
 * Baca bahasa tersimpan secara sinkron — dipakai di attachBaseContext
 * Activity (yang tidak bisa suspend) supaya locale diterapkan sebelum
 * layout pertama dibuat. DataStore read pertama kali cepat (file kecil).
 */
fun Context.readSavedLanguage(): String = runCatching {
    runBlocking {
        dataStore.data.map { prefs ->
            prefs[stringPreferencesKey("settings_json")]?.let {
                runCatching { AppSettings.fromJson(JSONObject(it)) }.getOrNull()
            }?.language ?: "id"
        }.first()
    }
}.getOrDefault("id")

/**
 * Satu-satunya sumber penyimpanan persisten aplikasi: DataStore Preferences.
 * Daftar akun + pengaturan + akun aktif disimpan sebagai JSON string.
 * Tidak ada kredensial, token, atau cookie yang disimpan di sini — login
 * berjalan di WebView muse.ai dan sesinya tinggal di direktori WebView
 * per akun (lihat WebViewHelper).
 */
class AccountRepository(private val context: Context) {

    private val accountsKey = stringPreferencesKey("accounts_json")
    private val settingsKey = stringPreferencesKey("settings_json")
    private val activeAccountKey = stringPreferencesKey("active_account_id")

    val accountsFlow: Flow<List<Account>> =
        context.dataStore.data.map { prefs -> parseAccounts(prefs[accountsKey]) }

    val settingsFlow: Flow<AppSettings> =
        context.dataStore.data.map { prefs ->
            prefs[settingsKey]?.let { runCatching { AppSettings.fromJson(JSONObject(it)) }.getOrNull() }
                ?: AppSettings()
        }

    val activeAccountIdFlow: Flow<String?> =
        context.dataStore.data.map { prefs -> prefs[activeAccountKey] }

    suspend fun accounts(): List<Account> = accountsFlow.first()

    suspend fun settings(): AppSettings = settingsFlow.first()

    suspend fun activeAccountId(): String? = activeAccountIdFlow.first()

    suspend fun activeAccount(): Account? {
        val list = accounts()
        val id = activeAccountId() ?: return list.firstOrNull()
        return list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }

    /** Dipanggil saat aplikasi pertama dibuka: pastikan ada satu akun "Muse". */
    suspend fun ensureDefaultAccount() {
        if (accounts().isEmpty()) {
            val settings = settings()
            val account = Account(
                id = UUID.randomUUID().toString(),
                name = settings.defaultAccountName,
                slot = 1
            )
            context.dataStore.edit { prefs ->
                prefs[accountsKey] = JSONArray().put(account.toJson()).toString()
                prefs[activeAccountKey] = account.id
            }
        }
    }

    /** Tambah akun baru. Nama mengikuti nama default ("Muse", "Muse 2", ...). */
    suspend fun addAccount(): Account {
        val list = accounts()
        val settings = settings()
        val usedSlots = list.map { it.slot }.toSet()
        // Slot proses terkecil yang masih kosong (1..4); kalau penuh, daur ulang.
        val slot = (1..MAX_WEBVIEW_SLOTS).firstOrNull { it !in usedSlots }
            ?: ((list.size % MAX_WEBVIEW_SLOTS) + 1)
        val base = settings.defaultAccountName.ifBlank { "Muse" }
        val name = if (list.isEmpty()) base else "$base ${list.size + 1}"
        val account = Account(id = UUID.randomUUID().toString(), name = name, slot = slot)
        context.dataStore.edit { prefs ->
            val arr = JSONArray(prefs[accountsKey] ?: "[]")
            arr.put(account.toJson())
            prefs[accountsKey] = arr.toString()
            prefs[activeAccountKey] = account.id
        }
        return account
    }

    suspend fun renameAccount(id: String, newName: String) {
        val name = newName.trim().ifBlank { return }
        updateAccounts { list -> list.map { if (it.id == id) it.copy(name = name) else it } }
    }

    /** Hapus akun. Minimal harus tersisa satu akun. Data WebView akun ikut dibersihkan. */
    suspend fun removeAccount(id: String): Boolean {
        val list = accounts()
        if (list.size <= 1) return false
        val target = list.firstOrNull { it.id == id } ?: return false
        updateAccounts { l -> l.filterNot { it.id == id } }
        if (activeAccountId() == id) {
            val remaining = accounts()
            remaining.firstOrNull()?.let { setActiveAccount(it.id) }
        }
        // Best-effort: hapus direktori data WebView akun ini (cookie/cache).
        WebViewHelper.clearAccountWebData(context, target)
        return true
    }

    suspend fun setActiveAccount(id: String) {
        context.dataStore.edit { prefs -> prefs[activeAccountKey] = id }
    }

    suspend fun saveSettings(settings: AppSettings) {
        context.dataStore.edit { prefs -> prefs[settingsKey] = settings.toJson().toString() }
    }

    suspend fun saveAccountEmail(id: String, email: String) {
        updateAccounts { list ->
            list.map { if (it.id == id) it.copy(email = email) else it }
        }
    }

    /** Ubah mode browsing satu akun ("normal" | "private"). */
    suspend fun updateBrowsingMode(id: String, mode: String) {
        val clean = if (mode == "private") "private" else "normal"
        updateAccounts { list ->
            list.map { if (it.id == id) it.copy(browsingMode = clean) else it }
        }
    }

    /** Ganti seluruh data dari file backup (dipakai setelah konfirmasi import). */
    suspend fun replaceAll(backup: BackupData) {
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            backup.accounts.forEach { arr.put(it.toJson()) }
            prefs[accountsKey] = arr.toString()
            prefs[settingsKey] = backup.settings.toJson().toString()
            val active = backup.activeAccountId?.takeIf { id ->
                backup.accounts.any { it.id == id }
            } ?: backup.accounts.firstOrNull()?.id
            if (active != null) prefs[activeAccountKey] = active
        }
    }

    /** Reset: hapus semua akun + pengaturan, kembali ke satu akun "Muse". */
    suspend fun resetAll() {
        context.dataStore.edit { prefs ->
            prefs.remove(accountsKey)
            prefs.remove(settingsKey)
            prefs.remove(activeAccountKey)
        }
        // Nama default ikut kembali ke "Muse" (AppSettings()).
        ensureDefaultAccount()
    }

    suspend fun exportJson(): String {
        val backup = BackupData(
            settings = settings(),
            accounts = accounts(),
            activeAccountId = activeAccountId()
        )
        return BackupManager.buildExport(backup)
    }

    private suspend fun updateAccounts(transform: (List<Account>) -> List<Account>) {
        val updated = transform(accounts())
        context.dataStore.edit { prefs ->
            val arr = JSONArray()
            updated.forEach { arr.put(it.toJson()) }
            prefs[accountsKey] = arr.toString()
        }
    }

    private fun parseAccounts(json: String?): List<Account> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i -> Account.fromJson(arr.getJSONObject(i)) }
        }.getOrDefault(emptyList())
    }

    companion object {
        /** Jumlah slot proses WebView yang dideklarasikan di AndroidManifest. */
        const val MAX_WEBVIEW_SLOTS = 4
    }
}
