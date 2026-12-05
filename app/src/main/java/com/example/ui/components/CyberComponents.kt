package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DeviceCategory
import com.example.model.DiscoveredDevice
import com.example.model.PingSample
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun categoryIcon(category: DeviceCategory): ImageVector = when (category) {
    DeviceCategory.ROUTER -> Icons.Filled.Router
    DeviceCategory.PHONE -> Icons.Filled.Smartphone
    DeviceCategory.COMPUTER -> Icons.Filled.Computer
    DeviceCategory.TV_MEDIA -> Icons.Filled.Tv
    DeviceCategory.PRINTER -> Icons.Filled.Print
    DeviceCategory.IOT -> Icons.Filled.Memory
    DeviceCategory.UNKNOWN -> Icons.Filled.DeviceHub
}

@Composable
fun CyberRadarView(
    devices: List<DiscoveredDevice>,
    isScanning: Boolean,
    wifiConnected: Boolean,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 1900 else 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweep_angle",
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(CyberVoid)
            .border(1.dp, TerminalBorderBright, MaterialTheme.shapes.large),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_cyber_grid_bg_1796443227550),
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.24f),
            contentScale = ContentScale.Crop,
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = min(size.width, size.height) * 0.44f

            // Radar concentric rings
            val ringColor = if (wifiConnected) MatrixGreen else CrimsonThreat
            for (i in 1..4) {
                val r = maxRadius * (i / 4f)
                drawCircle(
                    color = ringColor.copy(alpha = 0.22f),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }

            // Crosshair axes
            drawLine(
                color = ringColor.copy(alpha = 0.16f),
                start = Offset(center.x - maxRadius, center.y),
                end = Offset(center.x + maxRadius, center.y),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = ringColor.copy(alpha = 0.16f),
                start = Offset(center.x, center.y - maxRadius),
                end = Offset(center.x, center.y + maxRadius),
                strokeWidth = 1.dp.toPx(),
            )

            if (wifiConnected) {
                // Sweep beam cone
                val sweepSweep = if (isScanning) 58f else 28f
                val beamAlpha = if (isScanning) 0.28f else 0.10f
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            MatrixGreen.copy(alpha = beamAlpha * 0.4f),
                            MatrixGreen.copy(alpha = beamAlpha),
                        ),
                        center = center,
                    ),
                    startAngle = sweepAngle - sweepSweep,
                    sweepAngle = sweepSweep,
                    useCenter = true,
                    topLeft = Offset(center.x - maxRadius, center.y - maxRadius),
                    size = androidx.compose.ui.geometry.Size(maxRadius * 2f, maxRadius * 2f),
                )

                // Leading sweep line
                val rad = (sweepAngle * PI / 180.0)
                val endX = center.x + (maxRadius * cos(rad)).toFloat()
                val endY = center.y + (maxRadius * sin(rad)).toFloat()
                drawLine(
                    color = MatrixGreen.copy(alpha = if (isScanning) 0.85f else 0.35f),
                    start = center,
                    end = Offset(endX, endY),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Plot discovered nodes
            devices.forEach { device ->
                if (device.isLocalDevice) {
                    drawCircle(
                        color = CyberCyan,
                        radius = 5.5.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = CyberCyan.copy(alpha = 0.35f * pulseAlpha),
                        radius = 11.dp.toPx(),
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                } else {
                    val hash = abs(device.ipAddress.hashCode())
                    val angleDeg = (hash % 360).toDouble()
                    val angleRad = angleDeg * PI / 180.0
                    val latencyFactor = when {
                        device.isGateway -> 0.28f
                        device.latencyMs == null -> 0.72f
                        else -> (0.28f + (device.latencyMs.coerceIn(1L, 120L) / 120f) * 0.64f)
                    }
                    val dist = maxRadius * latencyFactor
                    val bx = center.x + (dist * cos(angleRad)).toFloat()
                    val by = center.y + (dist * sin(angleRad)).toFloat()
                    val blipCenter = Offset(bx, by)

                    val blipColor = when {
                        device.isGateway -> AmberAlert
                        device.hasResolvedIdentity -> MatrixGreen
                        else -> CyberCyan
                    }

                    drawCircle(
                        color = blipColor.copy(alpha = 0.25f * pulseAlpha),
                        radius = 9.dp.toPx(),
                        center = blipCenter,
                    )
                    drawCircle(
                        color = blipColor,
                        radius = 4.2.dp.toPx(),
                        center = blipCenter,
                    )
                }
            }
        }

        // Top-left & bottom-right HUD corner labels
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = if (isScanning) "RADAR // ACTIF" else "RADAR // VEILLE",
                style = MaterialTheme.typography.labelSmall,
                color = if (isScanning) MatrixGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${devices.size} NŒUD(S)",
                style = MaterialTheme.typography.labelSmall,
                color = CyberCyan,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(CyberCyan),
                )
                Spacer(Modifier.width(4.dp))
                Text("MOI", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(AmberAlert),
                )
                Spacer(Modifier.width(4.dp))
                Text("GW", style = MaterialTheme.typography.labelSmall, color = AmberAlert)
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MatrixGreen),
                )
                Spacer(Modifier.width(4.dp))
                Text("HÔTE", style = MaterialTheme.typography.labelSmall, color = MatrixGreen)
            }
        }
    }
}

