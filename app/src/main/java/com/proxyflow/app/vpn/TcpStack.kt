package com.proxyflow.app.vpn

import android.net.VpnService
import com.proxyflow.app.data.ProxyConfig
import com.proxyflow.app.protocol.ProtocolFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * 用户态 TCP/IP 转发栈。
 *
 * TUN 中拿到的是原始 IP 报文，这里模拟"对端主机"完成 TCP 握手，
 * 并把载荷通过可扩展的代理协议隧道转发出去。
 */
class TcpStack(
    private val vpn: VpnService,
    private val config: ProxyConfig,
    private val output: FileOutputStream,
    private val onTraffic: (tx: Long, rx: Long) -> Unit,
    private val onConnectionCount: (Int) -> Unit,
) {
    private data class Key(
        val clientIp: ByteArray,
        val clientPort: Int,
        val serverIp: ByteArray,
        val serverPort: Int,
    ) {
        override fun equals(other: Any?): Boolean = other is Key &&
            clientPort == other.clientPort && serverPort == other.serverPort &&
            clientIp.contentEquals(other.clientIp) && serverIp.contentEquals(other.serverIp)

        override fun hashCode(): Int {
            var r = clientPort * 31 + serverPort
            r = r * 31 + clientIp.contentHashCode()
            return r * 31 + serverIp.contentHashCode()
        }
    }

    private enum class State { SYN_RECEIVED, ESTABLISHED }

    private inner class Conn(val key: Key, val clientIsn: Long) {
        val serverIsn: Long = Random.nextInt(1, Int.MAX_VALUE).toLong()
        var state: State = State.SYN_RECEIVED
        var clientSeq: Long = (clientIsn + 1) and MASK
        var serverSeq: Long = (serverIsn + 1) and MASK

        @Volatile
        var socket: Socket? = null

        @Volatile
        var closed = false

        private val pending = ByteArrayOutputStream()

        fun writeToProxy(data: ByteArray) {
            val s = socket
            if (s == null) {
                synchronized(pending) { pending.write(data) }
            } else {
                s.getOutputStream().write(data)
                s.getOutputStream().flush()
            }
        }

        fun flushPending(s: Socket) {
            synchronized(pending) {
                val bytes = pending.toByteArray()
                if (bytes.isNotEmpty()) {
                    s.getOutputStream().write(bytes)
                    s.getOutputStream().flush()
                    pending.reset()
                }
            }
        }
    }

    private val connections = ConcurrentHashMap<Key, Conn>()
    private val writeLock = Any()
    private val job = SupervisorJob()
    private val scope = CoroutineScope(job + Dispatchers.IO)

    fun handle(packet: ByteArray, length: Int) {
        val ip = Packets.parseIp(packet, length) ?: return
        when (ip.protocol) {
            Packets.IPPROTO_TCP -> handleTcp(packet, ip)
            Packets.IPPROTO_UDP -> handleUdp(packet, ip)
        }
    }

    private fun handleTcp(packet: ByteArray, ip: Packets.Ip) {
        val (tcp, payloadStart) = Packets.parseTcp(packet, 0, ip) ?: return
        val key = Key(ip.src, tcp.srcPort, ip.dst, tcp.dstPort)
        val flags = tcp.flags

        if (flags and Packets.Flag.RST != 0) {
            connections.remove(key)?.let { closeConn(it) }
            return
        }

        // 三次握手第一步：回复 SYN-ACK
        if (flags and Packets.Flag.SYN != 0 && flags and Packets.Flag.ACK == 0) {
            val conn = Conn(key, tcp.seq)
            connections[key] = conn
            sendSynAck(conn)
            onConnectionCount(connections.size)
            return
        }

        val conn = connections[key] ?: run {
            sendRst(ip.src, ip.dst, tcp.srcPort, tcp.dstPort, tcp.seq)
            return
        }
        if (conn.closed) {
            connections.remove(key)
            return
        }

        // 三次握手第三步：客户端确认，启动代理隧道
        if (conn.state == State.SYN_RECEIVED && flags and Packets.Flag.ACK != 0) {
            conn.state = State.ESTABLISHED
            conn.clientSeq = tcp.seq
            startProxy(conn)
        }

        val payloadLen = (ip.totalLength - payloadStart).coerceAtLeast(0)
        if (payloadLen > 0) {
            val payload = packet.copyOfRange(payloadStart, ip.totalLength)
            conn.clientSeq = (tcp.seq + payloadLen) and MASK
            try {
                conn.writeToProxy(payload)
                onTraffic(payloadLen.toLong(), 0)
            } catch (e: Exception) {
                sendRstConn(conn)
            }
            sendAck(conn)
        }

        if (flags and Packets.Flag.FIN != 0) {
            conn.clientSeq = (tcp.seq + 1) and MASK
            sendAck(conn)
            closeConn(conn)
        }
    }

    private fun startProxy(conn: Conn) {
        scope.launch {
            try {
                val protocol = ProtocolFactory.create(config.protocol)
                val host = Packets.ipString(conn.key.serverIp)
                val socket = protocol.createTunnel(
                    vpn, config, host, conn.key.serverPort, config.connectTimeout * 1000,
                )
                if (conn.closed) {
                    runCatching { socket.close() }
                    return@launch
                }
                conn.socket = socket
                conn.flushPending(socket)

                val buffer = ByteArray(16 * 1024)
                val input = socket.getInputStream()
                while (!conn.closed) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    if (n > 0) {
                        sendData(conn, buffer, n)
                        onTraffic(0, n.toLong())
                    }
                }
            } catch (e: Exception) {
                if (!conn.closed) sendRstConn(conn)
            } finally {
                closeConn(conn)
            }
        }
    }

    /** DNS 查询透传到物理网络，避免域名解析被送进隧道。 */
    private fun handleUdp(packet: ByteArray, ip: Packets.Ip) {
        val (udp, payloadStart) = Packets.parseUdp(packet, 0, ip) ?: return
        if (udp.dstPort != 53) return
        val payload = packet.copyOfRange(payloadStart, ip.totalLength)
        scope.launch {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket()
                if (!vpn.protect(socket)) return@launch
                socket.soTimeout = 5000
                socket.send(
                    DatagramPacket(payload, payload.size, InetAddress.getByAddress(ip.dst), udp.dstPort),
                )
                val buf = ByteArray(4096)
                val response = DatagramPacket(buf, buf.size)
                socket.receive(response)
                val data = response.data.copyOfRange(response.offset, response.offset + response.length)
                write(Packets.buildUdp(ip.dst, ip.src, 53, udp.srcPort, data))
            } catch (_: Exception) {
                // DNS 超时不影响 TCP 转发
            } finally {
                runCatching { socket?.close() }
            }
        }
    }

    private fun write(packet: ByteArray) {
        synchronized(writeLock) {
            output.write(packet)
            output.flush()
        }
    }

    private fun sendSynAck(conn: Conn) {
        val k = conn.key
        write(
            Packets.buildTcp(
                k.serverIp, k.clientIp, k.serverPort, k.clientPort,
                conn.serverIsn, (conn.clientIsn + 1) and MASK,
                Packets.Flag.SYN or Packets.Flag.ACK, 65535, withMss = true,
            ),
        )
    }

    private fun sendAck(conn: Conn) {
        val k = conn.key
        write(
            Packets.buildTcp(
                k.serverIp, k.clientIp, k.serverPort, k.clientPort,
                conn.serverSeq, conn.clientSeq, Packets.Flag.ACK, 65535,
            ),
        )
    }

    private fun sendData(conn: Conn, buffer: ByteArray, length: Int) {
        val k = conn.key
        var offset = 0
        while (offset < length) {
            val chunk = minOf(length - offset, 1400)
            synchronized(writeLock) {
                if (conn.closed) return
                output.write(
                    Packets.buildTcp(
                        k.serverIp, k.clientIp, k.serverPort, k.clientPort,
                        conn.serverSeq, conn.clientSeq,
                        Packets.Flag.PSH or Packets.Flag.ACK, 65535,
                        buffer, offset, chunk,
                    ),
                )
                output.flush()
                conn.serverSeq = (conn.serverSeq + chunk) and MASK
            }
            offset += chunk
        }
    }

    private fun sendRst(src: ByteArray, dst: ByteArray, sport: Int, dport: Int, seq: Long) {
        write(
            Packets.buildTcp(
                dst, src, dport, sport, 0, (seq + 1) and MASK,
                Packets.Flag.RST or Packets.Flag.ACK, 0,
            ),
        )
    }

    private fun sendRstConn(conn: Conn) {
        val k = conn.key
        write(
            Packets.buildTcp(
                k.serverIp, k.clientIp, k.serverPort, k.clientPort,
                conn.serverSeq, conn.clientSeq, Packets.Flag.RST or Packets.Flag.ACK, 0,
            ),
        )
    }

    private fun closeConn(conn: Conn) {
        if (conn.closed) return
        conn.closed = true
        runCatching { conn.socket?.close() }
        connections.remove(conn.key)
        onConnectionCount(connections.size)
    }

    fun shutdown() {
        connections.values.toList().forEach { closeConn(it) }
        job.cancel()
    }

    private companion object {
        const val MASK = 0xFFFFFFFFL
    }
}
