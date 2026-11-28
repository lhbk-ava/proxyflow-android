package com.proxyflow.app.protocol

import android.net.VpnService
import com.proxyflow.app.data.ProxyConfig
import java.net.Socket

/**
 * 代理协议抽象层。
 *
 * 新增协议只需实现本接口并在 [ProtocolFactory] 注册即可，
 * 转发层（TUN → 隧道）无需任何改动。
 */
interface ProxyProtocol {
    val key: String
    val displayName: String
    val description: String

    /**
     * 建立一条到目标站点的代理隧道。
     * 实现中必须先调用 vpn.protect(socket)，避免代理连接本身被送回 TUN 形成环路。
     */
    fun createTunnel(
        vpn: VpnService,
        config: ProxyConfig,
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int,
    ): Socket
}
