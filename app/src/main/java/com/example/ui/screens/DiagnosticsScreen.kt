package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.prefs.KronoPrefsState
import com.example.model.ExecutionMode
import com.example.model.PermissionStatus
import com.example.model.StorageStats
import com.example.ui.components.KronoTopBar
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

@Composable
fun DiagnosticsScreen(
    executionMode: ExecutionMode,
    prefs: KronoPrefsState,
    permission: PermissionStatus,
    stats: StorageStats,
    logs: List<String>,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleHeavyAnim: (Boolean) -> Unit,
    onLanguageChange: (String) -> Unit,
    onReindex: () -> Unit,
    onClearThumbCache: () -> Unit,
    onClearIndexCache: () -> Unit,
    onCopyLogs: () -> Unit,
    onExportReport: () -> Unit
) {
    val tokens = kronoTokens

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        KronoTopBar(
            routeTitle = stringResource(R.string.route_diagnostics),
            trailing = {
                Text(
                    text = "SDK ${Build.VERSION.SDK_INT}",
                    style = KronoMonoNumericStyle.copy(color = tokens.accent)
                )
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Runtime Guard & Settings Card
            item(key = "diag_guard", contentType = "card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.diag_runtime_guard),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        DiagMetricRow("ExecutionMode", executionMode.label.uppercase())
                        DiagMetricRow("Permission", permission.statusLabel)
                        DiagMetricRow("Device", "${Build.MANUFACTURER} ${Build.MODEL}")

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.diag_theme_label), color = tokens.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ThemeChip("Dark", prefs.isDarkTheme) { onToggleDarkTheme(true) }
                                ThemeChip("Light", !prefs.isDarkTheme) { onToggleDarkTheme(false) }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.diag_language_label), color = tokens.textPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ThemeChip("English", prefs.languageCode == "en") { onLanguageChange("en") }
                                ThemeChip("தமிழ்", prefs.languageCode == "ta") { onLanguageChange("ta") }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(stringResource(R.string.diag_heavy_anim), color = tokens.textPrimary)
                            Switch(
                                checked = prefs.allowHeavyAnimations,
                                onCheckedChange = onToggleHeavyAnim,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = tokens.onAccent,
                                    checkedTrackColor = tokens.accent
                                )
                            )
                        }
                    }
                }
            }

            // Database & Cache Health Card
            item(key = "diag_db", contentType = "card") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.diag_db_health),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        DiagMetricRow("FileIndexEntity", stats.totalIndexed.toString())
                        DiagMetricRow("TrashEntryEntity", stats.trashCount.toString())
                        DiagMetricRow("ExportJobEntity", stats.exportCount.toString())
                        DiagMetricRow("SyncQueueEntity", stats.syncCount.toString())

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onReindex,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("diag_reindex_button"),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.accent,
                                    contentColor = tokens.onAccent
                                )
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.diag_reindex), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onClearThumbCache,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, tokens.border)
                            ) {
                                Text(stringResource(R.string.diag_clear_cache), color = tokens.textPrimary, maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onClearIndexCache,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, tokens.destructive)
                        ) {
                            Text("Invalidate Room Index Cache", color = tokens.destructive)
                        }
                    }
                }
            }

            // Offline Log Viewer Header
            item(key = "diag_logs_hdr", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.diag_log_viewer)} (${logs.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = onCopyLogs,
                            modifier = Modifier.height(48.dp).testTag("diag_copy_logs"),
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.btn_copy), color = tokens.textPrimary)
                        }
                        OutlinedButton(
                            onClick = onExportReport,
                            modifier = Modifier.height(48.dp).testTag("diag_export_report"),
                            border = BorderStroke(1.dp, tokens.accent)
                        ) {
                            Icon(Icons.Rounded.Share, null, tint = tokens.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.btn_export), color = tokens.accent)
                        }
                    }
                }
            }

            if (logs.isEmpty()) {
                item(key = "diag_logs_empty", contentType = "empty") {
                    Text("No local logs recorded yet.", color = tokens.textMuted, style = KronoMonoNumericStyle)
                }
            } else {
                itemsIndexed(
                    items = logs.asReversed().take(80),
                    key = { idx, line -> "log_${idx}_${line.hashCode()}" },
                    contentType = { _, _ -> "log_line" }
                ) { _, line ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Text(
                            text = line,
                            style = KronoMonoNumericStyle.copy(color = tokens.textMuted),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagMetricRow(label: String, value: String) {
    val tokens = kronoTokens
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
        Text(value, style = KronoMonoNumericStyle.copy(color = tokens.textPrimary))
    }
}

@Composable
private fun ThemeChip(label: String, active: Boolean, onClick: () -> Unit) {
    val tokens = kronoTokens
    Surface(
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (active) tokens.accent else tokens.slot,
        border = BorderStroke(1.dp, if (active) tokens.accent else tokens.border)
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) tokens.onAccent else tokens.textPrimary
            )
        }
    }
}
