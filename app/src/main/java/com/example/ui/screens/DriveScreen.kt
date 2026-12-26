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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.SyncQueueEntity
import com.example.process.FileOperations
import com.example.ui.components.KronoTopBar
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

@Composable
fun DriveScreen(
    queue: List<SyncQueueEntity>,
    wifiOnly: Boolean,
    onToggleWifiOnly: (Boolean) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onRetryItem: (Long) -> Unit,
    onCancelItem: (Long) -> Unit,
    onRemoveItem: (Long) -> Unit,
    onClearFinished: () -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    val tokens = kronoTokens

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        KronoTopBar(
            routeTitle = stringResource(R.string.route_drive),
            trailing = {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.slot,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Text(
                        text = stringResource(R.string.drive_status_signin).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Policy & Account Card
            item(key = "drive_policy", contentType = "policy") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.CloudOff, null, tint = tokens.accent, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Google Drive Queue (Offline Build)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.drive_policy_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.drive_wifi_only),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textPrimary
                            )
                            Switch(
                                checked = wifiOnly,
                                onCheckedChange = onToggleWifiOnly,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = tokens.onAccent,
                                    checkedTrackColor = tokens.accent
                                )
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onPauseAll,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("drive_pause_all"),
                                border = BorderStroke(1.dp, tokens.border)
                            ) {
                                Icon(Icons.Rounded.Pause, null, tint = tokens.textPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_pause), color = tokens.textPrimary, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onResumeAll,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("drive_resume_all"),
                                border = BorderStroke(1.dp, tokens.accent)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_resume), color = tokens.accent, maxLines = 1)
                            }
                        }
                    }
                }
            }

            item(key = "drive_queue_hdr", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Upload Queue (${queue.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.textPrimary
                    )
                    TextButton(onClick = onClearFinished) {
                        Text(stringResource(R.string.drive_clear_completed), color = tokens.accent)
                    }
                }
            }

            if (queue.isEmpty()) {
                item(key = "drive_empty", contentType = "empty_state") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                text = stringResource(R.string.drive_empty_queue),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textMuted
                            )
                            TextButton(onClick = onOpenDiagnostics) {
                                Text("Open Diagnostics", color = tokens.accent)
                            }
                        }
                    }
                }
            } else {
                items(queue, key = { "sq_${it.id}" }, contentType = { "queue_row" }) { item ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, if (item.status == "FAILED") tokens.destructive else tokens.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.status} • ${FileOperations.formatBytes(item.totalBytes)} • Retries: ${item.retryCount}",
                                    style = KronoMonoNumericStyle.copy(
                                        color = if (item.status == "FAILED") tokens.destructive else tokens.accent
                                    ),
                                    maxLines = 1
                                )
                                item.errorMessage?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = { onRetryItem(item.id) }) {
                                Icon(Icons.Rounded.Refresh, stringResource(R.string.btn_retry), tint = tokens.accent, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                if (item.status == "QUEUED" || item.status == "PAUSED") onCancelItem(item.id)
                                else onRemoveItem(item.id)
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.btn_cancel), tint = tokens.destructive, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
