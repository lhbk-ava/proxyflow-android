package com.proxyflow.app.vpn

import android.net.VpnService
import android.os.ParcelFileDescriptor
import com.proxyflow.app.data.ProxyConfig
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

/** 从 TUN 设备持续读取 IP 报文并交给协议栈处理。 */
class TunForwarder(
    private val vpn: VpnService,
    private val pfd: ParcelFileDescriptor,
    config: ProxyConfig,
    onTraffic: (tx: Long, rx: Long) -> Unit,
    onConnectionCount: (Int) -> Unit,
) {
    private val input = FileInputStream(pfd.fileDescriptor)
    private val output = FileOutputStream(pfd.fileDescriptor)
    private val stack = TcpStack(vpn, config, output, onTraffic, onConnectionCount)

    @Volatile
    private var running = true

    fun run() {
        val buffer = ByteArray(20_000)
        while (running) {
            try {
                val n = input.read(buffer)
                if (n > 0) stack.handle(buffer, n) else if (n < 0) break
            } catch (e: IOException) {
                if (running) continue
                break
            } catch (_: Exception) {
                if (running) continue
                break
            }
        }
    }

    fun stop() {
        running = false
        stack.shutdown()
        runCatching { pfd.close() }
    }
}