@Composable
fun TerminalHeaderCard(
    wifiInfo: WifiNetworkInfo,
    isScanning: Boolean,
    scanProgress: Float,
    scannedCount: Int,
    totalHosts: Int,
    onRequestSsidPermission: () -> Unit,
    onToggleScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = CyberSurface,
        border = BorderStroke(1.dp, if (wifiInfo.isWifiConnected) TerminalBorderBright else CrimsonThreat.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (wifiInfo.isWifiConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        contentDescription = if (wifiInfo.isWifiConnected) "Wi-Fi connecté" else "Wi-Fi déconnecté",
                        tint = if (wifiInfo.isWifiConnected) MatrixGreen else CrimsonThreat,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = when {
                                !wifiInfo.isWifiConnected -> stringResource(R.string.status_offline)
                                wifiInfo.ssid != null -> "SSID: ${wifiInfo.ssid}"
                                else -> "SSID: <MASQUÉ>"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (wifiInfo.isWifiConnected) MatrixGreen else CrimsonThreat,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (wifiInfo.isWifiConnected) {
                                "${wifiInfo.cidr ?: wifiInfo.localIp ?: "--"} • 2.4GHz + 5GHz • GW ${wifiInfo.gatewayIp ?: "--"}"
                            } else {
                                "Activez le Wi-Fi pour scanner le LAN"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (wifiInfo.isWifiConnected && wifiInfo.linkSpeedMbps != null) {
                    Surface(
                        color = CyberSurfaceElevated,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, TerminalBorder),
                    ) {
                        Text(
                            text = "${wifiInfo.bandLabel} • ${wifiInfo.linkSpeedMbps}M",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (wifiInfo.isWifiConnected && wifiInfo.isSsidMasked) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRequestSsidPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("decode_ssid_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberAlert),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_decode_ssid),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            if (isScanning) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { if (totalHosts > 0) scanProgress else 0.15f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MatrixGreen,
                    trackColor = CyberSurfaceElevated,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (totalHosts > 0) {
                        "[SCAN] Sondage $scannedCount / $totalHosts adresses IPv4..."
                    } else {
                        stringResource(R.string.status_scanning)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixGreen,
                )
            }

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onToggleScan,
                enabled = wifiInfo.isWifiConnected,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("scan_toggle_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isScanning) CrimsonThreat else MatrixGreen,
                    contentColor = CyberVoid,
                    disabledContainerColor = CyberSurfaceElevated,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text(
                    text = if (isScanning) {
                        ">_ ${stringResource(R.string.action_scan_stop)}"
                    } else {
                        ">_ ${stringResource(R.string.action_scan_start)}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceNodeCard(
    device: DiscoveredDevice,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = when {
        device.isGateway -> AmberAlert
        device.isLocalDevice -> CyberCyan
        device.hasResolvedIdentity -> MatrixGreen
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("device_card_${device.ipAddress}"),
        shape = MaterialTheme.shapes.medium,
        color = CyberSurface,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                device.isGateway -> AmberAlert.copy(alpha = 0.55f)
                device.isLocalDevice -> CyberCyan.copy(alpha = 0.55f)
                else -> TerminalBorder
            },
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.dp, accentColor.copy(alpha = 0.45f), MaterialTheme.shapes.small),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = categoryIcon(device.category),
                        contentDescription = device.category.labelFr,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = device.resolvedName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(2.dp))

                    val subLine = buildList {
                        add(device.ipAddress)
                        device.vendor?.let { add(it) }
                        device.macAddress?.let { add(it) }
                    }.joinToString("  •  ")

                    Text(
                        text = subLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = CyberCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    color = CyberSurfaceElevated,
                    shape = MaterialTheme.shapes.extraSmall,
                    border = BorderStroke(1.dp, TerminalBorder),
                ) {
                    Text(
                        text = if (device.isLocalDevice) "LOCAL" else "${device.latencyMs ?: "--"} ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MatrixGreen,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    )
                }
            }

            val extraNames = buildList {
                device.mdnsName?.let { if (it != device.resolvedName) add("mDNS: $it") }
                device.upnpName?.let { if (it != device.resolvedName) add("UPnP: $it") }
                device.netbiosName?.let { if (it != device.resolvedName) add("NBNS: $it") }
                device.hostName?.let { if (it != device.resolvedName && it != device.ipAddress) add("DNS: $it") }
                device.upnpModel?.let { add(it) }
            }

            if (extraNames.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = extraNames.joinToString(" | "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (device.discoveryMethods.isNotEmpty() || device.openPorts.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (device.isGateway) {
                        TagChip(text = "PASSERELLE", color = AmberAlert)
                    }
                    device.discoveryMethods.forEach { method ->
                        TagChip(text = method.badge, color = MatrixGreen)
                    }
                    device.openPorts.take(4).forEach { port ->
                        TagChip(text = "${port.serviceName}:${port.port}", color = CyberCyan)
                    }
                }
            }
        }
    }
}

@Composable
fun TagChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.12f),
        shape = MaterialTheme.shapes.extraSmall,
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun LatencySparklineCanvas(
    samples: List<PingSample>,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(CyberVoid)
            .border(1.dp, TerminalBorder, MaterialTheme.shapes.small)
            .padding(8.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (samples.isEmpty()) return@Canvas
            val maxMs = (samples.mapNotNull { it.latencyMs }.maxOrNull() ?: 50L).coerceAtLeast(10L).toFloat()
            val stepX = if (samples.size <= 1) size.width else size.width / (samples.size - 1).toFloat()

            // Horizontal grid lines
            for (i in 1..3) {
                val y = size.height * (i / 4f)
                drawLine(
                    color = TerminalBorder.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val path = Path()
            var started = false
            samples.forEachIndexed { idx, sample ->
                val x = idx * stepX
                val ms = sample.latencyMs
                if (sample.success && ms != null) {
                    val norm = (ms.toFloat() / maxMs).coerceIn(0f, 1f)
                    val y = size.height - (norm * (size.height * 0.85f)) - size.height * 0.08f
                    if (!started) {
                        path.moveTo(x, y)
                        started = true
                    } else {
                        path.lineTo(x, y)
                    }
                    drawCircle(
                        color = MatrixGreen,
                        radius = 3.dp.toPx(),
                        center = Offset(x, y),
                    )
                } else {
                    drawCircle(
                        color = CrimsonThreat,
                        radius = 3.dp.toPx(),
                        center = Offset(x, size.height - 4.dp.toPx()),
                    )
                }
            }
            if (started) {
                drawPath(
                    path = path,
                    color = CyberCyan,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}
