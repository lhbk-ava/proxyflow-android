package com.proxyflow.app.vpn

import kotlin.random.Random

/** IPv4 / TCP / UDP 报文解析与构造工具（用户态协议栈的基础）。 */
object Packets {
    const val IPPROTO_TCP = 6
    const val IPPROTO_UDP = 17

    object Flag {
        const val FIN = 1
        const val SYN = 2
        const val RST = 4
        const val PSH = 8
        const val ACK = 16
    }

    data class Ip(
        val src: ByteArray,
        val dst: ByteArray,
        val protocol: Int,
        val ihl: Int,
        val totalLength: Int,
    )

    data class Tcp(
        val srcPort: Int,
        val dstPort: Int,
        val seq: Long,
        val ack: Long,
        val offset: Int,
        val flags: Int,
        val window: Int,
    )

    data class Udp(
        val srcPort: Int,
        val dstPort: Int,
        val length: Int,
    )

    fun u16(b: ByteArray, i: Int): Int =
        ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    fun u32(b: ByteArray, i: Int): Long =
        ((b[i].toLong() and 0xFF) shl 24) or
            ((b[i + 1].toLong() and 0xFF) shl 16) or
            ((b[i + 2].toLong() and 0xFF) shl 8) or
            (b[i + 3].toLong() and 0xFF)

    fun put16(b: ByteArray, i: Int, v: Int) {
        b[i] = ((v ushr 8) and 0xFF).toByte()
        b[i + 1] = (v and 0xFF).toByte()
    }

    fun put32(b: ByteArray, i: Int, v: Long) {
        b[i] = ((v ushr 24) and 0xFF).toByte()
        b[i + 1] = ((v ushr 16) and 0xFF).toByte()
        b[i + 2] = ((v ushr 8) and 0xFF).toByte()
        b[i + 3] = (v and 0xFF).toByte()
    }

    fun ipString(ip: ByteArray): String = ip.joinToString(".") { (it.toInt() and 0xFF).toString() }

