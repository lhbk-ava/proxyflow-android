package com.proxyflow.app.protocol

import com.proxyflow.app.data.ProxyConfig

object ProtocolFactory {
    val all: List<ProxyProtocol> = listOf(HttpConnectProtocol(), Socks5Protocol())

    fun create(key: String): ProxyProtocol =
        all.firstOrNull { it.key == key } ?: HttpConnectProtocol()

    fun displayName(key: String): String = create(key).displayName
}
