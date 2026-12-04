package com.multimuse.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.multimuse.app.R
import com.multimuse.app.network.IpInfo
import com.multimuse.app.ui.theme.ExpressiveCardShape

/**
 * Layar "Cek IP Saya": menampilkan IP publik + negara/kota/ISP untuk
 * koneksi langsung dan (bila proxy aktif) lewat proxy — untuk membuktikan
 * apakah proxy yang disimpan benar-benar bekerja.
 */
@Composable
fun IpCheckScreen(viewModel: MainViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.ip_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            stringResource(R.string.ip_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        IpCheckSection(viewModel)
    }
}

/**
 * Bagian cek IP yang dipakai ulang di tab Browser pada Pengaturan.
 * Memakai ipState + checkIp() yang sama dari MainViewModel.
 */
@Composable
fun IpCheckSection(viewModel: MainViewModel) {
    val state = viewModel.ipState
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = { viewModel.checkIp() },
            enabled = state != IpState.Loading,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 16.dp)
        ) {
            if (state == IpState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.ip_checking))
            } else {
                Text(stringResource(R.string.ip_check_button))
            }
        }

        when (state) {
            is IpState.Idle -> Unit
            is IpState.Loading -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.ip_fetching))
                }
            }
            is IpState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error)
            }
            is IpState.Done -> {
                val result = state.result
                IpInfoCard(
                    title = stringResource(R.string.ip_direct),
                    info = result.direct,
                    error = result.directError
                )
                IpInfoCard(
                    title = stringResource(R.string.ip_via_proxy),
                    info = result.viaProxy,
                    error = result.proxyError
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    result.verdict,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun IpInfoCard(title: String, info: IpInfo?, error: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (info != null) {
                IpRow(stringResource(R.string.ip_row_ip), info.ip)
                IpRow(
                    stringResource(R.string.ip_row_country),
                    "${flagEmoji(info.countryCode)} ${info.country} (${info.countryCode})"
                )
                IpRow(stringResource(R.string.ip_row_city), info.city)
                IpRow(stringResource(R.string.ip_row_region), info.region)
                IpRow(stringResource(R.string.ip_row_isp), info.isp)
                IpRow(stringResource(R.string.ip_row_latency), "${info.latencyMs} ms")
            } else {
                Text(error ?: stringResource(R.string.ip_no_data), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/** Emoji bendera dari kode negara ISO 3166-1 alpha-2 (mis. "ID" -> 🇮🇩). */
private fun flagEmoji(countryCode: String): String {
    val code = countryCode.uppercase().takeIf { it.length == 2 } ?: return ""
    return code.map { ch ->
        String(Character.toChars(0x1F1E6 + (ch - 'A')))
    }.joinToString("")
}

@Composable
private fun IpRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            modifier = Modifier.width(80.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
