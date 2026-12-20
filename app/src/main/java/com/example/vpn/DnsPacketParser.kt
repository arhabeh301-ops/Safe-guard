package com.example.vpn

import java.net.InetAddress

data class ParsedDnsPacket(
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val dnsPayload: ByteArray,
    val transactionId: Int,
    val domain: String,
    val qType: Int,
    val qClass: Int,
    val questionEndOffset: Int,
)

object DnsPacketParser {

    private const val PROTO_UDP = 17
    private const val DNS_PORT = 53
    const val TYPE_A = 1

    fun parseIpv4UdpDns(buffer: ByteArray, length: Int): ParsedDnsPacket? {
        if (length < 28) return null
        val version = (buffer[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ipHeaderLen = (buffer[0].toInt() and 0x0F) * 4
        if (ipHeaderLen < 20 || length < ipHeaderLen + 8 + 12) return null

        val protocol = buffer[9].toInt() and 0xFF
        if (protocol != PROTO_UDP) return null

        val srcIp = buffer.copyOfRange(12, 16)
        val dstIp = buffer.copyOfRange(16, 20)

        val udpOffset = ipHeaderLen
        val srcPort = readUInt16(buffer, udpOffset)
        val dstPort = readUInt16(buffer, udpOffset + 2)
        if (dstPort != DNS_PORT) return null

        val udpLength = readUInt16(buffer, udpOffset + 4)
        val dnsOffset = udpOffset + 8
        val dnsLength = (udpLength - 8).coerceAtMost(length - dnsOffset)
        if (dnsLength < 12) return null

        val dnsPayload = buffer.copyOfRange(dnsOffset, dnsOffset + dnsLength)
        val transactionId = readUInt16(dnsPayload, 0)
        val flags = readUInt16(dnsPayload, 2)
        // Skip responses (QR bit == 1)
        if ((flags and 0x8000) != 0) return null

        val qdCount = readUInt16(dnsPayload, 4)
        if (qdCount < 1) return null

        val qnameResult = parseDomainName(dnsPayload, 12) ?: return null
        val (domain, afterName) = qnameResult
        if (afterName + 4 > dnsPayload.size) return null

        val qType = readUInt16(dnsPayload, afterName)
        val qClass = readUInt16(dnsPayload, afterName + 2)

        return ParsedDnsPacket(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
            transactionId = transactionId,
            domain = domain,
            qType = qType,
            qClass = qClass,
            questionEndOffset = afterName + 4,
        )
    }

    fun buildNxDomainResponse(query: ParsedDnsPacket): ByteArray {
        val questionSection = query.dnsPayload.copyOfRange(0, query.questionEndOffset)
        val dnsResp = questionSection.copyOf()
        // Set QR=1, Opcode=0, AA=0, TC=0, RD=original, RA=1, Z=0, RCODE=3 (NXDOMAIN)
        val rdBit = dnsResp[2].toInt() and 0x01
        dnsResp[2] = (0x80 or rdBit).toByte()
        dnsResp[3] = 0x83.toByte() // RA=1, RCODE=3
        // ANCOUNT = 0, NSCOUNT = 0, ARCOUNT = 0
        for (i in 6 until 12) dnsResp[i] = 0
        return wrapIpv4Udp(query.dstIp, query.srcIp, query.dstPort, query.srcPort, dnsResp)
    }

    fun buildSafeSearchResponse(query: ParsedDnsPacket, ipv4Address: String): ByteArray {
        val questionSection = query.dnsPayload.copyOfRange(0, query.questionEndOffset)
        val rdBit = questionSection[2].toInt() and 0x01

        // For non-A queries (AAAA, HTTPS, SVCB), return NOERROR with 0 answers to force IPv4 SafeSearch VIP
        if (query.qType != TYPE_A) {
            val dnsResp = questionSection.copyOf()
            dnsResp[2] = (0x80 or rdBit).toByte()
            dnsResp[3] = 0x80.toByte() // RA=1, NOERROR
            for (i in 6 until 12) dnsResp[i] = 0
            return wrapIpv4Udp(query.dstIp, query.srcIp, query.dstPort, query.srcPort, dnsResp)
        }

        val ipBytes = InetAddress.getByName(ipv4Address).address
        val answer = ByteArray(16)
        // Pointer to question name at offset 12 (0xC00C)
        answer[0] = 0xC0.toByte()
        answer[1] = 0x0C.toByte()
        // TYPE = A (1)
        answer[2] = 0x00; answer[3] = 0x01
        // CLASS = IN (1)
        answer[4] = 0x00; answer[5] = 0x01
        // TTL = 120 seconds
        answer[6] = 0x00; answer[7] = 0x00; answer[8] = 0x00; answer[9] = 0x78
        // RDLENGTH = 4
        answer[10] = 0x00; answer[11] = 0x04
        System.arraycopy(ipBytes, 0, answer, 12, 4)

        val dnsResp = ByteArray(questionSection.size + answer.size)
        System.arraycopy(questionSection, 0, dnsResp, 0, questionSection.size)
        System.arraycopy(answer, 0, dnsResp, questionSection.size, answer.size)
        dnsResp[2] = (0x80 or rdBit).toByte()
        dnsResp[3] = 0x80.toByte() // NOERROR
        // ANCOUNT = 1
        dnsResp[6] = 0x00; dnsResp[7] = 0x01
        // NSCOUNT = 0, ARCOUNT = 0
        for (i in 8 until 12) dnsResp[i] = 0

        return wrapIpv4Udp(query.dstIp, query.srcIp, query.dstPort, query.srcPort, dnsResp)
    }

    fun wrapUpstreamDnsResponse(query: ParsedDnsPacket, dnsResponsePayload: ByteArray): ByteArray {
        return wrapIpv4Udp(query.dstIp, query.srcIp, query.dstPort, query.srcPort, dnsResponsePayload)
    }

    private fun wrapIpv4Udp(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val ipHeaderLen = 20
        val udpLen = 8 + payload.size
        val totalLen = ipHeaderLen + udpLen
        val packet = ByteArray(totalLen)

        // IPv4 header
        packet[0] = 0x45.toByte() // Version 4, IHL 5
        packet[1] = 0x00
        writeUInt16(packet, 2, totalLen)
        packet[4] = 0x00; packet[5] = 0x00 // Identification
        packet[6] = 0x40.toByte(); packet[7] = 0x00 // Don't fragment
        packet[8] = 64.toByte() // TTL
        packet[9] = PROTO_UDP.toByte()
        packet[10] = 0x00; packet[11] = 0x00 // Checksum placeholder
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)
        val ipChecksum = computeChecksum(packet, 0, ipHeaderLen)
        writeUInt16(packet, 10, ipChecksum)

        // UDP header
        writeUInt16(packet, ipHeaderLen, srcPort)
        writeUInt16(packet, ipHeaderLen + 2, dstPort)
        writeUInt16(packet, ipHeaderLen + 4, udpLen)
        writeUInt16(packet, ipHeaderLen + 6, 0) // Checksum placeholder
        System.arraycopy(payload, 0, packet, ipHeaderLen + 8, payload.size)

        // Compute UDP checksum with IPv4 pseudo-header
        val udpChecksum = computeUdpChecksum(srcIp, dstIp, packet, ipHeaderLen, udpLen)
        writeUInt16(packet, ipHeaderLen + 6, if (udpChecksum == 0) 0xFFFF else udpChecksum)

        return packet
    }

    private fun parseDomainName(data: ByteArray, startOffset: Int): Pair<String, Int>? {
        val labels = ArrayList<String>()
        var offset = startOffset
        var endOffset = -1
        var jumps = 0

        while (offset < data.size && jumps < 16) {
            val len = data[offset].toInt() and 0xFF
            if (len == 0) {
                if (endOffset == -1) endOffset = offset + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (offset + 1 >= data.size) return null
                if (endOffset == -1) endOffset = offset + 2
                val pointer = ((len and 0x3F) shl 8) or (data[offset + 1].toInt() and 0xFF)
                offset = pointer
                jumps++
                continue
            }
            offset++
            if (offset + len > data.size) return null
            labels.add(String(data, offset, len, Charsets.US_ASCII))
            offset += len
        }
        if (endOffset == -1) return null
        return labels.joinToString(".") to endOffset
    }

    private fun readUInt16(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
    }

    private fun writeUInt16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = ((value ushr 8) and 0xFF).toByte()
        data[offset + 1] = (value and 0xFF).toByte()
    }

    private fun computeChecksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += readUInt16(data, i)
            i += 2
        }
        if (i < end) {
            sum += (data[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun computeUdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int,
    ): Int {
        var sum = 0
        sum += readUInt16(srcIp, 0)
        sum += readUInt16(srcIp, 2)
        sum += readUInt16(dstIp, 0)
        sum += readUInt16(dstIp, 2)
        sum += PROTO_UDP
        sum += udpLen

        var i = udpOffset
        val end = udpOffset + udpLen
        while (i + 1 < end) {
            sum += readUInt16(packet, i)
            i += 2
        }
        if (i < end) {
            sum += (packet[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }
}
