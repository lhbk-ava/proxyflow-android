package com.proxyflow.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

/** 通过当前网络（VPN 开启时即代理出口）发起的出口 IP 与测速探测。 */
object NetworkProbe {
    data class IpInfo(
        val ip: String,
        val city: String,
        val country: String,
        val org: String,
    )

    data class SpeedResult(
        val latencyMs: Long,
        val downloadMbps: Double,
        val bytes: Long,
    )

    suspend fun checkIp(): IpInfo = withContext(Dispatchers.IO) {
        val connection = (URL("https://ipinfo.io/json").openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 12_000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "ProxyFlow/1.0")
        }
        connection.inputStream.bufferedReader().use { reader ->
            val json = JSONObject(reader.readText())
            IpInfo(
                ip = json.optString("ip", "-"),
                city = json.optString("city", "-").ifBlank { "-" },
                country = json.optString("country", "-").ifBlank { "-" },
                org = json.optString("org", "-").ifBlank { "-" },
            )
        }
    }

    suspend fun measureSpeed(onProgress: (Float) -> Unit): SpeedResult = withContext(Dispatchers.IO) {
        val latency = runCatching {
            val start = System.currentTimeMillis()
            val ping = (URL("https://www.cloudflare.com/cdn-cgi/trace").openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 12_000
            }
            ping.inputStream.use { it.read() }
            ping.disconnect()
            max(1L, System.currentTimeMillis() - start)
        }.getOrDefault(-1L)

        val bytesExpected = 2_000_000
        val connection = (
            URL("https://speed.cloudflare.com/__down?bytes=$bytesExpected").openConnection() as HttpURLConnection
            ).apply {
            connectTimeout = 15_000
            readTimeout = 25_000
        }
        val buffer = ByteArray(16_384)
        var total = 0L
        val start = System.currentTimeMillis()
        connection.inputStream.use { input ->
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                onProgress((total.toFloat() / bytesExpected).coerceAtMost(1f))
            }
        }
        val elapsed = max(1L, System.currentTimeMillis() - start)
        val mbps = total.toDouble() * 8.0 / (elapsed.toDouble() / 1000.0) / 1_000_000.0
        SpeedResult(latency, mbps, total)
    }
}
