package com.multimuse.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.multimuse.app.R
import com.multimuse.app.data.AppSettings
import com.multimuse.app.ui.theme.GlassBlue
import com.multimuse.app.ui.theme.GlassBorder
import com.multimuse.app.ui.theme.GlassSurface
import com.multimuse.app.ui.theme.Ink
import com.multimuse.app.ui.theme.ThemeColorChoices
import com.multimuse.app.ui.theme.themeSeedColor
import com.multimuse.app.ui.theme.useGlassTheme
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** Label tampil untuk sebuah ZoneId (dipakai di dropdown zona waktu). */
@Composable
private fun timezoneLabel(zone: String): String = when (zone) {
    "Asia/Makassar" -> stringResource(R.string.tz_makassar)
    "Asia/Jayapura" -> stringResource(R.string.tz_jayapura)
    "Asia/Singapore" -> stringResource(R.string.tz_singapore)
    "UTC" -> stringResource(R.string.tz_utc)
    else -> stringResource(R.string.tz_jakarta)
}

/**
 * Layar Pengaturan ala aplikasi muse.ai: 3 tab.
 *
 * - Umum: nama akun default, bahasa (ID/EN), warna tema + mode Terang/Gelap.
 * - Browser: proxy + port, Check IP (IpChecker), mode Normal/Private per
 *   akun, Hapus Cookie akun aktif.
 * - Kontrol Data: Import, Ekspor (backup JSON), Atur Ulang Aplikasi.
 *
 * Semua pengaturan tersimpan persisten di DataStore dan tetap ada setelah
 * aplikasi ditutup / dibuka lagi. Perubahan bahasa, warna, dan mode
 * langsung diterapkan (bahasa memicu recreate Activity).
 */
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    showTitle: Boolean = true,
    onRecreate: () -> Unit = {}
) {
    val settings by viewModel.settings.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    // Tema kaca hanya untuk mode terang; mode gelap tetap seperti semula.
    // Dialog Pengaturan sendiri sudah berkaca (Surface di MainScreen /
    // AccountWebActivity), jadi TabRow dibuat transparan agar kacanya tembus.
    val glass = useGlassTheme()
    val tabs = listOf(
        stringResource(R.string.tab_general),
        stringResource(R.string.tab_browser),
        stringResource(R.string.tab_data)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        if (showTitle) {
            Text(
                stringResource(R.string.settings),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            )
        }
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = if (glass) Color.Transparent else MaterialTheme.colorScheme.surface
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }
        when (selectedTab) {
            0 -> GeneralTab(viewModel, settings, onRecreate)
            1 -> BrowserTab(viewModel, settings)
            2 -> DataTab(viewModel)
        }
    }

    // Konfirmasi import (data lama akan diganti).
    viewModel.pendingImport?.let { backup ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelImport() },
            title = { Text(stringResource(R.string.import_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.import_text,
                        backup.accounts.size,
                        backup.accounts.joinToString { it.name }
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmImport() }) {
                    Text(stringResource(R.string.import_replace))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelImport() }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/* ------------------------------- Tab Umum ------------------------------- */

@Composable
private fun GeneralTab(
    viewModel: MainViewModel,
    settings: AppSettings,
    onRecreate: () -> Unit
) {
    var defaultName by remember(settings) { mutableStateOf(settings.defaultAccountName) }
    // Tema kaca hanya untuk mode terang; mode gelap tetap seperti semula.
    val glass = useGlassTheme()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.general_default_name), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = defaultName,
            onValueChange = { defaultName = it },
            label = { Text(stringResource(R.string.general_default_name_hint)) },
            singleLine = true,
            shape = if (glass) RoundedCornerShape(12.dp) else RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            stringResource(R.string.general_default_name_note, defaultName.ifBlank { "Muse" }),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = {
                viewModel.saveSettings(
                    settings.copy(defaultAccountName = defaultName.ifBlank { "Muse" })
                )
            },
            enabled = !viewModel.isSavingSettings,
            modifier = Modifier.fillMaxWidth(),
            shape = if (glass) RoundedCornerShape(16.dp) else ButtonDefaults.shape,
            colors = if (glass) ButtonDefaults.buttonColors(
                containerColor = GlassBlue,
                contentColor = Color.White
            ) else ButtonDefaults.buttonColors(),
            border = if (glass) BorderStroke(1.dp, GlassBorder) else null
        ) {
            if (viewModel.isSavingSettings) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.saving))
            } else {
                Text(stringResource(R.string.save))
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.general_language), style = MaterialTheme.typography.titleMedium)
        var langExpanded by remember { mutableStateOf(false) }
        SettingsDropdown(
            valueLabel = if (settings.language == "en") stringResource(R.string.lang_english)
            else stringResource(R.string.lang_indonesian),
            expanded = langExpanded,
            onExpandedChange = { langExpanded = it }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.lang_indonesian)) },
                onClick = {
                    viewModel.updateLanguage("id") { onRecreate() }
                    langExpanded = false
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.lang_english)) },
                onClick = {
                    viewModel.updateLanguage("en") { onRecreate() }
                    langExpanded = false
                }
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.general_appearance), style = MaterialTheme.typography.titleMedium)
        var colorExpanded by remember { mutableStateOf(false) }
        SettingsDropdown(
            valueLabel = stringResource(
                when (settings.themeColor) {
                    "purple" -> R.string.color_purple
                    "green" -> R.string.color_green
                    "orange" -> R.string.color_orange
                    else -> R.string.color_blue
                }
            ),
            expanded = colorExpanded,
            onExpandedChange = { colorExpanded = it }
        ) {
            ThemeColorChoices.forEach { key ->
                val labelRes = when (key) {
                    "purple" -> R.string.color_purple
                    "green" -> R.string.color_green
                    "orange" -> R.string.color_orange
                    else -> R.string.color_blue
                }
                DropdownMenuItem(
                    text = { Text(stringResource(labelRes)) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(themeSeedColor(key))
                        )
                    },
                    onClick = {
                        viewModel.updateSettings { it.copy(themeColor = key) }
                        colorExpanded = false
                    }
                )
            }
        }
        var modeExpanded by remember { mutableStateOf(false) }
        SettingsDropdown(
            valueLabel = stringResource(
                when (settings.themeMode) {
                    "light" -> R.string.mode_light
                    "dark" -> R.string.mode_dark
                    else -> R.string.mode_system
                }
            ),
            expanded = modeExpanded,
            onExpandedChange = { modeExpanded = it }
        ) {
            listOf(
                "light" to R.string.mode_light,
                "dark" to R.string.mode_dark,
                "system" to R.string.mode_system
            ).forEach { (mode, labelRes) ->
                DropdownMenuItem(
                    text = { Text(stringResource(labelRes)) },
                    onClick = {
                        viewModel.updateSettings { it.copy(themeMode = mode) }
                        modeExpanded = false
                    }
                )
            }
        }
    }
}

