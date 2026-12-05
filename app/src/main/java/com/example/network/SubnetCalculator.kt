package com.example.network

import java.net.Inet4Address
import java.net.InetAddress

object SubnetCalculator {

    fun ipToInt(ip: String): Int? {
        val parts = ip.split(".")
        if (parts.size != 4) return null
        var result = 0
        for (part in parts) {
            val octet = part.toIntOrNull() ?: return null
            if (octet !in 0..255) return null
            result = (result shl 8) or octet
        }
        return result
    }

    fun intToIp(value: Int): String {
        return "${(value ushr 24) and 0xFF}.${(value ushr 16) and 0xFF}.${(value ushr 8) and 0xFF}.${value and 0xFF}"
    }

    fun prefixLengthToMask(prefixLength: Int): String {
        val clamped = prefixLength.coerceIn(0, 32)
        val mask = if (clamped == 0) 0 else -1 shl (32 - clamped)
        return intToIp(mask)
    }

    fun computeCidr(ip: String, prefixLength: Int): String {
        val ipInt = ipToInt(ip) ?: return "$ip/$prefixLength"
        val clamped = prefixLength.coerceIn(8, 30)
        val mask = -1 shl (32 - clamped)
        val network = ipInt and mask
        return "${intToIp(network)}/$clamped"
    }

    /**
     * Generates host IPv4 addresses in the local subnet.
     * For larger subnets (e.g. /16 or /20), safely limits the sweep window to +/- 254 hosts
     * around the local device and gateway so scans stay fast and responsive.
     */
    fun generateSubnetHosts(
        localIp: String,
        prefixLength: Int,
        gatewayIp: String? = null,
    ): List<String> {
        val localInt = ipToInt(localIp) ?: return emptyList()
        val effectivePrefix = prefixLength.coerceIn(16, 30)
        val mask = -1 shl (32 - effectivePrefix)
        val networkStart = localInt and mask
        val broadcast = networkStart or mask.inv()

        val firstHost = networkStart + 1
        val lastHost = broadcast - 1
        if (lastHost < firstHost) return emptyList()

        val totalHosts = (lastHost.toLong() - firstHost.toLong() + 1L)
        val hosts = LinkedHashSet<String>()

        // Always prioritize gateway first
        if (!gatewayIp.isNullOrBlank()) {
            hosts.add(gatewayIp)
        }

        if (totalHosts <= 510L) {
            for (addr in firstHost..lastHost) {
                hosts.add(intToIp(addr))
            }
        } else {
            // Large subnet: sweep the /24 block of localIp and the /24 block of gatewayIp
            val local24Start = (localInt and -256) + 1
            for (i in 0..253) {
                hosts.add(intToIp(local24Start + i))
            }
            gatewayIp?.let { gw ->
                ipToInt(gw)?.let { gwInt ->
                    val gw24Start = (gwInt and -256) + 1
                    for (i in 0..253) {
                        hosts.add(intToIp(gw24Start + i))
                    }
                }
            }
        }

        return hosts.toList()
    }

    fun isIpv4(address: InetAddress): Boolean = address is Inet4Address
}
