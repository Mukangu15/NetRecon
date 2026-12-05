package com.example.model

enum class DeviceCategory(val labelFr: String) {
    ROUTER("PASSERELLE / BOX"),
    PHONE("MOBILE / TABLETTE"),
    COMPUTER("ORDINATEUR / SERVEUR"),
    TV_MEDIA("TV / MULTIMÉDIA"),
    PRINTER("IMPRIMANTE"),
    IOT("OBJET CONNECTÉ (IoT)"),
    UNKNOWN("NŒUD RÉSEAU"),
}

enum class DiscoveryMethod(val badge: String) {
    LOCAL("LOCAL"),
    ICMP("ICMP"),
    TCP_PROBE("TCP"),
    MDNS("mDNS"),
    UPNP("UPnP"),
    NETBIOS("NBNS"),
    ARP("ARP"),
    RDNS("rDNS"),
}

enum class LogLevel(val prefix: String) {
    INFO("[INF]"),
    DISCOVERY("[+OK]"),
    PROTOCOL("[PKT]"),
    WARN("[WRN]"),
    ERROR("[ERR]"),
}

data class WifiNetworkInfo(
    val isWifiConnected: Boolean = false,
    val ssid: String? = null,
    val isSsidMasked: Boolean = false,
    val bssid: String? = null,
    val localIp: String? = null,
    val gatewayIp: String? = null,
    val subnetMask: String? = null,
    val cidr: String? = null,
    val prefixLength: Int = 24,
    val dnsServers: List<String> = emptyList(),
    val interfaceName: String? = null,
    val linkSpeedMbps: Int? = null,
    val frequencyMhz: Int? = null,
    val rssiDbm: Int? = null,
) {
    val bandLabel: String
        get() = when {
            frequencyMhz == null -> "--"
            frequencyMhz >= 5925 -> "6 GHz"
            frequencyMhz >= 4900 -> "5 GHz"
            frequencyMhz >= 2400 -> "2.4 GHz"
            else -> "$frequencyMhz MHz"
        }

    val signalQualityPercent: Int
        get() = rssiDbm?.let { rssi ->
            when {
                rssi >= -50 -> 100
                rssi <= -100 -> 0
                else -> 2 * (rssi + 100)
            }
        } ?: 0
}

data class PortScanResult(
    val port: Int,
    val serviceName: String,
    val isOpen: Boolean,
    val banner: String? = null,
    val latencyMs: Long = 0,
)

data class PingSample(
    val sequence: Int,
    val latencyMs: Long?,
    val success: Boolean,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class DiscoveredDevice(
    val ipAddress: String,
    val hostName: String? = null,
    val mdnsName: String? = null,
    val netbiosName: String? = null,
    val upnpName: String? = null,
    val upnpModel: String? = null,
    val macAddress: String? = null,
    val vendor: String? = null,
    val customAlias: String? = null,
    val isGateway: Boolean = false,
    val isLocalDevice: Boolean = false,
    val latencyMs: Long? = null,
    val openPorts: List<PortScanResult> = emptyList(),
    val discoveryMethods: Set<DiscoveryMethod> = emptySet(),
    val mdnsServices: Set<String> = emptySet(),
    val category: DeviceCategory = DeviceCategory.UNKNOWN,
    val lastSeenMs: Long = System.currentTimeMillis(),
) {
    val resolvedName: String
        get() = customAlias?.takeIf { it.isNotBlank() }
            ?: mdnsName?.takeIf { it.isNotBlank() }
            ?: upnpName?.takeIf { it.isNotBlank() }
            ?: netbiosName?.takeIf { it.isNotBlank() }
            ?: hostName?.takeIf { it.isNotBlank() && it != ipAddress }
            ?: when {
                isLocalDevice -> "CET APPAREIL (HÔTE LOCAL)"
                isGateway -> "PASSERELLE WI-FI / BOX"
                vendor != null -> "APPAREIL $vendor"
                else -> "HÔTE ANONYME"
            }

    val hasResolvedIdentity: Boolean
        get() = !customAlias.isNullOrBlank() ||
            !mdnsName.isNullOrBlank() ||
            !upnpName.isNullOrBlank() ||
            !netbiosName.isNullOrBlank() ||
            (!hostName.isNullOrBlank() && hostName != ipAddress) ||
            !vendor.isNullOrBlank()

    val numericIpKey: Long
        get() {
            val parts = ipAddress.split(".")
            if (parts.size != 4) return Long.MAX_VALUE
            return parts.fold(0L) { acc, part ->
                (acc shl 8) or (part.toLongOrNull() ?: 0L)
            }
        }
}

data class TerminalLogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
)
