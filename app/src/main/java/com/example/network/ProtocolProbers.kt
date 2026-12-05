package com.example.network

import com.example.model.DiscoveryMethod
import com.example.model.PortScanResult
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStreamReader
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class HostProbeResult(
    val ip: String,
    val isAlive: Boolean,
    val latencyMs: Long,
    val method: DiscoveryMethod?,
    val quickOpenPorts: List<PortScanResult> = emptyList(),
)

data class SsdpDiscoveryItem(
    val ip: String,
    val friendlyName: String?,
    val modelName: String?,
    val manufacturer: String?,
    val serverHeader: String?,
)

object ProtocolProbers {

    val COMMON_PORTS: List<Pair<Int, String>> = listOf(
        21 to "FTP",
        22 to "SSH",
        23 to "TELNET",
        53 to "DNS",
        80 to "HTTP",
        135 to "RPC",
        139 to "NETBIOS",
        443 to "HTTPS",
        445 to "SMB",
        548 to "AFP",
        554 to "RTSP",
        631 to "IPP",
        1883 to "MQTT",
        3000 to "DEV-HTTP",
        3306 to "MYSQL",
        3389 to "RDP",
        5000 to "UPnP/FLASK",
        5353 to "mDNS",
        5555 to "ADB",
        5900 to "VNC",
        8000 to "HTTP-ALT",
        8008 to "CAST",
        8009 to "CAST-TLS",
        8080 to "HTTP-PROXY",
        8443 to "HTTPS-ALT",
        9100 to "JETDIRECT",
        62078 to "APPLE-SYNC",
    )

    private val QUICK_DISCOVERY_PORTS = listOf(80, 443, 22, 445, 62078, 8008, 135, 139)

    /**
     * Probes if a LAN host is reachable using both ICMP/echo (isReachable) and fast TCP RST/SYN.
     * On a local Wi-Fi network, a closed TCP port immediately triggers ECONNREFUSED
     * (ConnectException) in <20ms, proving the host exists even when ICMP is firewalled.
     */
    suspend fun probeHostAlive(ip: String, timeoutMs: Int = 340): HostProbeResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val addr = try {
                InetAddress.getByName(ip)
            } catch (_: Exception) {
                return@withContext HostProbeResult(ip, false, 0, null)
            }

