package com.proxyflow.app.protocol

import android.net.VpnService
import android.util.Base64
import com.proxyflow.app.data.ProxyConfig
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

/** 标准 HTTP CONNECT 隧道代理，适用于 HTTPS / HTTP 代理网关。 */
class HttpConnectProtocol : ProxyProtocol {
    override val key: String = ProxyConfig.PROTOCOL_HTTP_CONNECT
    override val displayName: String = "HTTPS CONNECT"
    override val description: String = "标准 HTTP 隧道代理（TCP）"

    override fun createTunnel(
        vpn: VpnService,
        config: ProxyConfig,
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int,
    ): Socket {
        val socket = Socket()
        // 关键：让到代理服务器的连接绕过 VPN，否则会形成环路
        require(vpn.protect(socket)) { "无法保护代理连接（protect 失败）" }
        runCatching {
            socket.tcpNoDelay = true
            socket.soTimeout = timeoutMs
            socket.connect(InetSocketAddress(config.host, config.port), timeoutMs)

            val request = buildString {
                append("CONNECT ").append(targetHost).append(':').append(targetPort).append(" HTTP/1.1\r\n")
                append("Host: ").append(targetHost).append(':').append(targetPort).append("\r\n")
                append("Proxy-Connection: Keep-Alive\r\n")
                if (config.username.isNotBlank()) {
                    val token = Base64.encodeToString(
                        "${config.username}:${config.password}".toByteArray(StandardCharsets.UTF_8),
                        Base64.NO_WRAP,
                    )
                    append("Proxy-Authorization: Basic ").append(token).append("\r\n")
                }
                append("\r\n")
            }
            socket.getOutputStream().write(request.toByteArray(StandardCharsets.ISO_8859_1))
            socket.getOutputStream().flush()

            // 逐字节读到 \r\n\r\n，避免 BufferedReader 预读走隧道数据
            val response = StringBuilder()
            val input = socket.getInputStream()
            while (true) {
                val b = input.read()
                if (b < 0) throw IOException("代理提前关闭连接")
                response.append(b.toChar())
                if (response.length >= 4 && response.takeLast(4) == "\r\n\r\n") break
                if (response.length > 8192) throw IOException("代理响应头过长")
            }
            val statusLine = response.lineSequence().firstOrNull().orEmpty()
            val code = STATUS_REGEX.find(statusLine)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            if (code !in 200..299) throw IOException("代理拒绝连接：$statusLine")
        }.onFailure {
            runCatching { socket.close() }
            throw it
        }
        socket.soTimeout = 0
        return socket
    }

    private companion object {
        val STATUS_REGEX = Regex("HTTP/1\\.[01]\\s+(\\d{3})")
    }
}
