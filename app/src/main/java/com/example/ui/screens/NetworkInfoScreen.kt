package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.WifiNetworkInfo
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonThreat
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.CyberVoid
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.TerminalBorder
import com.example.ui.theme.TerminalBorderBright

@Composable
fun NetworkInfoScreen(
    wifiInfo: WifiNetworkInfo,
    onRefreshNetwork: () -> Unit,
    onRequestSsidPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(CyberVoid),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "wifi_telemetry_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = CyberSurface,
                border = BorderStroke(1.dp, TerminalBorderBright),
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Wifi,
                                contentDescription = null,
                                tint = if (wifiInfo.isWifiConnected) MatrixGreen else CrimsonThreat,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "// TÉLÉMÉTRIE WI-FI",
                                style = MaterialTheme.typography.titleMedium,
                                color = MatrixGreen,
                            )
                        }

                        OutlinedButton(
                            onClick = onRefreshNetwork,
                            border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("refresh_network_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Actualiser", tint = CyberCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ACTUALISER", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                        }
                    }

                    InfoLine("État", if (wifiInfo.isWifiConnected) "CONNECTÉ (WI-FI)" else "HORS LIGNE")
                    InfoLine(
                        "Nom réseau (SSID)",
                        when {
                            !wifiInfo.isWifiConnected -> "--"
                            wifiInfo.ssid != null -> wifiInfo.ssid
                            else -> "<MASQUÉ PAR ANDROID>"
                        },
                    )
                    InfoLine("Point d'accès (BSSID)", wifiInfo.bssid ?: "--")
                    InfoLine("Bande / Fréquence", wifiInfo.bandLabel)
                    InfoLine(
                        "Vitesse de liaison",
                        wifiInfo.linkSpeedMbps?.let { "$it Mbps" } ?: "--",
                    )
                    InfoLine(
                        "Signal (RSSI)",
                        wifiInfo.rssiDbm?.let { "$it dBm (${wifiInfo.signalQualityPercent}%)" } ?: "--",
                    )

                    if (wifiInfo.isWifiConnected && wifiInfo.rssiDbm != null) {
                        LinearProgressIndicator(
                            progress = { wifiInfo.signalQualityPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = MatrixGreen,
                            trackColor = CyberSurfaceElevated,
                        )
                    }

                    if (wifiInfo.isWifiConnected && wifiInfo.isSsidMasked) {
                        Text(
                            text = stringResource(R.string.ssid_hidden_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberAlert,
                        )
                        Button(
                            onClick = onRequestSsidPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberAlert,
                                contentColor = CyberVoid,
                            ),
                        ) {
                            Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_decode_ssid),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        item(key = "ip_routing_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = CyberSurface,
                border = BorderStroke(1.dp, TerminalBorder),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Router, contentDescription = null, tint = CyberCyan)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "// ROUTAGE & SOUS-RÉSEAU IPv4",
                            style = MaterialTheme.typography.titleMedium,
                            color = CyberCyan,
                        )
                    }

                    InfoLine("Interface OS", wifiInfo.interfaceName ?: "--")
                    InfoLine("Adresse IP locale", wifiInfo.localIp ?: "--")
                    InfoLine("Plage CIDR", wifiInfo.cidr ?: "--")
                    InfoLine("Masque réseau", wifiInfo.subnetMask ?: "--")
                    InfoLine("Passerelle (Box)", wifiInfo.gatewayIp ?: "--")
                    InfoLine(
                        "Serveurs DNS",
                        if (wifiInfo.dnsServers.isEmpty()) "--" else wifiInfo.dnsServers.joinToString(", "),
                    )
                }
            }
        }

        item(key = "protocol_info_card") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = CyberSurfaceElevated,
                border = BorderStroke(1.dp, TerminalBorder),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MatrixGreen)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "// PROTOCOLES DE DÉCOUVERTE",
                            style = MaterialTheme.typography.titleMedium,
                            color = MatrixGreen,
                        )
                    }
                    Text(
                        text = "• Couverture 2.4 GHz + 5 GHz : les deux bandes d'une même box partagent le sous-réseau IPv4 local et sont balayées ensemble (sauf si l'isolation AP est activée sur le routeur).\n" +
                            "• ICMP & TCP RST : détecte même les smartphones/PC dont le ping est bloqué.\n" +
                            "• mDNS unicast & Bonjour (5353) : interroge directement chaque hôte (même entre 2.4 GHz et 5 GHz) pour obtenir le nom exact.\n" +
                            "• DNS Passerelle (53) + NetBIOS (137) + SSDP/UPnP + HTTP/Cast : récupère les noms DHCP de la box, PC Windows, TV, imprimantes et Chromecast.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.legal_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAlert,
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f),
        )
    }
}