            // 1. ICMP / Echo reachability
            val icmpAlive = try {
                addr.isReachable(timeoutMs)
            } catch (_: Exception) {
                false
            }
            if (icmpAlive) {
                val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1)
                return@withContext HostProbeResult(ip, true, elapsed, DiscoveryMethod.ICMP)
            }

            // 2. Fast TCP Connect probe (SYN -> ACK or RST) across OS-characteristic ports
            val openPorts = mutableListOf<PortScanResult>()
            var tcpResponded = false
            var bestLatency = 0L

            for (port in QUICK_DISCOVERY_PORTS) {
                val pStart = System.currentTimeMillis()
                val socket = Socket()
                try {
                    socket.connect(InetSocketAddress(addr, port), 130)
                    val elapsed = (System.currentTimeMillis() - pStart).coerceAtLeast(1)
                    tcpResponded = true
                    bestLatency = elapsed
                    val svc = COMMON_PORTS.firstOrNull { it.first == port }?.second ?: "TCP"
                    openPorts.add(PortScanResult(port = port, serviceName = svc, isOpen = true, latencyMs = elapsed))
                    break
                } catch (_: ConnectException) {
                    // Connection refused = TCP RST received! Host is definitely alive.
                    val elapsed = (System.currentTimeMillis() - pStart).coerceAtLeast(1)
                    tcpResponded = true
                    bestLatency = elapsed
                    break
                } catch (_: SocketTimeoutException) {
                    // Timeout -> try next quick port
                } catch (_: Exception) {
                    // Unreachable or permission error
                } finally {
                    try {
                        socket.close()
                    } catch (_: Exception) {
                    }
                }
            }

            if (tcpResponded) {
                HostProbeResult(
                    ip = ip,
                    isAlive = true,
                    latencyMs = bestLatency,
                    method = DiscoveryMethod.TCP_PROBE,
                    quickOpenPorts = openPorts,
                )
            } else {
                HostProbeResult(ip, false, 0, null)
            }
        }

    /**
     * Resolves device hostname via:
     * 1) Direct DNS PTR query to the local router/gateway (DHCP lease table!)
     * 2) Android system reverse DNS (InetAddress.canonicalHostName)
     */
    suspend fun resolveReverseDns(ip: String, gatewayIp: String? = null): String? =
        withContext(Dispatchers.IO) {
            if (!gatewayIp.isNullOrBlank()) {
                queryDnsPtr(targetIp = ip, dnsServerIp = gatewayIp, port = 53, timeoutMs = 350)?.let {
                    return@withContext it
                }
            }
            try {
                val addr = InetAddress.getByName(ip)
                val canonical = addr.canonicalHostName
                if (canonical.isNotBlank() && canonical != ip) {
                    cleanHostSuffix(canonical)
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Sends a direct unicast mDNS PTR query (UDP 5353) to the target host itself.
     * Crucially works across 2.4 GHz <-> 5 GHz Wi-Fi bridges even when router multicast is filtered!
     */
    suspend fun queryUnicastMdnsPtr(targetIp: String, timeoutMs: Int = 350): String? =
        withContext(Dispatchers.IO) {
            queryDnsPtr(targetIp = targetIp, dnsServerIp = targetIp, port = 5353, timeoutMs = timeoutMs)
        }

    private fun queryDnsPtr(
        targetIp: String,
        dnsServerIp: String,
        port: Int,
        timeoutMs: Int,
    ): String? {
        val parts = targetIp.split(".")
        if (parts.size != 4) return null
        val reverseLabels = listOf(parts[3], parts[2], parts[1], parts[0], "in-addr", "arpa")

        var socket: DatagramSocket? = null
        return try {
            val baos = ByteArrayOutputStream()
            // DNS Header (12 bytes)
            baos.write(if (port == 5353) 0x00 else 0x13)
            baos.write(if (port == 5353) 0x00 else 0x37)
            baos.write(if (port == 5353) 0x00 else 0x01) // RD=1 for unicast DNS
            baos.write(0x00)
            baos.write(0x00); baos.write(0x01) // QDCOUNT = 1
            baos.write(0x00); baos.write(0x00) // ANCOUNT = 0
            baos.write(0x00); baos.write(0x00) // NSCOUNT = 0
            baos.write(0x00); baos.write(0x00) // ARCOUNT = 0

            for (label in reverseLabels) {
                val bytes = label.toByteArray(Charsets.US_ASCII)
                baos.write(bytes.size)
                baos.write(bytes)
            }
            baos.write(0x00) // End of QNAME
            baos.write(0x00); baos.write(0x0C) // QTYPE = PTR (12)
            baos.write(0x00); baos.write(0x01) // QCLASS = IN (1)

            val query = baos.toByteArray()
            socket = DatagramSocket()
            socket.soTimeout = timeoutMs
            val serverAddr = InetAddress.getByName(dnsServerIp)
            socket.send(DatagramPacket(query, query.size, serverAddr, port))

            val buf = ByteArray(1024)
            val resp = DatagramPacket(buf, buf.size)
            socket.receive(resp)
            parseDnsPtrResponse(buf, resp.length)
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun parseDnsPtrResponse(data: ByteArray, length: Int): String? {
        if (length < 12) return null
        val qdCount = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
        val anCount = ((data[6].toInt() and 0xFF) shl 8) or (data[7].toInt() and 0xFF)
        if (anCount <= 0) return null

        var offset = 12
        repeat(qdCount) {
            offset = skipDnsName(data, length, offset)
            if (offset < 0 || offset + 4 > length) return null
            offset += 4 // QTYPE + QCLASS
        }

        repeat(anCount) {
            offset = skipDnsName(data, length, offset)
            if (offset < 0 || offset + 10 > length) return null
            val type = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
            val rdLength = ((data[offset + 8].toInt() and 0xFF) shl 8) or (data[offset + 9].toInt() and 0xFF)
            offset += 10
            if (offset + rdLength > length) return null

            if (type == 12 && rdLength > 0) { // PTR
                val decoded = readDnsName(data, length, offset)
                if (!decoded.isNullOrBlank()) {
                    return cleanHostSuffix(decoded)
                }
            }
            offset += rdLength
        }
        return null
    }

    private fun skipDnsName(data: ByteArray, length: Int, startOffset: Int): Int {
        var offset = startOffset
        var jumps = 0
        while (offset < length && jumps < 32) {
            val len = data[offset].toInt() and 0xFF
            if (len == 0) return offset + 1
            if ((len and 0xC0) == 0xC0) {
                return if (offset + 1 < length) offset + 2 else -1
            }
            offset += 1 + len
            jumps++
        }
        return -1
    }

    private fun readDnsName(data: ByteArray, length: Int, startOffset: Int): String? {
        val labels = mutableListOf<String>()
        var offset = startOffset
        val visited = mutableSetOf<Int>()
        while (offset in 0 until length) {
            if (!visited.add(offset)) break
            val len = data[offset].toInt() and 0xFF
            if (len == 0) break
            if ((len and 0xC0) == 0xC0) {
                if (offset + 1 >= length) break
                val ptr = ((len and 0x3F) shl 8) or (data[offset + 1].toInt() and 0xFF)
                offset = ptr
            } else {
                if (offset + 1 + len > length) break
                labels.add(String(data, offset + 1, len, Charsets.UTF_8))
                offset += 1 + len
            }
        }
        return if (labels.isEmpty()) null else labels.joinToString(".")
    }

    private fun cleanHostSuffix(raw: String): String {
        return raw.trim()
            .removeSuffix(".")
            .removeSuffix(".local")
            .removeSuffix(".home")
            .removeSuffix(".lan")
            .removeSuffix(".arpa")
            .trim()
    }

    /**
     * Queries NetBIOS Name Service (UDP 137) NBSTAT packet to extract Windows / Samba / Router names.
     */
    suspend fun queryNetBiosName(ip: String, timeoutMs: Int = 350): String? =
        withContext(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket()
                socket.soTimeout = timeoutMs
                val query = byteArrayOf(
                    0xA2.toByte(), 0x48,
                    0x00, 0x00,
                    0x00, 0x01,
                    0x00, 0x00,
                    0x00, 0x00,
                    0x00, 0x00,
                    0x20,
                    0x43, 0x4B,
                    0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                    0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                    0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                    0x41, 0x41, 0x41, 0x41,
                    0x00,
                    0x00, 0x21,
                    0x00, 0x01,
                )
                val target = InetAddress.getByName(ip)
                val packet = DatagramPacket(query, query.size, target, 137)
                socket.send(packet)

                val buffer = ByteArray(1024)
                val response = DatagramPacket(buffer, buffer.size)
                socket.receive(response)
                parseNetBiosResponse(buffer, response.length)
            } catch (_: Exception) {
                null
            } finally {
                try {
                    socket?.close()
                } catch (_: Exception) {
                }
            }
        }

    private fun parseNetBiosResponse(data: ByteArray, length: Int): String? {
        if (length < 57) return null
        var offset = 12
        if (offset >= length) return null
        val nameLen = data[offset].toInt() and 0xFF
        offset += 1 + nameLen + 1 + 10
        if (offset >= length) return null
        val numNames = data[offset].toInt() and 0xFF
        offset += 1

        for (i in 0 until numNames) {
            if (offset + 18 > length) break
            val rawName = String(data, offset, 15, Charsets.US_ASCII).trim()
            val suffix = data[offset + 15].toInt() and 0xFF
            val flags = ((data[offset + 16].toInt() and 0xFF) shl 8) or (data[offset + 17].toInt() and 0xFF)
            val isGroup = (flags and 0x8000) != 0
            if (!isGroup && (suffix == 0x00 || suffix == 0x20) && rawName.isNotBlank()) {
                return rawName
            }
            offset += 18
        }
        return null
    }

    /**
     * Probes Google Cast (:8008/setup/eureka_info) or local HTTP (<title>) for a friendly device name.
     */
    suspend fun probeHttpDeviceName(ip: String): String? = withContext(Dispatchers.IO) {
        // 1. Google Cast / Google Home JSON endpoint
        fetchCastName(ip)?.let { return@withContext it }

        // 2. Local HTTP <title> (routers, printers, NAS, smart IoT web UIs)
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("http://$ip:80/").openConnection() as HttpURLConnection).apply {
                connectTimeout = 350
                readTimeout = 450
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            if (conn.responseCode in 200..399) {
                val snippet = conn.inputStream.bufferedReader().use { reader ->
                    val chars = CharArray(2048)
                    val read = reader.read(chars)
                    if (read > 0) String(chars, 0, read) else ""
                }
                val title = Regex("<title>\\s*([^<]+?)\\s*</title>", RegexOption.IGNORE_CASE)
                    .find(snippet)
                    ?.groupValues?.getOrNull(1)
                    ?.trim()
                if (!title.isNullOrBlank() &&
                    !title.equals("404", ignoreCase = true) &&
                    !title.equals("Error", ignoreCase = true) &&
                    !title.contains("Not Found", ignoreCase = true)
                ) {
                    return@withContext title.take(42)
                }
            }
        } catch (_: Exception) {
        } finally {
            conn?.disconnect()
        }
        null
    }

    private fun fetchCastName(ip: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL("http://$ip:8008/setup/eureka_info").openConnection() as HttpURLConnection).apply {
                connectTimeout = 300
                readTimeout = 400
                requestMethod = "GET"
            }
            if (conn.responseCode in 200..299) {
                val json = conn.inputStream.bufferedReader().use { it.readText() }
                Regex("\"name\"\\s*:\\s*\"([^\"]+)\"")
                    .find(json)
                    ?.groupValues?.getOrNull(1)
                    ?.trim()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Reads /proc/net/arp and falls back to `ip neigh` when allowed by Android SELinux policy.
     */
    suspend fun readArpTable(): Map<String, String> = withContext(Dispatchers.IO) {
        val result = mutableMapOf<String, String>()
        try {
            val file = File("/proc/net/arp")
            if (file.exists() && file.canRead()) {
                BufferedReader(InputStreamReader(file.inputStream())).use { reader ->
                    reader.readLine()
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        val tokens = line!!.trim().split(Regex("\\s+"))
                        if (tokens.size >= 4) {
                            val ip = tokens[0]
                            val mac = tokens[3].uppercase()
                            if (mac != "00:00:00:00:00:00" && mac.contains(":")) {
                                result[ip] = mac
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        if (result.isEmpty()) {
            try {
                val process = ProcessBuilder("ip", "neigh").redirectErrorStream(true).start()
                BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                    var line: String?
                    while (reader.readLine().also { line = it } != null) {
                        // Format: 192.168.1.1 dev wlan0 lladdr aa:bb:cc:dd:ee:ff REACHABLE
                        val match = Regex("^(\\d+\\.\\d+\\.\\d+\\.\\d+)\\s+.*lladdr\\s+([0-9a-fA-F:]{17})").find(line!!.trim())
                        if (match != null) {
                            val ip = match.groupValues[1]
                            val mac = match.groupValues[2].uppercase()
                            if (mac != "00:00:00:00:00:00") {
                                result[ip] = mac
                            }
                        }
                    }
                }
                process.destroy()
            } catch (_: Exception) {
            }
        }
        result
    }

    /**
     * Performs SSDP / UPnP M-SEARCH multicast discovery on 239.255.255.250:1900.
     */
    suspend fun discoverSsdpDevices(
        listenDurationMs: Long = 2400L,
        onDiscovered: (SsdpDiscoveryItem) -> Unit,
    ) = withContext(Dispatchers.IO) {
        var socket: MulticastSocket? = null
        val seenLocations = mutableSetOf<String>()
        val seenIps = mutableSetOf<String>()
        try {
            socket = MulticastSocket()
            socket.soTimeout = 450
            val group = InetAddress.getByName("239.255.255.250")
            val searchMessage = (
                "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 2\r\n" +
                    "ST: ssdp:all\r\n\r\n"
                ).toByteArray(Charsets.UTF_8)
            val sendPacket = DatagramPacket(searchMessage, searchMessage.size, group, 1900)
            socket.send(sendPacket)

            val deadline = System.currentTimeMillis() + listenDurationMs
            val buf = ByteArray(2048)

            while (System.currentTimeMillis() < deadline) {
                try {
                    val recv = DatagramPacket(buf, buf.size)
                    socket.receive(recv)
                    val ip = recv.address?.hostAddress ?: continue
                    val payload = String(recv.data, 0, recv.length, Charsets.UTF_8)
                    val location = extractHeader(payload, "LOCATION")
                    val server = extractHeader(payload, "SERVER")

                    val dedupeKey = "$ip|${location ?: ""}"
                    if (seenLocations.add(dedupeKey)) {
                        var friendlyName: String? = null
                        var modelName: String? = null
                        var manufacturer: String? = null

                        if (location != null && seenIps.add(ip)) {
                            val xmlMeta = fetchUpnpDeviceMeta(location)
                            friendlyName = xmlMeta.first
                            modelName = xmlMeta.second
                            manufacturer = xmlMeta.third
                        }

                        onDiscovered(
                            SsdpDiscoveryItem(
                                ip = ip,
                                friendlyName = friendlyName,
                                modelName = modelName,
                                manufacturer = manufacturer,
                                serverHeader = server,
                            ),
                        )
                    }
                } catch (_: SocketTimeoutException) {
                }
            }
        } catch (_: Exception) {
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun extractHeader(payload: String, headerName: String): String? {
        val regex = Regex("(?im)^$headerName:\\s*(.+)$")
        return regex.find(payload)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun fetchUpnpDeviceMeta(locationUrl: String): Triple<String?, String?, String?> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(locationUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 900
                readTimeout = 900
                requestMethod = "GET"
            }
            if (conn.responseCode in 200..299) {
                val xml = conn.inputStream.bufferedReader().use { it.readText() }
                val friendly = extractXmlTag(xml, "friendlyName")
                val model = extractXmlTag(xml, "modelName")
                val mfg = extractXmlTag(xml, "manufacturer")
                Triple(friendly, model, mfg)
            } else {
                Triple(null, null, null)
            }
        } catch (_: Exception) {
            Triple(null, null, null)
        } finally {
            conn?.disconnect()
        }
    }

    private fun extractXmlTag(xml: String, tag: String): String? {
        val regex = Regex("<$tag>\\s*([^<]+?)\\s*</$tag>", RegexOption.IGNORE_CASE)
        return regex.find(xml)?.groupValues?.getOrNull(1)?.trim()
    }

    suspend fun scanPort(ip: String, port: Int, serviceName: String, timeoutMs: Int = 350): PortScanResult =
        withContext(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val socket = Socket()
            try {
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                val latency = (System.currentTimeMillis() - start).coerceAtLeast(1)
                val banner = grabBanner(socket, port)
                PortScanResult(
                    port = port,
                    serviceName = serviceName,
                    isOpen = true,
                    banner = banner,
                    latencyMs = latency,
                )
            } catch (_: Exception) {
                PortScanResult(
                    port = port,
                    serviceName = serviceName,
                    isOpen = false,
                    latencyMs = 0,
                )
            } finally {
                try {
                    socket.close()
                } catch (_: Exception) {
                }
            }
        }

    private fun grabBanner(socket: Socket, port: Int): String? {
        return try {
            socket.soTimeout = 350
            if (port in listOf(80, 8080, 8000, 8008, 3000, 5000)) {
                val out = socket.getOutputStream()
                out.write("HEAD / HTTP/1.0\r\n\r\n".toByteArray(Charsets.US_ASCII))
                out.flush()
            }
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val lines = mutableListOf<String>()
            for (i in 0 until 6) {
                val line = reader.readLine() ?: break
                if (line.isNotBlank()) lines.add(line.trim())
            }
            val serverLine = lines.firstOrNull { it.startsWith("Server:", ignoreCase = true) }
            (serverLine ?: lines.firstOrNull())?.take(64)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun pingHostOnce(ip: String, timeoutMs: Int = 1000): Long? = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            val addr = InetAddress.getByName(ip)
            if (addr.isReachable(timeoutMs)) {
                return@withContext (System.currentTimeMillis() - start).coerceAtLeast(1)
            }
        } catch (_: Exception) {
        }

        for (port in listOf(80, 443, 22, 53)) {
            val tStart = System.currentTimeMillis()
            val socket = Socket()
            try {
                socket.connect(InetSocketAddress(ip, port), 500)
                return@withContext (System.currentTimeMillis() - tStart).coerceAtLeast(1)
            } catch (_: ConnectException) {
                return@withContext (System.currentTimeMillis() - tStart).coerceAtLeast(1)
            } catch (_: Exception) {
            } finally {
                try {
                    socket.close()
                } catch (_: Exception) {
                }
            }
        }
        null
    }
}
