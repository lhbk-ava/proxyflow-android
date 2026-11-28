package com.proxyflow.app.data

import java.net.IDN
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * 通用代理配置链接解析器。
 *
 * 支持标准代理 URI（技术中立、用途由使用者决定）：
 *   socks5://host:port
 *   socks5://user:pass@host:port
 *   http://host:port  /  https://host:port
 *   http://user:pass@host:port
 *
 * 出于边界考虑，仅解析上述通用代理协议；其它类型的分享链接
 * 会返回明确的「当前内核不支持」提示，而不会伪装成可用配置。
 */
object ConfigLinkParser {

    data class ParseResult(
        val config: ProxyConfig? = null,
        val error: String? = null,
        val isUnsupported: Boolean = false,
    ) {
        val ok: Boolean get() = config != null
    }

    private val SOCKS_SCHEMES = setOf("socks5", "socks5h")
    private val HTTP_SCHEMES = setOf("http", "https")

    fun parse(raw: String): ParseResult {
        val link = raw.trim()
        if (link.isEmpty()) return ParseResult(error = "空链接")

        // 明确告知不支持的协议类型，避免静默失败
        val lower = link.lowercase()
        val unsupported = listOf("ss://", "ssr://", "vmess://", "vless://", "trojan://")
        if (unsupported.any { lower.startsWith(it) }) {
            return ParseResult(
                error = "该协议需专用内核，当前版本仅支持 SOCKS5 / HTTP CONNECT 通用代理",
                isUnsupported = true,
            )
        }

        return runCatching { parseUri(link) }
            .getOrElse { ParseResult(error = "解析失败：${it.message ?: "格式错误"}") }
    }

    private fun parseUri(link: String): ParseResult {
        val uri = runCatching { URI(link) }.getOrNull()
            ?: return ParseResult(error = "链接格式不合法")

        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.let { decodeHost(it) }
            ?: return ParseResult(error = "缺少主机地址")
        val port = when {
            uri.port in 1..65535 -> uri.port
            scheme in SOCKS_SCHEMES -> 1080
            scheme == "https" -> 443
            else -> 80
        }

        val (user, pass) = decodeUserInfo(uri.userInfo)

        val protocol = when (scheme) {
            in SOCKS_SCHEMES -> ProxyConfig.PROTOCOL_SOCKS5
            in HTTP_SCHEMES -> ProxyConfig.PROTOCOL_HTTP_CONNECT
            else -> return ParseResult(error = "不支持的协议：$scheme")
        }

        val displayProto = if (protocol == ProxyConfig.PROTOCOL_SOCKS5) "SOCKS5" else "HTTP"
        val name = buildString {
            append(displayProto).append(' ').append(host).append(':').append(port)
            if (user.isNotBlank()) append(" · ").append(user)
        }

        val config = ProxyConfig(
            name = name,
            protocol = protocol,
            host = host,
            port = port,
            username = user,
            password = pass,
        )
        return ParseResult(config = config)
    }

    private fun decodeHost(raw: String): String = runCatching {
        if (raw.startsWith("[")) raw else IDN.toASCII(raw)
    }.getOrDefault(raw)

    private fun decodeUserInfo(userInfo: String?): Pair<String, String> {
        if (userInfo.isNullOrEmpty()) return "" to ""
        val decoded = runCatching { URLDecoder.decode(userInfo, StandardCharsets.UTF_8.name()) }
            .getOrDefault(userInfo)
        val idx = decoded.indexOf(':')
        return if (idx >= 0) {
            decoded.substring(0, idx) to decoded.substring(idx + 1)
        } else {
            decoded to ""
        }
    }
}
