package com.multimuse.app.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.multimuse.app.R
import com.multimuse.app.data.Account
import com.multimuse.app.data.AccountRepository
import com.multimuse.app.data.AppSettings
import com.multimuse.app.data.BackupData
import com.multimuse.app.data.BackupManager
import com.multimuse.app.network.IpCheckResult
import com.multimuse.app.network.IpChecker
import com.multimuse.app.web.WebViewHelper
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class Screen { ACCOUNTS, SETTINGS, IP_CHECK }

sealed interface IpState {
    data object Idle : IpState
    data object Loading : IpState
    data class Done(val result: IpCheckResult) : IpState
    data class Error(val message: String) : IpState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AccountRepository(application)
    private val app: Application get() = getApplication()

    val accounts: StateFlow<List<Account>> = repository.accountsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val activeAccountId: StateFlow<String?> = repository.activeAccountIdFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // State UI memakai mutableStateOf agar Compose ikut ter-update.
    /** Layar yang sedang tampil di MainActivity (akun / pengaturan / cek IP). */
    var currentScreen: Screen by mutableStateOf(Screen.ACCOUNTS)
        private set

    var isAddingAccount: Boolean by mutableStateOf(false)
        private set
    var isSavingSettings: Boolean by mutableStateOf(false)
        private set
    var isWorkingData: Boolean by mutableStateOf(false)
        private set
    var ipState: IpState by mutableStateOf(IpState.Idle)
        private set
    var message: String? by mutableStateOf(null)
        private set
    var pendingExportJson: String? by mutableStateOf(null)
        private set
    var pendingImport: BackupData? by mutableStateOf(null)
        private set

    init {
        viewModelScope.launch { repository.ensureDefaultAccount() }
    }

    fun activeAccount(): Account? {
        val list = accounts.value
        return list.firstOrNull { it.id == activeAccountId.value } ?: list.firstOrNull()
    }

    fun showScreen(screen: Screen) {
        currentScreen = screen
    }

    fun clearMessage() {
        message = null
    }

    /** Tambah akun baru. TIDAK langsung membuka WebView-nya — pengguna
     *  memilih sendiri akun yang dibuka dari daftar. */
    fun addAccount() {
        viewModelScope.launch {
            isAddingAccount = true
            val account = runCatching { repository.addAccount() }.getOrNull()
            isAddingAccount = false
            if (account != null) {
                message = app.getString(R.string.msg_account_added, account.name)
            } else {
                message = app.getString(R.string.msg_account_add_failed)
            }
        }
    }

    fun renameAccount(id: String, newName: String) {
        viewModelScope.launch {
            repository.renameAccount(id, newName)
            message = app.getString(R.string.msg_account_renamed, newName)
        }
    }

    /** Hapus beberapa akun sekaligus (dari mode tandai). Minimal satu akun
     *  harus tersisa — akun yang tidak bisa dihapus dilewati. */
    fun removeAccounts(ids: Set<String>) {
        viewModelScope.launch {
            var removed = 0
            for (id in ids) {
                if (repository.removeAccount(id)) removed++
            }
            message = if (removed > 0) app.getString(R.string.msg_accounts_removed, removed)
            else app.getString(R.string.msg_account_remove_min)
        }
    }

    fun removeAccount(id: String) {
        viewModelScope.launch {
            val ok = repository.removeAccount(id)
            message = if (ok) app.getString(R.string.msg_account_removed)
            else app.getString(R.string.msg_account_remove_min)
        }
    }

    fun setActiveAccount(id: String) {
        viewModelScope.launch { repository.setActiveAccount(id) }
    }

    /** Simpan satu setelan penuh (dipakai tombol Simpan). */
    fun saveSettings(newSettings: AppSettings) {
        viewModelScope.launch {
            isSavingSettings = true
            repository.saveSettings(newSettings)
            isSavingSettings = false
            message = app.getString(R.string.msg_settings_saved)
        }
    }

