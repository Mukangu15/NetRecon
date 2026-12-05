package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeviceAliasStore
import com.example.model.DiscoveredDevice
import com.example.model.LogLevel
import com.example.model.PingSample
import com.example.model.PortScanResult
import com.example.model.TerminalLogEntry
import com.example.model.WifiNetworkInfo
import com.example.network.NetworkScannerRepository
import com.example.network.OuiVendorLookup
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class DeviceFilter(val labelFr: String) {
    ALL("TOUS"),
    NAMED("NOMMÉS"),
    OPEN_PORTS("PORTS"),
    GATEWAY("PASSERELLE"),
}

data class NetReconUiState(
    val wifiInfo: WifiNetworkInfo = WifiNetworkInfo(),
    val devices: List<DiscoveredDevice> = emptyList(),
    val filteredDevices: List<DiscoveredDevice> = emptyList(),
    val isScanning: Boolean = false,
    val scannedCount: Int = 0,
    val totalHosts: Int = 0,
    val searchQuery: String = "",
    val activeFilter: DeviceFilter = DeviceFilter.ALL,
    val logs: List<TerminalLogEntry> = emptyList(),
    val isPortScanning: Boolean = false,
    val isPinging: Boolean = false,
    val pingTargetIp: String? = null,
    val pingSamples: List<PingSample> = emptyList(),
    val lastScanTimeLabel: String? = null,
) {
    val scanProgress: Float
        get() = if (totalHosts > 0) (scannedCount.toFloat() / totalHosts.toFloat()).coerceIn(0f, 1f) else 0f
}

class NetReconViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NetworkScannerRepository(application)
    private val aliasStore = DeviceAliasStore(application)
    private val logIdGen = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val _rawState = MutableStateFlow(NetReconUiState())
    private val aliasesFlow = aliasStore.aliasesFlow

    val uiState: StateFlow<NetReconUiState> = combine(_rawState, aliasesFlow) { state, aliases ->
        val updatedDevices = state.devices.map { dev ->
            val aliasKey = dev.macAddress ?: dev.ipAddress
            val alias = aliases[aliasKey] ?: aliases[dev.ipAddress]
            if (alias != dev.customAlias) {
                val updatedCategory = OuiVendorLookup.inferCategory(
                    isGateway = dev.isGateway,
                    name = alias ?: dev.mdnsName ?: dev.upnpName ?: dev.netbiosName ?: dev.hostName,
                    vendor = dev.vendor,
                    openPorts = dev.openPorts.map { it.port },
                    mdnsServices = dev.mdnsServices,
                )
                dev.copy(customAlias = alias, category = updatedCategory)
            } else {
                dev
            }
        }

        val query = state.searchQuery.trim().lowercase()
        val filtered = updatedDevices.filter { dev ->
            val matchesFilter = when (state.activeFilter) {
                DeviceFilter.ALL -> true
                DeviceFilter.NAMED -> dev.hasResolvedIdentity
                DeviceFilter.OPEN_PORTS -> dev.openPorts.isNotEmpty()
                DeviceFilter.GATEWAY -> dev.isGateway
            }
            val matchesQuery = if (query.isEmpty()) {
                true
            } else {
                dev.ipAddress.lowercase().contains(query) ||
                    dev.resolvedName.lowercase().contains(query) ||
                    (dev.hostName?.lowercase()?.contains(query) == true) ||
                    (dev.mdnsName?.lowercase()?.contains(query) == true) ||
                    (dev.netbiosName?.lowercase()?.contains(query) == true) ||
                    (dev.upnpName?.lowercase()?.contains(query) == true) ||
                    (dev.vendor?.lowercase()?.contains(query) == true) ||
                    (dev.macAddress?.lowercase()?.contains(query) == true)
            }
            matchesFilter && matchesQuery
        }

        state.copy(
            devices = updatedDevices,
            filteredDevices = filtered,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NetReconUiState(),
    )

    private var scanJob: Job? = null
    private var portScanJob: Job? = null
    private var pingJob: Job? = null
    private var currentAliases: Map<String, String> = emptyMap()

    init {
        viewModelScope.launch {
            aliasesFlow.collect { currentAliases = it }
        }
        appendLog(LogLevel.INFO, "BOOT", "NetRecon OS v1.0 initialisé.")
        refreshNetworkAndAutoScan()
    }

    fun refreshNetworkInfo() {
        val info = repository.readWifiNetworkInfo()
        _rawState.update { it.copy(wifiInfo = info) }
        if (info.isWifiConnected) {
            appendLog(
                LogLevel.INFO,
                "WIFI",
                "Interface ${info.interfaceName ?: "wlan0"} // IP=${info.localIp} // GW=${info.gatewayIp ?: "?"}",
            )
        } else {
            appendLog(LogLevel.WARN, "WIFI", "Aucune connexion Wi-Fi locale détectée.")
        }
    }

    fun refreshNetworkAndAutoScan() {
        refreshNetworkInfo()
        if (_rawState.value.wifiInfo.isWifiConnected) {
            startLanScan()
        }
    }

    fun startLanScan() {
        if (_rawState.value.isScanning) return
        val info = repository.readWifiNetworkInfo()
        _rawState.update {
            it.copy(
                wifiInfo = info,
                isScanning = true,
                scannedCount = 0,
                totalHosts = 0,
            )
        }

        if (!info.isWifiConnected || info.localIp == null) {
            appendLog(LogLevel.ERROR, "SCAN", "Impossible de scanner : Wi-Fi déconnecté.")
            _rawState.update { it.copy(isScanning = false) }
            return
        }

        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            try {
                repository.runFullLanScan(
                    networkInfo = info,
                    aliases = currentAliases,
                    onProgress = { scanned, total ->
                        _rawState.update {
                            it.copy(scannedCount = scanned, totalHosts = total)
                        }
                    },
                    onDevicesUpdated = { list ->
                        _rawState.update { it.copy(devices = list) }
                    },
                    onLog = { level, tag, msg ->
                        appendLog(level, tag, msg)
                    },
                )
            } catch (_: CancellationException) {
                appendLog(LogLevel.WARN, "SCAN", "Scan interrompu par l'opérateur.")
            } catch (e: Exception) {
                appendLog(LogLevel.ERROR, "SCAN", "Erreur réseau : ${e.message ?: "inconnue"}")
            } finally {
                _rawState.update {
                    it.copy(
                        isScanning = false,
                        lastScanTimeLabel = timeFormat.format(Date()),
                    )
                }
            }
        }
    }

    fun stopLanScan() {
        scanJob?.cancel()
        scanJob = null
        _rawState.update { it.copy(isScanning = false) }
    }

    fun updateSearchQuery(query: String) {
        _rawState.update { it.copy(searchQuery = query) }
    }

    fun selectFilter(filter: DeviceFilter) {
        _rawState.update { it.copy(activeFilter = filter) }
    }

    fun saveDeviceAlias(device: DiscoveredDevice, alias: String) {
        viewModelScope.launch {
            val key = device.macAddress ?: device.ipAddress
            aliasStore.saveAlias(key, alias)
            if (alias.isBlank()) {
                appendLog(LogLevel.INFO, "ALIAS", "Alias supprimé pour ${device.ipAddress}.")
            } else {
                appendLog(LogLevel.INFO, "ALIAS", "${device.ipAddress} renommé en \"$alias\".")
            }
        }
    }

    fun scanPortsForDevice(ip: String) {
        portScanJob?.cancel()
        _rawState.update { it.copy(isPortScanning = true) }
        appendLog(LogLevel.PROTOCOL, "PORTS", "Sonde TCP (27 ports) sur $ip...")

        portScanJob = viewModelScope.launch {
            try {
                val foundPorts = repository.scanDevicePorts(ip) { openPort ->
                    appendLog(
                        LogLevel.DISCOVERY,
                        "PORT",
                        "$ip:${openPort.port} (${openPort.serviceName}) OUVERT ${openPort.banner?.let { "// $it" } ?: ""}",
                    )
                    mergeScannedPorts(ip, listOf(openPort))
                }
                if (foundPorts.isEmpty()) {
                    appendLog(LogLevel.INFO, "PORTS", "Aucun port TCP courant ouvert sur $ip.")
                } else {
                    mergeScannedPorts(ip, foundPorts)
                    appendLog(
                        LogLevel.INFO,
                        "PORTS",
                        "Scan terminé sur $ip : ${foundPorts.size} port(s) ouvert(s).",
                    )
                }
            } finally {
                _rawState.update { it.copy(isPortScanning = false) }
            }
        }
    }

    private fun mergeScannedPorts(ip: String, ports: List<PortScanResult>) {
        _rawState.update { state ->
            val updated = state.devices.map { dev ->
                if (dev.ipAddress == ip) {
                    val combined = (dev.openPorts + ports)
                        .distinctBy { it.port }
                        .sortedBy { it.port }
                    val updatedCat = OuiVendorLookup.inferCategory(
                        isGateway = dev.isGateway,
                        name = dev.resolvedName,
                        vendor = dev.vendor,
                        openPorts = combined.map { it.port },
                        mdnsServices = dev.mdnsServices,
                    )
                    dev.copy(openPorts = combined, category = updatedCat)
                } else {
                    dev
                }
            }
            state.copy(devices = updated)
        }
    }

    fun toggleContinuousPing(ip: String) {
        if (_rawState.value.isPinging && _rawState.value.pingTargetIp == ip) {
            stopPing()
            return
        }
        pingJob?.cancel()
        _rawState.update {
            it.copy(
                isPinging = true,
                pingTargetIp = ip,
                pingSamples = emptyList(),
            )
        }
        appendLog(LogLevel.PROTOCOL, "PING", "Démarrage ping continu -> $ip")

        pingJob = viewModelScope.launch {
            var seq = 1
            while (isActive) {
                val rtt = repository.pingOnce(ip)
                val sample = PingSample(
                    sequence = seq++,
                    latencyMs = rtt,
                    success = rtt != null,
                )
                _rawState.update { state ->
                    state.copy(pingSamples = (state.pingSamples + sample).takeLast(24))
                }
                if (rtt != null) {
                    appendLog(LogLevel.DISCOVERY, "PING", "seq=${sample.sequence} $ip temps=${rtt}ms")
                } else {
                    appendLog(LogLevel.WARN, "PING", "seq=${sample.sequence} $ip délai dépassé")
                }
                delay(900L)
            }
        }
    }

    fun stopPing() {
        pingJob?.cancel()
        pingJob = null
        _rawState.update { it.copy(isPinging = false) }
    }

    fun pingManualTarget(target: String) {
        val cleaned = target.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            appendLog(LogLevel.PROTOCOL, "PING", "Requête manuelle -> $cleaned")
            val rtt = repository.pingOnce(cleaned)
            if (rtt != null) {
                appendLog(LogLevel.DISCOVERY, "PING", "$cleaned accessible en ${rtt}ms")
            } else {
                appendLog(LogLevel.ERROR, "PING", "$cleaned injoignable")
            }
        }
    }

    fun clearLogs() {
        _rawState.update { it.copy(logs = emptyList()) }
        appendLog(LogLevel.INFO, "SYS", "Tampon de console effacé.")
    }

    fun formatLogsForExport(): String {
        return _rawState.value.logs.joinToString("\n") { entry ->
            "${entry.timestamp} ${entry.level.prefix} [${entry.tag}] ${entry.message}"
        }
    }

    private fun appendLog(level: LogLevel, tag: String, message: String) {
        val entry = TerminalLogEntry(
            id = logIdGen.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            level = level,
            tag = tag,
            message = message,
        )
        _rawState.update { state ->
            state.copy(logs = (state.logs + entry).takeLast(250))
        }
    }

    override fun onCleared() {
        super.onCleared()
        scanJob?.cancel()
        portScanJob?.cancel()
        pingJob?.cancel()
    }
}