    fun parseIp(packet: ByteArray, length: Int): Ip? {
        if (length < 20 || (packet[0].toInt() ushr 4) != 4) return null
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || ihl > length) return null
        val total = u16(packet, 2)
        if (total < ihl || total > length) return null
        return Ip(
            src = packet.copyOfRange(12, 16),
            dst = packet.copyOfRange(16, 20),
            protocol = packet[9].toInt() and 0xFF,
            ihl = ihl,
            totalLength = total,
        )
    }

    /** 返回 TCP 头及载荷起始下标。 */
    fun parseTcp(packet: ByteArray, ipStart: Int, ip: Ip): Pair<Tcp, Int>? {
        val t = ipStart + ip.ihl
        val end = ipStart + ip.totalLength
        if (t + 20 > end) return null
        val offset = ((packet[t + 12].toInt() and 0xF0) ushr 4) * 4
        if (offset < 20 || t + offset > end) return null
        return Tcp(
            srcPort = u16(packet, t),
            dstPort = u16(packet, t + 2),
            seq = u32(packet, t + 4),
            ack = u32(packet, t + 8),
            offset = offset,
            flags = packet[t + 13].toInt() and 0xFF,
            window = u16(packet, t + 14),
        ) to (t + offset)
    }

    fun parseUdp(packet: ByteArray, ipStart: Int, ip: Ip): Pair<Udp, Int>? {
        val u = ipStart + ip.ihl
        val end = ipStart + ip.totalLength
        if (u + 8 > end) return null
        val len = u16(packet, u + 4)
        if (len < 8 || u + len > end) return null
        return Udp(u16(packet, u), u16(packet, u + 2), len) to (u + 8)
    }

    private fun checksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) sum += (data[i].toInt() and 0xFF) shl 8
        while ((sum ushr 16) != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
        return (sum.inv() and 0xFFFF).toInt()
    }

    private fun tcpChecksum(
        src: ByteArray,
        dst: ByteArray,
        buf: ByteArray,
        offset: Int,
        length: Int,
    ): Int {
        var sum = 0L
        sum += ((src[0].toInt() and 0xFF) shl 8) or (src[1].toInt() and 0xFF)
        sum += ((src[2].toInt() and 0xFF) shl 8) or (src[3].toInt() and 0xFF)
        sum += ((dst[0].toInt() and 0xFF) shl 8) or (dst[1].toInt() and 0xFF)
        sum += ((dst[2].toInt() and 0xFF) shl 8) or (dst[3].toInt() and 0xFF)
        sum += IPPROTO_TCP.toLong()
        sum += length.toLong()
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) sum += (buf[i].toInt() and 0xFF) shl 8
        while ((sum ushr 16) != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
        return (sum.inv() and 0xFFFF).toInt()
    }

    private val mssOption = byteArrayOf(2, 4, 5, 0xB4.toByte()) // MSS 1460

    /** 构造一个完整的 IPv4 + TCP 报文。options 仅用于 SYN-ACK 的 MSS 协商。 */
    fun buildTcp(
        src: ByteArray,
        dst: ByteArray,
        srcPort: Int,
        dstPort: Int,
        seq: Long,
        ack: Long,
        flags: Int,
        window: Int,
        payload: ByteArray = EMPTY,
        payloadOffset: Int = 0,
        payloadLength: Int = payload.size,
        withMss: Boolean = false,
    ): ByteArray {
        val opts = if (withMss) mssOption else EMPTY
        val tcpLen = 20 + opts.size + payloadLength
        val total = 20 + tcpLen
        val out = ByteArray(total)

        out[0] = 0x45
        put16(out, 2, total)
        put16(out, 4, Random.nextInt(0x7FFF) + 1)
        put16(out, 6, 0x4000) // Don't Fragment
        out[8] = 64
        out[9] = IPPROTO_TCP.toByte()
        System.arraycopy(src, 0, out, 12, 4)
        System.arraycopy(dst, 0, out, 16, 4)
        put16(out, 10, checksum(out, 0, 20))

        val t = 20
        put16(out, t, srcPort)
        put16(out, t + 2, dstPort)
        put32(out, t + 4, seq)
        put32(out, t + 8, ack)
        out[t + 12] = ((20 + opts.size) / 4 shl 4).toByte()
        out[t + 13] = flags.toByte()
        put16(out, t + 14, window)
        put16(out, t + 16, 0)
        put16(out, t + 18, 0)
        if (opts.isNotEmpty()) System.arraycopy(opts, 0, out, t + 20, opts.size)
        if (payloadLength > 0) System.arraycopy(payload, payloadOffset, out, t + 20 + opts.size, payloadLength)
        var c = tcpChecksum(src, dst, out, t, tcpLen)
        if (c == 0) c = 0xFFFF
        put16(out, t + 16, c)
        return out
    }

    /** 构造 UDP 报文（IPv4 下校验和置 0 合法）。 */
    fun buildUdp(
        src: ByteArray,
        dst: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val total = 20 + 8 + payload.size
        val out = ByteArray(total)
        out[0] = 0x45
        put16(out, 2, total)
        put16(out, 4, Random.nextInt(0x7FFF) + 1)
        out[8] = 64
        out[9] = IPPROTO_UDP.toByte()
        System.arraycopy(src, 0, out, 12, 4)
        System.arraycopy(dst, 0, out, 16, 4)
        put16(out, 10, checksum(out, 0, 20))

        val u = 20
        put16(out, u, srcPort)
        put16(out, u + 2, dstPort)
        put16(out, u + 4, 8 + payload.size)
        put16(out, u + 6, 0)
        if (payload.isNotEmpty()) System.arraycopy(payload, 0, out, u + 8, payload.size)
        return out
    }

    private val EMPTY = ByteArray(0)
}
