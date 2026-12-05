package com.multimuse.app.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.multimuse.app.R
import com.multimuse.app.data.Account
import com.multimuse.app.ui.theme.DrawerChipBlue
import com.multimuse.app.ui.theme.DrawerChipGreen
import com.multimuse.app.ui.theme.DrawerChipOrange
import com.multimuse.app.ui.theme.DrawerChipPurple
import com.multimuse.app.ui.theme.DrawerChipTeal
import com.multimuse.app.ui.theme.ExpressiveCardShape
import com.multimuse.app.ui.theme.ExpressiveDialogShape
import com.multimuse.app.ui.theme.ExpressiveDrawerRailWidth
import com.multimuse.app.ui.theme.ExpressiveDrawerExpandedWidth
import com.multimuse.app.ui.theme.ExpressiveDrawerShape
import com.multimuse.app.ui.theme.ExpressivePillShape
import com.multimuse.app.ui.theme.avatarColorFor
import com.multimuse.app.ui.theme.statusPillColors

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

    // Latar mengikuti skema warna Expressive (terang/gelap).
    // Drawer PERSISTEN: selalu tampil sebagai panel di kiri (bukan
    // overlay) — diperluas 280dp atau diminimalkan jadi rel ikon 76dp.
    // Konten mengambil sisa lebar (push layout) dan menyesuaikan diri.
    // Default mengikuti lebar layar: >= 600dp diperluas, HP (< 600dp)
    // diminimalkan; pengguna bisa memperluas lewat tombol ☰ atau chevron.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val wide = maxWidth >= 600.dp
        var drawerExpanded by remember(wide) { mutableStateOf(wide) }
        val drawerWidth by animateDpAsState(
            targetValue = if (drawerExpanded) ExpressiveDrawerExpandedWidth
            else ExpressiveDrawerRailWidth
        )
        Row(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = ExpressiveDrawerShape,
                modifier = Modifier
                    .width(drawerWidth)
                    .fillMaxHeight()
            ) {
                DrawerContent(
                    expanded = drawerExpanded,
                    onToggleDrawer = { drawerExpanded = !drawerExpanded },
                    isAdding = viewModel.isAddingAccount,
                    currentScreen = viewModel.currentScreen,
                    onAddAccount = { viewModel.addAccount() },
                    onHome = {
                        // Kembali ke halaman depan aplikasi (daftar akun).
                        // Drawer tetap tampil — tidak menutup sendiri.
                        viewModel.showScreen(Screen.ACCOUNTS)
                    },
                    onReload = {
                        // Refresh halaman akun aktif: buka ulang WebView-nya.
                        viewModel.activeAccount()?.let { onOpenAccount(it) }
                    },
                    onSettings = { viewModel.showScreen(Screen.SETTINGS) },
                    onIpCheck = { viewModel.showScreen(Screen.IP_CHECK) }
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            title = {
                                Text(
                                    stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 28.sp),
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            navigationIcon = {
                                IconButton(onClick = { drawerExpanded = !drawerExpanded }) {
                                    Icon(
                                        Icons.Default.Menu,
                                        contentDescription = stringResource(
                                            if (drawerExpanded) R.string.drawer_collapse
                                            else R.string.drawer_expand
                                        )
                                    )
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
        }
    }

    // Pengaturan sebagai overlay dengan tombol tutup (X).
    if (viewModel.currentScreen == Screen.SETTINGS) {
        Dialog(onDismissRequest = { viewModel.showScreen(Screen.ACCOUNTS) }) {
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
                            .padding(start = 16.dp, top = 8.dp, end = 8.dp)
                    ) {
                        Text(
                            stringResource(R.string.settings),
                            style = MaterialTheme.typography.displaySmall,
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
    expanded: Boolean,
    onToggleDrawer: () -> Unit,
    isAdding: Boolean,
    currentScreen: Screen,
    onAddAccount: () -> Unit,
    onHome: () -> Unit,
    onReload: () -> Unit,
    onSettings: () -> Unit,
    onIpCheck: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (expanded) 12.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            if (expanded) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Logo Expressive: lingkaran primary besar berisi M putih.
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "M",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Multi-Account 1.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Chevron: saklar perluas/minimalkan drawer (bukan tutup).
                    IconButton(onClick = onToggleDrawer) {
                        Icon(
                            Icons.Default.ChevronLeft,
                            contentDescription = stringResource(R.string.drawer_collapse)
                        )
                    }
                }
            } else {
                // Rel ikon: logo + chevron ditumpuk vertikal, tetap di tengah.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "M",
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        )
                    }
                    IconButton(onClick = onToggleDrawer) {
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = stringResource(R.string.drawer_expand)
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        item {
            Spacer(Modifier.height(12.dp))
            if (expanded) {
                Text(
                    stringResource(R.string.drawer_quick_actions),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
            }
            DrawerItem(
                icon = Icons.Default.Add,
                label = if (isAdding) stringResource(R.string.adding_account)
                else stringResource(R.string.add_account),
                chipBackground = DrawerChipGreen.background,
                chipIconColor = DrawerChipGreen.icon,
                selected = false,
                expanded = expanded,
                enabled = !isAdding,
                onClick = onAddAccount,
                trailing = {
                    if (isAdding) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            DrawerItem(
                icon = Icons.Default.Home,
                label = stringResource(R.string.muse_home),
                chipBackground = DrawerChipBlue.background,
                chipIconColor = DrawerChipBlue.icon,
                selected = currentScreen == Screen.ACCOUNTS,
                expanded = expanded,
                onClick = onHome
            )
            Spacer(Modifier.height(6.dp))
            DrawerItem(
                icon = Icons.Default.Refresh,
                label = stringResource(R.string.reload_page),
                chipBackground = DrawerChipOrange.background,
                chipIconColor = DrawerChipOrange.icon,
                selected = false,
                expanded = expanded,
                onClick = onReload
            )
            Spacer(Modifier.height(6.dp))
            DrawerItem(
                icon = Icons.Default.Settings,
                label = stringResource(R.string.settings),
                chipBackground = DrawerChipPurple.background,
                chipIconColor = DrawerChipPurple.icon,
                selected = currentScreen == Screen.SETTINGS,
                expanded = expanded,
                onClick = onSettings
            )
            Spacer(Modifier.height(6.dp))
            DrawerItem(
                icon = Icons.Default.Public,
                label = stringResource(R.string.check_ip),
                chipBackground = DrawerChipTeal.background,
                chipIconColor = DrawerChipTeal.icon,
                selected = currentScreen == Screen.IP_CHECK,
                expanded = expanded,
                onClick = onIpCheck
            )
        }
    }
}

/**
 * Satu baris menu drawer Expressive: chip ikon berwarna + label.
 * Menu aktif disorot pil primaryContainer selebar baris (lihat mockup).
 * Saat drawer diminimalkan: hanya chip ikon (label jadi contentDescription
 * agar tetap terbaca pembaca layar); indikator putar "menambah akun"
 * tidak ditampilkan di rel — tombol + Tambah Akun di konten tetap
 * menampilkannya.
 */
@Composable
private fun DrawerItem(
    icon: ImageVector,
    label: String,
    chipBackground: Color,
    chipIconColor: Color,
    selected: Boolean,
    expanded: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    if (!expanded) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(ExpressivePillShape)
                .background(
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent
                )
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(chipBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = chipIconColor)
            }
        }
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ExpressivePillShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(chipBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = chipIconColor)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            label,
            modifier = Modifier.weight(1f),
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
        trailing?.invoke()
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
                    Text(
                        stringResource(R.string.accounts_title),
                        style = MaterialTheme.typography.displaySmall
                    )
                    Text(
                        stringResource(R.string.accounts_count, accounts.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                itemsIndexed(accounts, key = { _, account -> account.id }) { index, account ->
                    AccountCard(
                        index, account, activeId, onOpenAccount,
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
                    Text(
                        stringResource(R.string.accounts_title),
                        style = MaterialTheme.typography.displaySmall
                    )
                    Text(
                        stringResource(R.string.accounts_count, accounts.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                itemsIndexed(accounts, key = { _, account -> account.id }) { index, account ->
                    AccountCard(
                        index, account, activeId, onOpenAccount,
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
    index: Int,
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
    val isActive = account.id == activeId
    Card(
        modifier = Modifier.combinedClickable(
            onClick = {
                if (selectionMode) onToggleSelect(account.id)
                else onOpenAccount(account)
            },
            onLongClick = { onLongPressAccount(account) }
        ),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
            }
            // Avatar Expressive: lingkaran besar berisi M putih, warna
            // berbeda per akun (ungu, teal, pink, berulang).
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(avatarColorFor(index)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "M",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                account.name,
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
            // Lencana status: pil hijau "Aktif" / abu-abu "Tidur".
            val (pillBackground, pillText) = statusPillColors(isActive)
            Box(
                modifier = Modifier
                    .clip(ExpressivePillShape)
                    .background(pillBackground)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    if (isActive) stringResource(R.string.status_active)
                    else stringResource(R.string.status_sleeping),
                    style = MaterialTheme.typography.labelSmall,
                    color = pillText,
                    fontWeight = FontWeight.Bold
                )
            }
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
    // Tombol utama Expressive: pil besar berisi warna primary.
    Button(
        onClick = onAddAccount,
        enabled = !isAdding,
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressivePillShape,
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        AddAccountButtonContent(isAdding)
    }
}

/** Isi tombol + Tambah Akun. */
@Composable
private fun RowScope.AddAccountButtonContent(isAdding: Boolean) {
    if (isAdding) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.adding_account), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    } else {
        Icon(Icons.Default.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.add_account), fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
