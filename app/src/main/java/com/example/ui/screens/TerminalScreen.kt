package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LogLevel
import com.example.model.TerminalLogEntry
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CrimsonThreat
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberVoid
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.TerminalBorder
import com.example.ui.theme.TerminalBorderBright

@Composable
fun TerminalScreen(
    logs: List<TerminalLogEntry>,
    onPingTarget: (String) -> Unit,
    onClearLogs: () -> Unit,
    onFormatExport: () -> String,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current
    var commandTarget by remember { mutableStateOf("") }
    var copiedNotice by remember { mutableStateOf(false) }

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CyberVoid)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "root@netrecon:~# tail -f lan.log",
                    style = MaterialTheme.typography.titleMedium,
                    color = MatrixGreen,
                )
                Text(
                    text = if (copiedNotice) "Logs copiés dans le presse-papiers." else "${logs.size} événement(s) en mémoire",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (copiedNotice) CyberCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(onFormatExport()))
                        copiedNotice = true
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("copy_logs_button"),
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.action_copy_logs), tint = CyberCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("COPIER", style = MaterialTheme.typography.labelSmall, color = CyberCyan)
                }

                OutlinedButton(
                    onClick = {
                        copiedNotice = false
                        onClearLogs()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, CrimsonThreat.copy(alpha = 0.5f)),
                    modifier = Modifier.testTag("clear_logs_button"),
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = stringResource(R.string.action_clear_logs), tint = CrimsonThreat, modifier = Modifier.size(16.dp))
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, TerminalBorderBright, MaterialTheme.shapes.medium),
            shape = MaterialTheme.shapes.medium,
            color = CyberSurface,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(logs, key = { it.id }) { entry ->
                    val levelColor = when (entry.level) {
                        LogLevel.DISCOVERY -> MatrixGreen
                        LogLevel.PROTOCOL -> CyberCyan
                        LogLevel.INFO -> MaterialTheme.colorScheme.onSurface
                        LogLevel.WARN -> AmberAlert
                        LogLevel.ERROR -> CrimsonThreat
                    }
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                                append("${entry.timestamp} ")
                            }
                            withStyle(SpanStyle(color = levelColor, fontWeight = FontWeight.Bold)) {
                                append("${entry.level.prefix} [${entry.tag}] ")
                            }
                            withStyle(SpanStyle(color = levelColor.copy(alpha = 0.92f))) {
                                append(entry.message)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = commandTarget,
                onValueChange = { commandTarget = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("manual_ping_input"),
                singleLine = true,
                placeholder = {
                    Text(
                        text = "> ping 192.168.1.1",
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        val ip = commandTarget.removePrefix("ping").trim()
                        if (ip.isNotEmpty()) {
                            onPingTarget(ip)
                            commandTarget = ""
                        }
                    },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MatrixGreen,
                    unfocusedBorderColor = TerminalBorder,
                    focusedContainerColor = CyberSurface,
                    unfocusedContainerColor = CyberSurface,
                    cursorColor = MatrixGreen,
                ),
            )

            Button(
                onClick = {
                    val ip = commandTarget.removePrefix("ping").trim()
                    if (ip.isNotEmpty()) {
                        onPingTarget(ip)
                        commandTarget = ""
                    }
                },
                modifier = Modifier
                    .height(54.dp)
                    .testTag("manual_ping_send_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MatrixGreen,
                    contentColor = CyberVoid,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Exécuter ping",
                )
            }
        }
    }
}
