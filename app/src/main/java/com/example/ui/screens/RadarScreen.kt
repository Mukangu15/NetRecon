package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DiscoveredDevice
import com.example.ui.components.CyberRadarView
import com.example.ui.components.DeviceNodeCard
import com.example.ui.components.TerminalHeaderCard
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.CyberVoid
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.TerminalBorder
import com.example.ui.theme.TerminalBorderBright
import com.example.viewmodel.DeviceFilter
import com.example.viewmodel.NetReconUiState

@Composable
fun RadarScreen(
    state: NetReconUiState,
    onToggleScan: () -> Unit,
    onRequestSsidPermission: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (DeviceFilter) -> Unit,
    onDeviceClick: (DiscoveredDevice) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(CyberVoid),
    ) {
        val isWide = maxWidth >= 700.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TerminalHeaderCard(
                        wifiInfo = state.wifiInfo,
                        isScanning = state.isScanning,
                        scanProgress = state.scanProgress,
                        scannedCount = state.scannedCount,
                        totalHosts = state.totalHosts,
                        onRequestSsidPermission = onRequestSsidPermission,
                        onToggleScan = onToggleScan,
                    )
                    CyberRadarView(
                        devices = state.devices,
                        isScanning = state.isScanning,
                        wifiConnected = state.wifiInfo.isWifiConnected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                ) {
                    SearchAndFilterSection(
                        searchQuery = state.searchQuery,
                        activeFilter = state.activeFilter,
                        totalFound = state.devices.size,
                        filteredCount = state.filteredDevices.size,
                        lastScanLabel = state.lastScanTimeLabel,
                        onSearchChange = onSearchChange,
                        onSelectFilter = onSelectFilter,
                    )
                    Spacer(Modifier.height(8.dp))
                    DeviceListContent(
                        devices = state.filteredDevices,
                        isScanning = state.isScanning,
                        onDeviceClick = onDeviceClick,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "radar_view") {
                    CyberRadarView(
                        devices = state.devices,
                        isScanning = state.isScanning,
                        wifiConnected = state.wifiInfo.isWifiConnected,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                    )
                }

                item(key = "header_card") {
                    TerminalHeaderCard(
                        wifiInfo = state.wifiInfo,
                        isScanning = state.isScanning,
                        scanProgress = state.scanProgress,
                        scannedCount = state.scannedCount,
                        totalHosts = state.totalHosts,
                        onRequestSsidPermission = onRequestSsidPermission,
                        onToggleScan = onToggleScan,
                    )
                }

                item(key = "search_filters") {
                    SearchAndFilterSection(
                        searchQuery = state.searchQuery,
                        activeFilter = state.activeFilter,
                        totalFound = state.devices.size,
                        filteredCount = state.filteredDevices.size,
                        lastScanLabel = state.lastScanTimeLabel,
                        onSearchChange = onSearchChange,
                        onSelectFilter = onSelectFilter,
                    )
                }

                if (state.filteredDevices.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyDevicesBanner(isScanning = state.isScanning)
                    }
                } else {
                    items(
                        items = state.filteredDevices,
                        key = { it.ipAddress },
                    ) { device ->
                        DeviceNodeCard(
                            device = device,
                            onClick = { onDeviceClick(device) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchAndFilterSection(
    searchQuery: String,
    activeFilter: DeviceFilter,
    totalFound: Int,
    filteredCount: Int,
    lastScanLabel: String?,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (DeviceFilter) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("device_search_input"),
            singleLine = true,
            placeholder = {
                Text(
                    text = "Filtrer par nom, IP, fabricant…",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Rechercher",
                    tint = MatrixGreen,
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Effacer la recherche",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MatrixGreen,
                unfocusedBorderColor = TerminalBorderBright,
                focusedContainerColor = CyberSurface,
                unfocusedContainerColor = CyberSurface,
                cursorColor = MatrixGreen,
            ),
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(DeviceFilter.entries) { filter ->
                val selected = filter == activeFilter
                FilterChip(
                    selected = selected,
                    onClick = { onSelectFilter(filter) },
                    label = {
                        Text(
                            text = filter.labelFr,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    modifier = Modifier.testTag("filter_chip_${filter.name}"),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CyberSurface,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MatrixGreen.copy(alpha = 0.18f),
                        selectedLabelColor = MatrixGreen,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = TerminalBorder,
                        selectedBorderColor = MatrixGreen,
                    ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "HÔTES DÉTECTÉS : $filteredCount / $totalFound",
                style = MaterialTheme.typography.labelMedium,
                color = CyberCyan,
            )
            if (lastScanLabel != null) {
                Text(
                    text = "MAJ $lastScanLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DeviceListContent(
    devices: List<DiscoveredDevice>,
    isScanning: Boolean,
    onDeviceClick: (DiscoveredDevice) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (devices.isEmpty()) {
        EmptyDevicesBanner(isScanning = isScanning, modifier = modifier)
    } else {
        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(devices, key = { it.ipAddress }) { device ->
                DeviceNodeCard(
                    device = device,
                    onClick = { onDeviceClick(device) },
                )
            }
        }
    }
}

@Composable
private fun EmptyDevicesBanner(
    isScanning: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = CyberSurfaceElevated,
        border = BorderStroke(1.dp, TerminalBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Filled.Radar,
                contentDescription = null,
                tint = MatrixGreen,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (isScanning) "BALAYAGE EN COURS…" else stringResource(R.string.empty_devices_title),
                style = MaterialTheme.typography.titleMedium,
                color = MatrixGreen,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_devices_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
