package com.multimuse.app.network

import com.multimuse.app.data.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

/** Hasil lookup satu alamat IP lewat ipwho.is (endpoint gratis, tanpa kunci). */
data class IpInfo(
    val ip: String,
    val country: String,
    val countryCode: String,
    val region: String,
    val city: String,
    val isp: String,
    val latencyMs: Long
)

data class IpCheckResult(
    val direct: IpInfo?,
    val directError: String?,
    val viaProxy: IpInfo?,
    val proxyError: String?,
    /** Kesimpulan dalam bahasa Indonesia untuk ditampilkan ke pengguna. */
    val verdict: String
)

object IpChecker {
    private const val IP_API_URL = "https://ipwho.is/"

    /**
     * Ambil IP publik + lokasi. Bila [proxy] diberikan, request dilewatkan
     * proxy itu — inilah cara menguji apakah proxy yang disimpan bekerja.
     * Mengembalikan null bila request gagal (timeout / proxy tidak merespons).
     */
    private fun fetchIp(proxy: Proxy?): IpInfo? {
        val start = System.currentTimeMillis()
        val connection = (URL(IP_API_URL).openConnection(proxy ?: Proxy.NO_PROXY)
            as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "MultiMuse/1.0 (Android)")
        }
        return try {
            connection.connect()
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            if (!json.optBoolean("success", false)) return null
            IpInfo(
                ip = json.optString("ip", "-"),
                country = json.optString("country", "-"),
                countryCode = json.optString("country_code", ""),
                region = json.optString("region", "-"),
                city = json.optString("city", "-"),
                isp = json.optString("isp", "-"),
                latencyMs = System.currentTimeMillis() - start
            )
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /** Cek IP langsung DAN lewat proxy (bila proxy aktif), lalu bandingkan. */
    suspend fun check(settings: AppSettings): IpCheckResult = withContext(Dispatchers.IO) {
        val direct = fetchIp(null)
        val proxyEnabled = settings.proxyEnabled && settings.proxyHost.isNotBlank()
        var viaProxy: IpInfo? = null
        var proxyError: String? = null
        if (proxyEnabled) {
            val proxy = Proxy(
                Proxy.Type.HTTP,
                InetSocketAddress(settings.proxyHost.trim(), settings.proxyPort)
            )
            viaProxy = runCatching { fetchIp(proxy) }.getOrNull()
            if (viaProxy == null) proxyError = "Proxy tidak merespons"
        }
        val verdict = when {
            direct == null -> "Tidak bisa mengambil IP publik. Periksa koneksi internet."
            !proxyEnabled -> "Proxy tidak aktif — yang ditampilkan hanya IP koneksi langsung."
            viaProxy == null -> "Proxy TIDAK bekerja (${proxyError ?: "tidak merespons"}). " +
                "Periksa host/port proxy di Pengaturan."
            viaProxy.ip == direct.ip -> "Proxy menjawab, tapi IP yang terlihat SAMA " +
                "(${direct.ip}). Proxy kemungkinan tidak meneruskan traffic " +
                "atau IP keluarnya sama dengan koneksi langsung."
            else -> "Proxy BEKERJA — IP lewat proxy (${viaProxy.ip}, ${viaProxy.country}) " +
                "berbeda dari IP langsung (${direct.ip}, ${direct.country})."
        }
        IpCheckResult(
            direct = direct,
            directError = if (direct == null) "Gagal mengambil IP langsung" else null,
            viaProxy = viaProxy,
            proxyError = proxyError,
            verdict = verdict
        )
    }
}
