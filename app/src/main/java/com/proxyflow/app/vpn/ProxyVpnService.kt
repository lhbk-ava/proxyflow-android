package com.proxyflow.app.vpn

import android.app.Service
import android.content.Intent
import android.net.VpnService
import android.os.IBinder
import com.google.gson.Gson
import com.proxyflow.app.data.ProxyConfig
import com.proxyflow.app.data.VpnStateManager

/** VPN 服务：建立 TUN 接口、应用分流规则，并托管转发器生命周期。 */
class ProxyVpnService : VpnService() {
    private var forwarder: TunForwarder? = null
    private var worker: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val config = runCatching {
                    Gson().fromJson(intent.getStringExtra(EXTRA_CONFIG), ProxyConfig::class.java)
                }.getOrNull()
                if (config == null) {
                    VpnStateManager.update { it.copy(error = "配置无效") }
                } else {
                    startVpn(config)
                }
            }
            ACTION_STOP -> {
                stopVpn()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startVpn(config: ProxyConfig) {
        stopVpn()
        try {
            val builder = Builder()
                .addAddress("10.0.0.2", 32)
                .addRoute("0.0.0.0", 0)
                .setMtu(1500)
                .setBlocking(true)
                .setSession("ProxyFlow 代理隧道")

            when (config.routeMode) {
                ProxyConfig.ROUTE_INCLUDE -> {
                    config.selectedApps.forEach { runCatching { builder.addAllowedApplication(it) } }
                    // 让本应用自身也走代理，使“测速 / 检查 IP”真实反映代理出口
                    runCatching { builder.addAllowedApplication(packageName) }
                }
                ProxyConfig.ROUTE_EXCLUDE -> {
                    config.selectedApps.forEach { runCatching { builder.addDisallowedApplication(it) } }
                }
            }

            val pfd = builder.establish() ?: throw IllegalStateException("VPN 建立失败，请检查授权")
            val startedAt = System.currentTimeMillis()
            forwarder = TunForwarder(
                vpn = this,
                pfd = pfd,
                config = config,
                onTraffic = { tx, rx ->
                    VpnStateManager.update {
                        it.copy(txBytes = it.txBytes + tx, rxBytes = it.rxBytes + rx)
                    }
                },
                onConnectionCount = { count ->
                    VpnStateManager.update { it.copy(connections = count) }
                },
            )
            VpnStateManager.update {
                it.copy(
                    isRunning = true,
                    configName = config.name,
                    activeConfigId = config.id,
                    startedAt = startedAt,
                    error = "",
                    txBytes = 0,
                    rxBytes = 0,
                )
            }
            worker = Thread { forwarder?.run() }.apply { isDaemon = true; start() }
        } catch (e: Exception) {
            VpnStateManager.update {
                it.copy(isRunning = false, error = e.message ?: "启动失败")
            }
        }
    }

    private fun stopVpn() {
        forwarder?.stop()
        forwarder = null
        worker?.interrupt()
        worker = null
        VpnStateManager.update {
            it.copy(isRunning = false, startedAt = 0L, connections = 0)
        }
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.proxyflow.app.START"
        const val ACTION_STOP = "com.proxyflow.app.STOP"
        const val EXTRA_CONFIG = "config_json"
    }
}
