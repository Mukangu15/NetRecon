package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.example.model.DiscoveredDevice
import com.example.model.DiscoveryMethod
import com.example.model.LogLevel
import com.example.model.PortScanResult
import com.example.model.WifiNetworkInfo
import java.net.Inet4Address
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

class NetworkScannerRepository(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val nsdManager =
        context.getSystemService(Context.NSD_SERVICE) as NsdManager

    private val mdnsServiceTypes = listOf(
        "_http._tcp.",
        "_airplay._tcp.",
        "_googlecast._tcp.",
        "_ipp._tcp.",
        "_smb._tcp.",
        "_ssh._tcp.",
        "_companion-link._tcp.",
        "_hap._tcp.",
        "_workstation._tcp.",
        "_device-info._tcp.",
    )

    @Suppress("DEPRECATION")
    fun readWifiNetworkInfo(): WifiNetworkInfo {
        val activeNetwork = connectivityManager.activeNetwork ?: return WifiNetworkInfo()
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return WifiNetworkInfo()
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val linkProps = connectivityManager.getLinkProperties(activeNetwork)

        if (!isWifi || linkProps == null) {
            return WifiNetworkInfo(isWifiConnected = false)
        }

        val ipv4Link = linkProps.linkAddresses.firstOrNull {
            it.address is Inet4Address && !it.address.isLoopbackAddress
        }
        val localIp = ipv4Link?.address?.hostAddress
        val prefixLength = ipv4Link?.prefixLength ?: 24
        val gatewayIp = linkProps.routes
            .firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
            ?: linkProps.routes
                .firstOrNull { it.gateway is Inet4Address }
                ?.gateway?.hostAddress

        val dnsServers = linkProps.dnsServers
            .filterIsInstance<Inet4Address>()
            .mapNotNull { it.hostAddress }

        val wifiInfo: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (caps.transportInfo as? WifiInfo) ?: wifiManager.connectionInfo
        } else {
            wifiManager.connectionInfo
        }

        val rawSsid = wifiInfo?.ssid?.removePrefix("\"")?.removeSuffix("\"")
        val isSsidMasked = rawSsid.isNullOrBlank() ||
            rawSsid.equals("<unknown ssid>", ignoreCase = true)

        val rawBssid = wifiInfo?.bssid?.takeIf {
            it.isNotBlank() && it != "02:00:00:00:00:00"
        }

        val linkSpeed = wifiInfo?.linkSpeed?.takeIf { it > 0 }
        val freq = wifiInfo?.frequency?.takeIf { it > 0 }
        val rssi = wifiInfo?.rssi?.takeIf { it in -127..0 }

        return WifiNetworkInfo(
            isWifiConnected = true,
            ssid = if (isSsidMasked) null else rawSsid,
            isSsidMasked = isSsidMasked,
            bssid = rawBssid,
            localIp = localIp,
            gatewayIp = gatewayIp,
            subnetMask = SubnetCalculator.prefixLengthToMask(prefixLength),
            cidr = localIp?.let { SubnetCalculator.computeCidr(it, prefixLength) },
            prefixLength = prefixLength,
            dnsServers = dnsServers,
            interfaceName = linkProps.interfaceName,
            linkSpeedMbps = linkSpeed,
            frequencyMhz = freq,
            rssiDbm = rssi,
        )
    }

    suspend fun runFullLanScan(
        networkInfo: WifiNetworkInfo,
        aliases: Map<String, String>,
        onProgress: (scanned: Int, total: Int) -> Unit,
        onDevicesUpdated: (List<DiscoveredDevice>) -> Unit,
        onLog: (LogLevel, String, String) -> Unit,
    ) = coroutineScope {
        val localIp = networkInfo.localIp
        if (!networkInfo.isWifiConnected || localIp == null) {
            onLog(LogLevel.ERROR, "NET", "Aucune interface Wi-Fi IPv4 active détectée.")
            return@coroutineScope
        }

        val deviceMap = ConcurrentHashMap<String, DiscoveredDevice>()
        val mergeMutex = Mutex()
        val arpTable = ProtocolProbers.readArpTable()

        if (arpTable.isNotEmpty()) {
            onLog(LogLevel.INFO, "ARP", "Table ARP locale lue (${arpTable.size} entrées MAC).")
        } else {
            onLog(LogLevel.INFO, "SYS", "Mode découverte active (ICMP + TCP RST + mDNS + SSDP + NBNS).")
        }

        suspend fun upsertDevice(
            ip: String,
            hostName: String? = null,
            mdnsName: String? = null,
            netbiosName: String? = null,
            upnpName: String? = null,
            upnpModel: String? = null,
            macOverride: String? = null,
            latencyMs: Long? = null,
            method: DiscoveryMethod? = null,
            ports: List<PortScanResult> = emptyList(),
            mdnsService: String? = null,
        ) {
            mergeMutex.withLock {
                val existing = deviceMap[ip]
                val isGw = ip == networkInfo.gatewayIp
                val isSelf = ip == localIp
                val mac = macOverride ?: existing?.macAddress ?: arpTable[ip]
                val vendor = existing?.vendor ?: OuiVendorLookup.lookupVendor(mac)

                val mergedPorts = (existing?.openPorts.orEmpty() + ports)
                    .distinctBy { it.port }
                    .sortedBy { it.port }
                val mergedMethods = buildSet {
                    existing?.discoveryMethods?.let { addAll(it) }
                    if (method != null) add(method)
                    if (mac != null) add(DiscoveryMethod.ARP)
                }
                val mergedMdnsServices = buildSet {
                    existing?.mdnsServices?.let { addAll(it) }
                    if (!mdnsService.isNullOrBlank()) add(mdnsService)
                }

                val bestHost = hostName ?: existing?.hostName
                val bestMdns = mdnsName ?: existing?.mdnsName
                val bestNbns = netbiosName ?: existing?.netbiosName
                val bestUpnp = upnpName ?: existing?.upnpName
                val bestModel = upnpModel ?: existing?.upnpModel
                val aliasKey = mac ?: ip
                val alias = aliases[aliasKey] ?: aliases[ip]

                val displayCandidate = bestMdns ?: bestUpnp ?: bestNbns ?: bestHost ?: bestModel
                val category = OuiVendorLookup.inferCategory(
                    isGateway = isGw,
                    name = displayCandidate,
                    vendor = vendor,
                    openPorts = mergedPorts.map { it.port },
                    mdnsServices = mergedMdnsServices,
                )

                val updated = DiscoveredDevice(
                    ipAddress = ip,
                    hostName = bestHost,
                    mdnsName = bestMdns,
                    netbiosName = bestNbns,
                    upnpName = bestUpnp,
                    upnpModel = bestModel,
                    macAddress = mac,
                    vendor = vendor,
                    customAlias = alias,
                    isGateway = isGw,
                    isLocalDevice = isSelf,
                    latencyMs = latencyMs ?: existing?.latencyMs,
                    openPorts = mergedPorts,
                    discoveryMethods = mergedMethods,
                    mdnsServices = mergedMdnsServices,
                    category = if (isSelf && category == DeviceCategoryFallback.UNKNOWN) {
                        com.example.model.DeviceCategory.PHONE
                    } else {
                        category
                    },
                    lastSeenMs = System.currentTimeMillis(),
                )
                deviceMap[ip] = updated
                onDevicesUpdated(deviceMap.values.sortedBy { it.numericIpKey })
            }
        }

        // Seed local device immediately
        val selfHost = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
        upsertDevice(
            ip = localIp,
            hostName = selfHost,
            latencyMs = 0L,
            method = DiscoveryMethod.LOCAL,
        )
        onLog(LogLevel.DISCOVERY, "LOCAL", "Nœud local: $localIp ($selfHost)")

        // Acquire Wi-Fi multicast lock for mDNS + SSDP
        val multicastLock = try {
            wifiManager.createMulticastLock("NetReconMulticastLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
            null
        }

        val activeNsdListeners = mutableListOf<NsdManager.DiscoveryListener>()

        try {
            // 1. Start Android NsdManager (mDNS/Bonjour) discovery in parallel
            val nsdJob = launch(Dispatchers.Main) {
                mdnsServiceTypes.forEach { serviceType ->
                    val listener = object : NsdManager.DiscoveryListener {
                        override fun onDiscoveryStarted(regType: String) {}
                        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                            try {
                                @Suppress("DEPRECATION")
                                nsdManager.resolveService(
                                    serviceInfo,
                                    object : NsdManager.ResolveListener {
                                        override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) {}
                                        override fun onServiceResolved(resolved: NsdServiceInfo) {
                                            @Suppress("DEPRECATION")
                                            val hostAddr = resolved.host?.hostAddress ?: return
                                            val svcName = resolved.serviceName
                                            launch(Dispatchers.IO) {
                                                onLog(
                                                    LogLevel.PROTOCOL,
                                                    "mDNS",
                                                    "$hostAddr -> \"$svcName\" (${resolved.serviceType})",
                                                )
                                                upsertDevice(
                                                    ip = hostAddr,
                                                    mdnsName = svcName,
                                                    method = DiscoveryMethod.MDNS,
                                                    mdnsService = resolved.serviceType,
                                                )
                                            }
                                        }
                                    },
                                )
                            } catch (_: Exception) {
                            }
                        }

                        override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
                        override fun onDiscoveryStopped(serviceType: String) {}
                        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
                        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
                    }
                    try {
                        nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                        activeNsdListeners.add(listener)
                    } catch (_: Exception) {
                    }
                }
            }

            // 2. SSDP / UPnP Multicast discovery
            val ssdpJob = launch(Dispatchers.IO) {
                onLog(LogLevel.PROTOCOL, "SSDP", "Diffusion M-SEARCH 239.255.255.250:1900...")
                ProtocolProbers.discoverSsdpDevices(listenDurationMs = 2600L) { item ->
                    launch(Dispatchers.IO) {
                        val label = item.friendlyName ?: item.modelName ?: item.serverHeader
                        if (!label.isNullOrBlank()) {
                            onLog(LogLevel.PROTOCOL, "UPnP", "${item.ip} -> $label")
                        }
                        upsertDevice(
                            ip = item.ip,
                            upnpName = item.friendlyName,
                            upnpModel = listOfNotNull(item.manufacturer, item.modelName)
                                .joinToString(" ")
                                .takeIf { it.isNotBlank() },
                            method = DiscoveryMethod.UPNP,
                        )
                    }
                }
            }

            // 3. Parallel Subnet Host Sweep (ICMP + TCP RST/SYN + rDNS + NetBIOS)
            val targets = SubnetCalculator.generateSubnetHosts(
                localIp = localIp,
                prefixLength = networkInfo.prefixLength,
                gatewayIp = networkInfo.gatewayIp,
            )
            val total = targets.size
            val completed = AtomicInteger(0)
            val semaphore = Semaphore(40)

            onLog(
                LogLevel.INFO,
                "SCAN",
                "Balayage ${networkInfo.cidr ?: localIp} ($total adresses cibles)...",
            )

            val sweepDeferred = targets.map { targetIp ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        if (targetIp == localIp) {
                            val count = completed.incrementAndGet()
                            onProgress(count, total)
                            return@withPermit
                        }

                        val probe = ProtocolProbers.probeHostAlive(targetIp, timeoutMs = 340)
                        if (probe.isAlive) {
                            // Resolve rDNS (via gateway DNS), unicast mDNS PTR, NetBIOS, and HTTP/Cast concurrently
                            val rdnsDeferred = async {
                                ProtocolProbers.resolveReverseDns(targetIp, networkInfo.gatewayIp)
                            }
                            val mdnsPtrDeferred = async {
                                ProtocolProbers.queryUnicastMdnsPtr(targetIp)
                            }
                            val nbnsDeferred = async {
                                ProtocolProbers.queryNetBiosName(targetIp)
                            }
                            val httpNameDeferred = async {
                                ProtocolProbers.probeHttpDeviceName(targetIp)
                            }
                            val rdns = rdnsDeferred.await()
                            val mdnsPtr = mdnsPtrDeferred.await()
                            val nbns = nbnsDeferred.await()
                            val httpName = httpNameDeferred.await()

                            val nameTag = mdnsPtr ?: nbns ?: httpName ?: rdns
                                ?: if (targetIp == networkInfo.gatewayIp) "GATEWAY" else "HÔTE ACTIF"
                            onLog(
                                LogLevel.DISCOVERY,
                                probe.method?.badge ?: "HOST",
                                "$targetIp répond (${probe.latencyMs} ms) // $nameTag",
                            )

                            upsertDevice(
                                ip = targetIp,
                                hostName = rdns,
                                mdnsName = mdnsPtr,
                                netbiosName = nbns,
                                upnpName = httpName,
                                latencyMs = probe.latencyMs,
                                method = if (mdnsPtr != null) DiscoveryMethod.MDNS else probe.method,
                                ports = probe.quickOpenPorts,
                            )
                        }

                        val count = completed.incrementAndGet()
                        if (count % 8 == 0 || count == total) {
                            onProgress(count, total)
                        }
                    }
                }
            }

            sweepDeferred.awaitAll()
            ssdpJob.join()
            // Allow NSD a brief extra window if it finished early
            delay(500)
            nsdJob.cancel()

            // Re-read ARP table after sweep (populated for older Android devices)
            val postArp = ProtocolProbers.readArpTable()
            for ((ip, mac) in postArp) {
                if (deviceMap.containsKey(ip) || ip != localIp) {
                    upsertDevice(ip = ip, macOverride = mac, method = DiscoveryMethod.ARP)
                }
            }

            onLog(
                LogLevel.INFO,
                "DONE",
                "Cartographie terminée : ${deviceMap.size} appareil(s) détecté(s).",
            )
        } finally {
            activeNsdListeners.forEach { listener ->
                try {
                    nsdManager.stopServiceDiscovery(listener)
                } catch (_: Exception) {
                }
            }
            try {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            } catch (_: Exception) {
            }
        }
    }

    suspend fun scanDevicePorts(
        ip: String,
        onPortScanned: (PortScanResult) -> Unit,
    ): List<PortScanResult> = coroutineScope {
        val semaphore = Semaphore(12)
        ProtocolProbers.COMMON_PORTS.map { (port, name) ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    val res = ProtocolProbers.scanPort(ip, port, name)
                    if (res.isOpen) {
                        onPortScanned(res)
                    }
                    res
                }
            }
        }.awaitAll().filter { it.isOpen }.sortedBy { it.port }
    }

    suspend fun pingOnce(ip: String): Long? = ProtocolProbers.pingHostOnce(ip)
}

private object DeviceCategoryFallback {
    val UNKNOWN = com.example.model.DeviceCategory.UNKNOWN
}