/** Dropdown gaya yang sama seperti zona waktu: tombol menampilkan nilai
 *  saat ini, ketuk untuk membuka daftar pilihan. */
@Composable
private fun SettingsDropdown(
    valueLabel: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    // Tema kaca hanya untuk mode terang; mode gelap tetap seperti semula.
    val glass = useGlassTheme()
    Box {
        OutlinedButton(
            onClick = { onExpandedChange(true) },
            modifier = Modifier.fillMaxWidth(),
            shape = if (glass) RoundedCornerShape(12.dp) else ButtonDefaults.outlinedShape,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (glass) GlassSurface else Color.Transparent,
                contentColor = if (glass) Ink else MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(
                1.dp,
                if (glass) GlassBorder else MaterialTheme.colorScheme.outline
            )
        ) {
            Text(valueLabel, modifier = Modifier.weight(1f))
            Text("▾")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            content = content
        )
    }
}

/* ------------------------------ Tab Browser ----------------------------- */

@Composable
private fun BrowserTab(viewModel: MainViewModel, settings: AppSettings) {
    val activeAccount = viewModel.activeAccount()
    var proxyEnabled by remember(settings) { mutableStateOf(settings.proxyEnabled) }
    var proxyHost by remember(settings) { mutableStateOf(settings.proxyHost) }
    var proxyPort by remember(settings) { mutableStateOf(settings.proxyPort.toString()) }
    var showClearCookiesDialog by remember { mutableStateOf(false) }
    // Tema kaca hanya untuk mode terang; mode gelap tetap seperti semula.
    val glass = useGlassTheme()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.browser_proxy), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.proxy_enable), modifier = Modifier.weight(1f))
            Switch(
                checked = proxyEnabled,
                onCheckedChange = { checked ->
                    // Langsung disimpan — tombol Simpan ikut tersembunyi
                    // saat proxy nonaktif, jadi tidak ada tempat lain
                    // untuk menyimpan perubahan saklar ini.
                    proxyEnabled = checked
                    viewModel.updateSettings { it.copy(proxyEnabled = checked) }
                }
            )
        }
        // Form proxy hanya tampil saat proxy aktif.
        if (proxyEnabled) {
            OutlinedTextField(
                value = proxyHost,
                onValueChange = { proxyHost = it },
                label = { Text(stringResource(R.string.proxy_host_hint)) },
                singleLine = true,
                shape = if (glass) RoundedCornerShape(12.dp) else RoundedCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = proxyPort,
                onValueChange = { proxyPort = it.filter { c -> c.isDigit() }.take(5) },
                label = { Text(stringResource(R.string.proxy_port_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = if (glass) RoundedCornerShape(12.dp) else RoundedCornerShape(4.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val port = proxyPort.toIntOrNull()?.coerceIn(1, 65535) ?: 8080
                    viewModel.saveSettings(
                        settings.copy(
                            proxyEnabled = proxyEnabled,
                            proxyHost = proxyHost.trim(),
                            proxyPort = port
                        )
                    )
                },
                enabled = !viewModel.isSavingSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = if (glass) RoundedCornerShape(16.dp) else ButtonDefaults.shape,
                colors = if (glass) ButtonDefaults.buttonColors(
                    containerColor = GlassBlue,
                    contentColor = Color.White
                ) else ButtonDefaults.buttonColors(),
                border = if (glass) BorderStroke(1.dp, GlassBorder) else null
            ) {
                if (viewModel.isSavingSettings) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.saving))
                } else {
                    Text(stringResource(R.string.save))
                }
            }
            Text(
                stringResource(R.string.proxy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.general_timezone), style = MaterialTheme.typography.titleMedium)
        var tzExpanded by remember { mutableStateOf(false) }
        var tick by remember { mutableIntStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) {
                delay(1000)
                tick++
            }
        }
        val nowText = remember(settings.timezone, settings.language, tick) {
            runCatching {
                val locale = if (settings.language == "en") Locale.ENGLISH else Locale("id")
                ZonedDateTime.now(ZoneId.of(settings.timezone))
                    .format(DateTimeFormatter.ofPattern("HH:mm:ss · EEEE, d MMMM yyyy", locale))
            }.getOrDefault("")
        }
        Box {
            OutlinedButton(
                onClick = { tzExpanded = true },
                modifier = Modifier.fillMaxWidth(),
                shape = if (glass) RoundedCornerShape(12.dp) else ButtonDefaults.outlinedShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (glass) GlassSurface else Color.Transparent,
                    contentColor = if (glass) Ink else MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(
                    1.dp,
                    if (glass) GlassBorder else MaterialTheme.colorScheme.outline
                )
            ) {
                Text(timezoneLabel(settings.timezone), modifier = Modifier.weight(1f))
                Text("▾")
            }
            DropdownMenu(
                expanded = tzExpanded,
                onDismissRequest = { tzExpanded = false }
            ) {
                AppSettings.TIMEZONE_OPTIONS.forEach { zone ->
                    DropdownMenuItem(
                        text = { Text(timezoneLabel(zone)) },
                        onClick = {
                            viewModel.updateSettings { it.copy(timezone = zone) }
                            tzExpanded = false
                        }
                    )
                }
            }
        }
        Text(
            stringResource(R.string.timezone_now, nowText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.ip_title), style = MaterialTheme.typography.titleMedium)
        IpCheckSection(viewModel)

        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.browser_mode), style = MaterialTheme.typography.titleMedium)
        if (activeAccount != null) {
            Text(
                stringResource(R.string.browser_mode_for, activeAccount.name),
                style = MaterialTheme.typography.bodyMedium
            )
            var modeExpanded by remember { mutableStateOf(false) }
            SettingsDropdown(
                valueLabel = if (activeAccount.browsingMode == "private")
                    stringResource(R.string.browser_mode_private)
                else stringResource(R.string.browser_mode_normal),
                expanded = modeExpanded,
                onExpandedChange = { modeExpanded = it }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_mode_normal)) },
                    onClick = {
                        viewModel.setBrowsingMode(activeAccount.id, "normal")
                        modeExpanded = false
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.browser_mode_private)) },
                    onClick = {
                        viewModel.setBrowsingMode(activeAccount.id, "private")
                        modeExpanded = false
                    }
                )
            }
            Text(
                stringResource(R.string.browser_mode_note_private),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showClearCookiesDialog = true },
                enabled = !viewModel.isWorkingData,
                modifier = Modifier.fillMaxWidth(),
                shape = if (glass) RoundedCornerShape(12.dp) else ButtonDefaults.outlinedShape,
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (glass) GlassSurface else Color.Transparent,
                    contentColor = if (glass) Ink else MaterialTheme.colorScheme.primary
                ),
                border = BorderStroke(
                    1.dp,
                    if (glass) GlassBorder else MaterialTheme.colorScheme.outline
                )
            ) { Text(stringResource(R.string.browser_clear_cookies)) }
            if (viewModel.isWorkingData) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.processing))
                }
            }
        }
    }

    // Konfirmasi hapus cookie akun aktif.
    if (showClearCookiesDialog && activeAccount != null) {
        AlertDialog(
            onDismissRequest = { showClearCookiesDialog = false },
            title = { Text(stringResource(R.string.clear_cookies_title, activeAccount.name)) },
            text = { Text(stringResource(R.string.clear_cookies_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showClearCookiesDialog = false
                    viewModel.clearCookiesForActiveAccount()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearCookiesDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/* ---------------------------- Tab Kontrol Data -------------------------- */

@Composable
private fun DataTab(viewModel: MainViewModel) {
    var showResetDialog by remember { mutableStateOf(false) }
    // Tema kaca hanya untuk mode terang; mode gelap tetap seperti semula.
    val glass = useGlassTheme()

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val json = viewModel.pendingExportJson
        if (uri != null && json != null) viewModel.writeBackupToUri(uri, json)
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.readBackupFromUri(uri)
    }

    // Setelah JSON backup siap, langsung buka pemilih file.
    LaunchedEffect(viewModel.pendingExportJson) {
        val json = viewModel.pendingExportJson
        if (json != null) {
            backupLauncher.launch("multimuse-backup-${System.currentTimeMillis()}.json")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.tab_data), style = MaterialTheme.typography.titleMedium)
        OutlinedButton(
            onClick = { viewModel.prepareBackup() },
            enabled = !viewModel.isWorkingData,
            modifier = Modifier.fillMaxWidth(),
            shape = if (glass) RoundedCornerShape(12.dp) else ButtonDefaults.outlinedShape,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (glass) GlassSurface else Color.Transparent,
                contentColor = if (glass) Ink else MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(
                1.dp,
                if (glass) GlassBorder else MaterialTheme.colorScheme.outline
            )
        ) { Text(stringResource(R.string.data_backup)) }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json")) },
            enabled = !viewModel.isWorkingData,
            modifier = Modifier.fillMaxWidth(),
            shape = if (glass) RoundedCornerShape(12.dp) else ButtonDefaults.outlinedShape,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (glass) GlassSurface else Color.Transparent,
                contentColor = if (glass) Ink else MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(
                1.dp,
                if (glass) GlassBorder else MaterialTheme.colorScheme.outline
            )
        ) { Text(stringResource(R.string.data_import)) }
        OutlinedButton(
            onClick = { showResetDialog = true },
            enabled = !viewModel.isWorkingData,
            modifier = Modifier.fillMaxWidth(),
            shape = if (glass) RoundedCornerShape(12.dp) else ButtonDefaults.outlinedShape,
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (glass) GlassSurface else Color.Transparent,
                contentColor = if (glass) Ink else MaterialTheme.colorScheme.primary
            ),
            border = BorderStroke(
                1.dp,
                if (glass) GlassBorder else MaterialTheme.colorScheme.outline
            )
        ) { Text(stringResource(R.string.data_reset)) }
        if (viewModel.isWorkingData) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.processing))
            }
        }
        Text(
            stringResource(R.string.data_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    // Konfirmasi reset aplikasi.
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_title)) },
            text = { Text(stringResource(R.string.reset_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    viewModel.resetAll()
                }) { Text(stringResource(R.string.reset_button)) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
