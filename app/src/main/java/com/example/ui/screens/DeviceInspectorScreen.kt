package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DiscoveredDevice
import com.example.model.PingSample
import com.example.ui.components.LatencySparklineCanvas
import com.example.ui.components.TagChip
import com.example.ui.components.categoryIcon
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonThreat
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.CyberVoid
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.TerminalBorder
import com.example.ui.theme.TerminalBorderBright
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeviceInspectorScreen(
    device: DiscoveredDevice,
    isPortScanning: Boolean,
    isPinging: Boolean,
    pingSamples: List<PingSample>,
    onBack: () -> Unit,
    onScanPorts: () -> Unit,
    onTogglePing: () -> Unit,
    onSaveAlias: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAliasDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = CyberVoid,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "INSPECTEUR // ${device.ipAddress}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MatrixGreen,
                        )
                        Text(
                            text = device.category.labelFr,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("inspector_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour",
                            tint = MatrixGreen,
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAliasDialog = true },
                        modifier = Modifier.testTag("edit_alias_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Modifier l'alias",
                            tint = CyberCyan,
                        )
                    }
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(device.ipAddress))
                            scope.launch {
                                snackbarHostState.showSnackbar("IP ${device.ipAddress} copiée")
                            }
                        },
                        modifier = Modifier.testTag("copy_ip_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copier IP",
                            tint = MatrixGreen,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CyberSurface,
                    titleContentColor = MatrixGreen,
                ),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "identity_banner") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = CyberSurface,
                    border = BorderStroke(1.dp, TerminalBorderBright),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(MatrixGreen.copy(alpha = 0.14f), MaterialTheme.shapes.medium),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = categoryIcon(device.category),
                                    contentDescription = device.category.labelFr,
                                    tint = MatrixGreen,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.resolvedName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${device.ipAddress} • Latence ${device.latencyMs ?: "--"} ms",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyberCyan,
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (device.isGateway) TagChip("PASSERELLE WI-FI", AmberAlert)
                            if (device.isLocalDevice) TagChip("CET APPAREIL", CyberCyan)
                            device.discoveryMethods.forEach { TagChip(it.badge, MatrixGreen) }
                        }

                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showAliasDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f)),
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = device.customAlias?.let { "ALIAS : $it (MODIFIER)" }
                                    ?: stringResource(R.string.action_rename_node),
                                style = MaterialTheme.typography.labelMedium,
                                color = CyberCyan,
                            )
                        }
                    }
                }
            }

            item(key = "telemetry_table") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = CyberSurface,
                    border = BorderStroke(1.dp, TerminalBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "// EMPREINTE & RÉSOLUTION DE NOM",
                            style = MaterialTheme.typography.labelLarge,
                            color = MatrixGreen,
                        )
                        TelemetryRow("Adresse IP", device.ipAddress)
                        TelemetryRow("Nom mDNS (Bonjour)", device.mdnsName ?: "--")
                        TelemetryRow("Nom UPnP / SSDP", device.upnpName ?: "--")
                        TelemetryRow("Modèle UPnP", device.upnpModel ?: "--")
                        TelemetryRow("Nom NetBIOS (NBNS)", device.netbiosName ?: "--")
                        TelemetryRow("Reverse DNS", device.hostName ?: "--")
                        TelemetryRow("Adresse MAC", device.macAddress ?: "Masquée (Android 10+)")
                        TelemetryRow("Fabricant (OUI)", device.vendor ?: "--")
                        if (device.mdnsServices.isNotEmpty()) {
                            TelemetryRow("Services mDNS", device.mdnsServices.joinToString(", "))
                        }
                    }
                }
            }

            item(key = "port_scanner") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = CyberSurface,
                    border = BorderStroke(1.dp, TerminalBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "// SCANNER DE PORTS TCP",
                                style = MaterialTheme.typography.labelLarge,
                                color = CyberCyan,
                            )
                            Text(
                                text = "${device.openPorts.size} OUVERT(S)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MatrixGreen,
                            )
                        }

                        Button(
                            onClick = onScanPorts,
                            enabled = !isPortScanning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("port_scan_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyberCyan,
                                contentColor = CyberVoid,
                            ),
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isPortScanning) "SONDAGE TCP EN COURS…" else stringResource(R.string.action_scan_ports),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (isPortScanning) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = CyberCyan,
                                trackColor = CyberSurfaceElevated,
                            )
                        }

                        if (device.openPorts.isEmpty()) {
                            Text(
                                text = "Aucun port TCP courant détecté pour le moment. Lancez un scan pour sonder 27 ports usuels.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            device.openPorts.forEach { port ->
                                Surface(
                                    color = CyberSurfaceElevated,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, TerminalBorderBright),
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "PORT ${port.port} // ${port.serviceName}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MatrixGreen,
                                            )
                                            Text(
                                                text = "${port.latencyMs} ms",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CyberCyan,
                                            )
                                        }
                                        if (!port.banner.isNullOrBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = port.banner,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AmberAlert,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "ping_monitor") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = CyberSurface,
                    border = BorderStroke(1.dp, TerminalBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "// MONITEUR DE LATENCE (PING)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MatrixGreen,
                        )

                        Button(
                            onClick = onTogglePing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("ping_toggle_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPinging) CrimsonThreat else MatrixGreen,
                                contentColor = CyberVoid,
                            ),
                        ) {
                            Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isPinging) stringResource(R.string.action_ping_stop) else stringResource(R.string.action_ping_start),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (pingSamples.isNotEmpty()) {
                            LatencySparklineCanvas(
                                samples = pingSamples,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                            )
                            val okTimes = pingSamples.mapNotNull { it.latencyMs }
                            val minMs = okTimes.minOrNull()?.toString() ?: "--"
                            val avgMs = if (okTimes.isNotEmpty()) (okTimes.average().toInt()).toString() else "--"
                            val maxMs = okTimes.maxOrNull()?.toString() ?: "--"
                            val loss = ((pingSamples.count { !it.success } * 100f) / pingSamples.size).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("MIN: $minMs ms", style = MaterialTheme.typography.labelSmall, color = MatrixGreen)
                                Text("MOY: $avgMs ms", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                                Text("MAX: $maxMs ms", style = MaterialTheme.typography.labelSmall, color = AmberAlert)
                                Text("PERTE: $loss%", style = MaterialTheme.typography.labelSmall, color = if (loss > 0) CrimsonThreat else MatrixGreen)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAliasDialog) {
        var aliasDraft by remember(device.customAlias) { mutableStateOf(device.customAlias.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showAliasDialog = false },
            containerColor = CyberSurfaceElevated,
            title = {
                Text(
                    text = "ALIAS LOCAL (${device.ipAddress})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MatrixGreen,
                )
            },
            text = {
                OutlinedTextField(
                    value = aliasDraft,
                    onValueChange = { aliasDraft = it },
                    singleLine = true,
                    placeholder = { Text("Ex: PS5 Salon, PC Bureau…") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveAlias(aliasDraft)
                        showAliasDialog = false
                    },
                ) {
                    Text("ENREGISTRER", color = MatrixGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAliasDialog = false }) {
                    Text("ANNULER", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f),
        )
    }
}
