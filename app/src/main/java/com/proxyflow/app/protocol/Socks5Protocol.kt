package com.proxyflow.app.protocol

import android.net.VpnService
import com.proxyflow.app.data.ProxyConfig
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets

/** SOCKS5 协议实现（作为可扩展架构的第二个协议示例）。 */
class Socks5Protocol : ProxyProtocol {
    override val key: String = ProxyConfig.PROTOCOL_SOCKS5
    override val displayName: String = "SOCKS5"
    override val description: String = "SOCKS5 代理（TCP，支持账号密码）"

    override fun createTunnel(
        vpn: VpnService,
        config: ProxyConfig,
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int,
    ): Socket {
        val socket = Socket()
        require(vpn.protect(socket)) { "无法保护代理连接（protect 失败）" }
        runCatching {
            socket.tcpNoDelay = true
            socket.soTimeout = timeoutMs
            socket.connect(InetSocketAddress(config.host, config.port), timeoutMs)
            val out = socket.getOutputStream()
            val input = socket.getInputStream()

            val useAuth = config.username.isNotBlank()
            if (useAuth) out.write(byteArrayOf(0x05, 0x02, 0x00, 0x02))
            else out.write(byteArrayOf(0x05, 0x01, 0x00))
            out.flush()

            if (input.read() != 0x05) throw IOException("SOCKS5 版本错误")
            val method = input.read()
            if (method == 0xFF) throw IOException("SOCKS5 无可用认证方式")
            if (method == 0x02) {
                if (!useAuth) throw IOException("代理要求用户名密码")
                out.write(0x01)
                writeLengthPrefixed(out, config.username)
                writeLengthPrefixed(out, config.password)
                out.flush()
                input.read() // VER
                if (input.read() != 0x00) throw IOException("SOCKS5 认证失败")
            } else if (method != 0x00) {
                throw IOException("不支持的 SOCKS5 认证方式：$method")
            }

            val hostBytes = targetHost.toByteArray(StandardCharsets.ISO_8859_1)
            out.write(byteArrayOf(0x05, 0x01, 0x00, 0x03, hostBytes.size.toByte()))
            out.write(hostBytes)
            out.write((targetPort ushr 8) and 0xFF)
            out.write(targetPort and 0xFF)
            out.flush()

            if (input.read() != 0x05) throw IOException("SOCKS5 响应版本错误")
            if (input.read() != 0x00) throw IOException("SOCKS5 连接目标失败")
            input.read() // RSV
            when (input.read()) { // ATYP
                0x01 -> repeat(4) { input.read() }
                0x03 -> repeat(input.read()) { input.read() }
                0x04 -> repeat(16) { input.read() }
                else -> throw IOException("SOCKS5 返回非法地址类型")
            }
            input.read() // BND.PORT 高字节
            input.read() // BND.PORT 低字节
        }.onFailure {
            runCatching { socket.close() }
            throw it
        }
        socket.soTimeout = 0
        return socket
    }

    private fun writeLengthPrefixed(out: java.io.OutputStream, value: String) {
        val bytes = value.toByteArray(StandardCharsets.UTF_8)
        out.write(bytes.size.coerceAtMost(255))
        out.write(bytes)
    }
}
