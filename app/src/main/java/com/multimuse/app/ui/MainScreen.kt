package com.multimuse.app.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.multimuse.app.R
import com.multimuse.app.data.Account
import com.multimuse.app.ui.theme.ActiveGreen
import com.multimuse.app.ui.theme.LavenderSurface
import com.multimuse.app.ui.theme.MuseBlue
import com.multimuse.app.ui.theme.SleepingGray
import kotlinx.coroutines.launch

/**
 * Layar utama: drawer (sidebar) ala replika web MultiMuse + konten.
 * WebView login TIDAK ada di sini — akun dibuka lewat AccountWebActivity.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onOpenAccount: (Account) -> Unit
) {
    val accounts by viewModel.accounts.collectAsState()
    val activeId by viewModel.activeAccountId.collectAsState()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val message = viewModel.message
    // Activity asli (bukan context Dialog) — dipakai untuk recreate saat
    // bahasa diganti di overlay Pengaturan.
    val activity = LocalContext.current as? Activity

    var renameTarget by remember { mutableStateOf<Account?>(null) }
    var renameText by remember { mutableStateOf("") }
    var removeTarget by remember { mutableStateOf<Account?>(null) }
    var menuFor by remember { mutableStateOf<String?>(null) }
    // Mode tandai: tekan lama pada akun untuk memilih beberapa akun
    // sekaligus, lalu hapus semuanya dari bilah aksi yang muncul.
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteSelected by remember { mutableStateOf(false) }
    val toggleSelect: (String) -> Unit = { id ->
        val next = selectedIds.toMutableSet().apply {
            if (contains(id)) remove(id) else add(id)
        }
        selectedIds = next
        if (next.isEmpty()) selectionMode = false
    }
    val longPressAccount: (Account) -> Unit = { account ->
        if (!selectionMode) {
            selectionMode = true
            selectedIds = setOf(account.id)
        } else {
            toggleSelect(account.id)
        }
    }
    val exitSelection: () -> Unit = {
        selectionMode = false
        selectedIds = emptySet()
    }
    // Tombol kembali keluar dari mode tandai, bukan dari aplikasi.
    BackHandler(enabled = selectionMode) { exitSelection() }

    // Notifikasi perubahan pengaturan tampil sebagai Toast agar muncul
    // DI DEPAN overlay Pengaturan, bukan tertutup di belakangnya.
    val screenContext = LocalContext.current
    LaunchedEffect(message) {
        if (message != null) {
            if (viewModel.currentScreen == Screen.SETTINGS) {
                Toast.makeText(screenContext, message, Toast.LENGTH_SHORT).show()
            } else {
                snackbarHostState.showSnackbar(message)
            }
            viewModel.clearMessage()
        }
    }

    fun closeDrawer() {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = LavenderSurface) {
                DrawerContent(
                    isAdding = viewModel.isAddingAccount,
                    onAddAccount = { viewModel.addAccount() },
                    onHome = {
                        // Kembali ke halaman depan aplikasi (daftar akun).
                        closeDrawer()
                        viewModel.showScreen(Screen.ACCOUNTS)
                    },
                    onReload = {
                        // Refresh halaman akun aktif: buka ulang WebView-nya.
                        closeDrawer()
                        viewModel.activeAccount()?.let { onOpenAccount(it) }
                    },
                    onSettings = {
                        closeDrawer()
                        viewModel.showScreen(Screen.SETTINGS)
                    },
                    onIpCheck = {
                        closeDrawer()
                        viewModel.showScreen(Screen.IP_CHECK)
                    }
                )
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = stringResource(R.string.menu))
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.showScreen(Screen.IP_CHECK) }) {
                            Icon(Icons.Default.Public, contentDescription = stringResource(R.string.check_ip))
                        }
                        IconButton(onClick = { viewModel.showScreen(Screen.SETTINGS) }) {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.settings))
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (viewModel.currentScreen) {
                    Screen.ACCOUNTS -> AccountsContent(
                        accounts = accounts,
                        activeId = activeId,
                        onOpenAccount = onOpenAccount,
                        onAddAccount = { viewModel.addAccount() },
                        isAdding = viewModel.isAddingAccount,
                        menuFor = menuFor,
                        onMenuForChange = { menuFor = it },
                        onRenameRequest = { renameTarget = it; renameText = it.name },
                        onRemoveRequest = { removeTarget = it },
                        selectionMode = selectionMode,
                        selectedIds = selectedIds,
                        onToggleSelect = toggleSelect,
                        onLongPressAccount = longPressAccount,
                        onExitSelection = exitSelection,
                        onDeleteSelected = { showDeleteSelected = true }
                    )
                    // Pengaturan tampil sebagai OVERLAY (dialog) di atas daftar
                    // akun, bukan mengganti halaman — kontennya tetap sama.
                    Screen.SETTINGS -> AccountsContent(
                        accounts = accounts,
                        activeId = activeId,
                        onOpenAccount = onOpenAccount,
                        onAddAccount = { viewModel.addAccount() },
                        isAdding = viewModel.isAddingAccount,
                        menuFor = menuFor,
                        onMenuForChange = { menuFor = it },
                        onRenameRequest = { renameTarget = it; renameText = it.name },
                        onRemoveRequest = { removeTarget = it },
                        selectionMode = selectionMode,
                        selectedIds = selectedIds,
                        onToggleSelect = toggleSelect,
                        onLongPressAccount = longPressAccount,
                        onExitSelection = exitSelection,
                        onDeleteSelected = { showDeleteSelected = true }
                    )
                    Screen.IP_CHECK -> IpCheckScreen(viewModel = viewModel)
                }
            }
        }
    }

    // Pengaturan sebagai overlay dengan tombol tutup (X).
    if (viewModel.currentScreen == Screen.SETTINGS) {
        Dialog(onDismissRequest = { viewModel.showScreen(Screen.ACCOUNTS) }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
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
                            .padding(start = 16.dp, top = 8.dp, end = 8.dp)
                    ) {
                        Text(
                            stringResource(R.string.settings),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.showScreen(Screen.ACCOUNTS) }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_close)
                            )
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        SettingsScreen(
                            viewModel = viewModel,
                            showTitle = false,
                            onRecreate = { activity?.recreate() }
                        )
                    }
                }
            }
        }
    }

    // Dialog rename akun.
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.rename_account)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text(stringResource(R.string.account_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameAccount(target.id, renameText)
                    renameTarget = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    // Dialog konfirmasi hapus akun.
    removeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(stringResource(R.string.delete_account_title, target.name)) },
            text = { Text(stringResource(R.string.delete_account_text)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeAccount(target.id)
                    removeTarget = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    // Dialog konfirmasi hapus akun-akun yang ditandai (tekan lama).
    if (showDeleteSelected) {
        AlertDialog(
            onDismissRequest = { showDeleteSelected = false },
            title = { Text(stringResource(R.string.delete_accounts_title)) },
            text = { Text(stringResource(R.string.delete_accounts_text, selectedIds.size)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteSelected = false
                    viewModel.removeAccounts(selectedIds)
                    exitSelection()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSelected = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun DrawerContent(
    isAdding: Boolean,
    onAddAccount: () -> Unit,
    onHome: () -> Unit,
    onReload: () -> Unit,
    onSettings: () -> Unit,
    onIpCheck: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MuseBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Text("M", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold)
                    Text("Multi-Account 1.0", style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        item {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.drawer_quick_actions),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onAddAccount,
                enabled = !isAdding,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isAdding) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.adding_account))
                } else {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_account))
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onHome, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Home, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.muse_home))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onReload, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.reload_page))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Settings, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings))
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onIpCheck, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Public, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.check_ip))
            }
        }
    }
}

@Composable
private fun AccountsContent(
    accounts: List<Account>,
    activeId: String?,
    onOpenAccount: (Account) -> Unit,
    onAddAccount: () -> Unit,
    isAdding: Boolean,
    menuFor: String?,
    onMenuForChange: (String?) -> Unit,
    onRenameRequest: (Account) -> Unit,
    onRemoveRequest: (Account) -> Unit,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onLongPressAccount: (Account) -> Unit,
    onExitSelection: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    // Layar lebar (tablet, >= 600dp): daftar akun tampil sebagai grid yang
    // mengisi lebar; layar sempit tetap daftar vertikal satu kolom.
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        if (wide) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 300.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectionMode) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        SelectionBar(selectedIds.size, onExitSelection, onDeleteSelected)
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.accounts_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.accounts_count, accounts.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(accounts, key = { it.id }) { account ->
                    AccountCard(
                        account, activeId, onOpenAccount,
                        menuFor, onMenuForChange, onRenameRequest, onRemoveRequest,
                        selectionMode, selectedIds.contains(account.id),
                        onToggleSelect, onLongPressAccount
                    )
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    AddAccountButton(onAddAccount, isAdding)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectionMode) {
                    item {
                        SelectionBar(selectedIds.size, onExitSelection, onDeleteSelected)
                    }
                }
                item {
                    Text(stringResource(R.string.accounts_title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.accounts_count, accounts.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(accounts, key = { it.id }) { account ->
                    AccountCard(
                        account, activeId, onOpenAccount,
                        menuFor, onMenuForChange, onRenameRequest, onRemoveRequest,
                        selectionMode, selectedIds.contains(account.id),
                        onToggleSelect, onLongPressAccount
                    )
                }
                item {
                    AddAccountButton(onAddAccount, isAdding)
                }
            }
        }
    }
}

@Composable
private fun SelectionBar(
    selectedCount: Int,
    onExitSelection: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.selected_count, selectedCount),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onExitSelection) {
            Text(stringResource(R.string.cancel))
        }
        Button(
            onClick = onDeleteSelected,
            enabled = selectedCount > 0
        ) {
            Text(stringResource(R.string.delete))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountCard(
    account: Account,
    activeId: String?,
    onOpenAccount: (Account) -> Unit,
    menuFor: String?,
    onMenuForChange: (String?) -> Unit,
    onRenameRequest: (Account) -> Unit,
    onRemoveRequest: (Account) -> Unit,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleSelect: (String) -> Unit,
    onLongPressAccount: (Account) -> Unit
) {
    Card(
        modifier = Modifier.combinedClickable(
            onClick = {
                if (selectionMode) onToggleSelect(account.id)
                else onOpenAccount(account)
            },
            onLongClick = { onLongPressAccount(account) }
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onToggleSelect(account.id) }
                )
                Spacer(Modifier.width(4.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (account.id == activeId) ActiveGreen else SleepingGray)
                )
                Spacer(Modifier.width(12.dp))
            }
            Text(account.name, modifier = Modifier.weight(1f))
            Text(
                if (account.id == activeId) stringResource(R.string.status_active)
                else stringResource(R.string.status_sleeping),
                style = MaterialTheme.typography.labelSmall
            )
            Box {
                IconButton(onClick = { onMenuForChange(account.id) }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.account_options))
                }
                DropdownMenu(
                    expanded = menuFor == account.id,
                    onDismissRequest = { onMenuForChange(null) }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.open)) },
                        onClick = { onMenuForChange(null); onOpenAccount(account) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename)) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = { onMenuForChange(null); onRenameRequest(account) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.remove)) },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                        onClick = { onMenuForChange(null); onRemoveRequest(account) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddAccountButton(onAddAccount: () -> Unit, isAdding: Boolean) {
    OutlinedButton(
        onClick = onAddAccount,
        enabled = !isAdding,
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isAdding) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.adding_account))
        } else {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.add_account))
        }
    }
}
