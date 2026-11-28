package com.proxyflow.app.data

/**
 * 一份可保存的代理配置。
 * protocol / routeMode 使用字符串常量，方便 Gson 序列化与后续扩展。
 */
data class ProxyConfig(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String = "未命名配置",
    val protocol: String = PROTOCOL_HTTP_CONNECT,
    val host: String = "",
    val port: Int = 8080,
    val username: String = "",
    val password: String = "",
    val routeMode: String = ROUTE_INCLUDE,
    val selectedApps: List<String> = emptyList(),
    val connectTimeout: Int = 10,
    val createdAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val PROTOCOL_HTTP_CONNECT = "HTTP_CONNECT"
        const val PROTOCOL_SOCKS5 = "SOCKS5"

        const val ROUTE_GLOBAL = "GLOBAL"
        const val ROUTE_INCLUDE = "INCLUDE"
        const val ROUTE_EXCLUDE = "EXCLUDE"
    }
}