    /**
     * Ubah satu-dua field pengaturan dan simpan langsung (dipakai kontrol
     * tab Pengaturan: bahasa, warna tema, mode, proxy). Tanpa snackbar
     * supaya toggle terasa instan; spinner singkat tetap tampil.
     */
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            isSavingSettings = true
            repository.saveSettings(transform(repository.settings()))
            isSavingSettings = false
        }
    }

    /**
     * Ganti bahasa dan jalankan [onApplied] SETELAH tersimpan — dipakai
     * agar Activity.recreate() tidak balapan dengan penulisan DataStore.
     */
    fun updateLanguage(language: String, onApplied: () -> Unit) {
        val clean = if (language == "en") "en" else "id"
        viewModelScope.launch {
            isSavingSettings = true
            repository.saveSettings(repository.settings().copy(language = clean))
            isSavingSettings = false
            onApplied()
        }
    }

    /** Mode browsing per akun ("normal" | "private"), tersimpan di DataStore. */
    fun setBrowsingMode(accountId: String, mode: String) {
        val clean = if (mode == "private") "private" else "normal"
        viewModelScope.launch {
            val account = repository.accounts().firstOrNull { it.id == accountId } ?: return@launch
            repository.updateBrowsingMode(accountId, clean)
            val modeLabel = if (clean == "private") app.getString(R.string.browser_mode_private)
            else app.getString(R.string.browser_mode_normal)
            message = app.getString(R.string.msg_mode_changed, account.name, modeLabel)
        }
    }

    /**
     * Hapus cookie + cache WebView milik akun AKTIF (konfirmasi sudah
     * dilakukan di UI). Data dihapus dengan menghapus direktori
     * app_webview_<suffix> akun itu — cara yang sama seperti saat akun
     * dihapus. Best-effort bila proses WebView akun sedang berjalan.
     */
    fun clearCookiesForActiveAccount() {
        val account = activeAccount() ?: return
        viewModelScope.launch {
            isWorkingData = true
            WebViewHelper.clearAccountWebData(app, account)
            isWorkingData = false
            message = app.getString(R.string.msg_cookies_cleared, account.name)
        }
    }

    /** Siapkan JSON backup; UI lalu membuka pemilih file (CreateDocument). */
    fun prepareBackup() {
        viewModelScope.launch {
            isWorkingData = true
            pendingExportJson = runCatching { repository.exportJson() }.getOrNull()
            isWorkingData = false
            if (pendingExportJson == null) message = app.getString(R.string.msg_backup_failed)
        }
    }

    fun writeBackupToUri(uri: Uri, json: String) {
        viewModelScope.launch {
            val ok = runCatching {
                app.contentResolver
                    .openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    ?: throw IllegalStateException("Tidak bisa membuka file")
            }.isSuccess
            pendingExportJson = null
            message = if (ok) app.getString(R.string.msg_backup_saved)
            else app.getString(R.string.msg_backup_save_failed)
        }
    }

    /** Baca file backup yang dipilih pengguna; hasilnya menunggu konfirmasi UI. */
    fun readBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            val text = runCatching {
                app.contentResolver
                    .openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            val parsed = text?.let { BackupManager.parseImport(it) }
            if (parsed == null) {
                message = app.getString(R.string.msg_backup_invalid)
            } else {
                pendingImport = parsed
            }
        }
    }

    fun confirmImport() {
        val backup = pendingImport ?: return
        pendingImport = null
        viewModelScope.launch {
            isWorkingData = true
            repository.replaceAll(backup)
            isWorkingData = false
            message = app.getString(R.string.msg_import_done, backup.accounts.size)
        }
    }

    fun cancelImport() {
        pendingImport = null
    }

    fun resetAll() {
        viewModelScope.launch {
            isWorkingData = true
            repository.resetAll()
            isWorkingData = false
            message = app.getString(R.string.msg_reset_done)
        }
    }

    fun checkIp() {
        viewModelScope.launch {
            ipState = IpState.Loading
            val result = runCatching { IpChecker.check(repository.settings()) }
            ipState = result.fold(
                onSuccess = { IpState.Done(it) },
                onFailure = { IpState.Error(app.getString(R.string.msg_ip_failed, it.message ?: "?")) }
            )
        }
    }
}
