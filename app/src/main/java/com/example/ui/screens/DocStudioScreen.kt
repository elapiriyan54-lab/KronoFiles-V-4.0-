package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.ExportJobEntity
import com.example.data.db.FileIndexEntity
import com.example.model.ExportFormat
import com.example.model.PdfPageSize
import com.example.model.PdfProgressState
import com.example.model.PdfQuality
import com.example.process.FileOperations
import com.example.ui.components.KronoTopBar
import com.example.ui.components.PdfProgressCard
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

@Composable
fun DocStudioScreen(
    queue: List<FileIndexEntity>,
    exportJobs: List<ExportJobEntity>,
    progress: PdfProgressState,
    onAddFromFiles: () -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (String) -> Unit,
    onClearQueue: () -> Unit,
    onStartPdfRender: (String, PdfPageSize, Boolean, PdfQuality) -> Unit,
    onCancelPdf: () -> Unit,
    onExportComposed: (String, String, ExportFormat) -> Unit
) {
    val tokens = kronoTokens
    var selectedFormat by remember { mutableStateOf(ExportFormat.Pdf) }
    var outputName by remember { mutableStateOf("KronoDoc_${System.currentTimeMillis() % 10000}") }
    var pageSize by remember { mutableStateOf(PdfPageSize.A4) }
    var landscape by remember { mutableStateOf(false) }
    var quality by remember { mutableStateOf(PdfQuality.Balanced) }
    var composerText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        KronoTopBar(
            routeTitle = stringResource(R.string.route_docstudio),
            trailing = {
                Text(
                    text = if (progress.isRunning) "BUSY" else "READY",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (progress.isRunning) tokens.accent else tokens.textMuted
                )
            }
        )

        // Format selector strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ExportFormat.entries, key = { it.name }, contentType = { "format_chip" }) { fmt ->
                val active = fmt == selectedFormat
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { selectedFormat = fmt }
                        .testTag("docstudio_format_${fmt.ext}"),
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) tokens.accent else tokens.surface,
                    border = BorderStroke(1.dp, if (active) tokens.accent else tokens.border)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = fmt.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) tokens.onAccent else tokens.textPrimary
                        )
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (progress.isRunning) {
                item(key = "ds_progress", contentType = "progress") {
                    PdfProgressCard(progress = progress, onCancel = onCancelPdf)
                }
            }

            // Export Config Card
            item(key = "ds_config", contentType = "config") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.docstudio_config),
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        OutlinedTextField(
                            value = outputName,
                            onValueChange = { outputName = it },
                            label = { Text("Filename (auto-suffixed if duplicate)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.accent,
                                unfocusedBorderColor = tokens.border,
                                focusedTextColor = tokens.textPrimary,
                                unfocusedTextColor = tokens.textPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (selectedFormat == ExportFormat.Pdf) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PdfPageSize.entries.forEach { ps ->
                                    val active = ps == pageSize
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clickable { pageSize = ps },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) tokens.slot else tokens.bg,
                                        border = BorderStroke(1.dp, if (active) tokens.accent else tokens.border)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = ps.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (active) tokens.accent else tokens.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PdfQuality.entries.forEach { q ->
                                    val active = q == quality
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clickable { quality = q },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) tokens.slot else tokens.bg,
                                        border = BorderStroke(1.dp, if (active) tokens.accent else tokens.border)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = q.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (active) tokens.accent else tokens.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { landscape = false },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (!landscape) tokens.slot else tokens.bg,
                                    border = BorderStroke(1.dp, if (!landscape) tokens.accent else tokens.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("Portrait", color = if (!landscape) tokens.accent else tokens.textMuted)
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { landscape = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (landscape) tokens.slot else tokens.bg,
                                    border = BorderStroke(1.dp, if (landscape) tokens.accent else tokens.border)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("Landscape", color = if (landscape) tokens.accent else tokens.textMuted)
                                    }
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.docstudio_saved_to),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textMuted
                        )
                    }
                }
            }

            // Source Queue (PDF Mode)
            if (selectedFormat == ExportFormat.Pdf) {
                item(key = "ds_queue_hdr", contentType = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.docstudio_queue)} (${queue.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (queue.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onClearQueue,
                                    modifier = Modifier.height(48.dp),
                                    border = BorderStroke(1.dp, tokens.border)
                                ) {
                                    Text(stringResource(R.string.files_clear), color = tokens.textMuted)
                                }
                            }
                            OutlinedButton(
                                onClick = onAddFromFiles,
                                modifier = Modifier.height(48.dp).testTag("docstudio_add_files"),
                                border = BorderStroke(1.dp, tokens.accent)
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.docstudio_add_files), color = tokens.accent)
                            }
                        }
                    }
                }

                if (queue.isEmpty()) {
                    item(key = "ds_queue_empty", contentType = "empty_state") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Text(
                                text = stringResource(R.string.docstudio_empty_queue),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textMuted,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = queue,
                        key = { _, item -> "dsq_${item.path}" },
                        contentType = { _, _ -> "queue_item" }
                    ) { index, item ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = KronoMonoNumericStyle.copy(color = tokens.accent),
                                    modifier = Modifier.width(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = FileOperations.formatBytes(item.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.textMuted
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveQueueItem(index, -1) },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.Rounded.ArrowUpward, "Move Up", tint = tokens.textMuted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onMoveQueueItem(index, 1) },
                                    enabled = index < queue.lastIndex
                                ) {
                                    Icon(Icons.Rounded.ArrowDownward, "Move Down", tint = tokens.textMuted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onRemoveQueueItem(item.path) }) {
                                    Icon(Icons.Rounded.Close, "Remove", tint = tokens.destructive, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    item(key = "ds_render_btn", contentType = "cta") {
                        Button(
                            onClick = { onStartPdfRender(outputName, pageSize, landscape, quality) },
                            enabled = !progress.isRunning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("docstudio_render_pdf_button"),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.accent,
                                contentColor = tokens.onAccent
                            )
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Render ${queue.size} item(s) to PDF")
                        }
                    }
                }
            }

            // Text / Code / Data Composer
            item(key = "ds_composer", contentType = "composer") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "${stringResource(R.string.docstudio_composer)} (.${selectedFormat.ext})",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        OutlinedTextField(
                            value = composerText,
                            onValueChange = { composerText = it },
                            placeholder = { Text("Enter text, CSV, JSON, or Markdown content…", color = tokens.textMuted) },
                            minLines = 4,
                            maxLines = 8,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tokens.accent,
                                unfocusedBorderColor = tokens.border,
                                focusedTextColor = tokens.textPrimary,
                                unfocusedTextColor = tokens.textPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("docstudio_composer_input")
                        )
                        Button(
                            onClick = { onExportComposed(outputName, composerText, selectedFormat) },
                            enabled = composerText.isNotBlank() && !progress.isRunning,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("docstudio_export_text_button"),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tokens.slot,
                                contentColor = tokens.accent
                            ),
                            border = BorderStroke(1.dp, tokens.accent)
                        ) {
                            val cleanDisplay = outputName.trim().ifEmpty { "krono_doc" }
                            val displayName = if (cleanDisplay.lowercase().endsWith(".${selectedFormat.ext}")) cleanDisplay else "$cleanDisplay.${selectedFormat.ext}"
                            Text("Save as $displayName")
                        }
                    }
                }
            }

            // Export History
            item(key = "ds_history_hdr", contentType = "header") {
                Text(
                    text = stringResource(R.string.docstudio_history),
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary
                )
            }

            if (exportJobs.isEmpty()) {
                item(key = "ds_history_empty", contentType = "empty_state") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Text(
                            text = stringResource(R.string.docstudio_empty_history),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(exportJobs, key = { "ej_${it.id}" }, contentType = { "history_row" }) { job ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = job.outputName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${job.format} • ${job.sourceCount} src • ${FileOperations.formatBytes(job.outputBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted
                                )
                            }
                            Text(
                                text = job.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (job.status == "COMPLETED") tokens.accent else tokens.destructive
                            )
                        }
                    }
                }
            }
        }
    }
}
