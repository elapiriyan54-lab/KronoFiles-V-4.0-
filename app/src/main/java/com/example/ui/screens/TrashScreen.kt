package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.db.TrashEntryEntity
import com.example.process.FileOperations
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.KronoBatchActionBar
import com.example.ui.components.KronoTopBar
import com.example.ui.components.iconForCategory
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrashScreen(
    items: List<TrashEntryEntity>,
    selectedIds: Set<Long>,
    onToggleSelect: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onRestoreSingle: (TrashEntryEntity) -> Unit,
    onDeleteSinglePermanently: (TrashEntryEntity) -> Unit,
    onRestoreSelected: () -> Unit,
    onDeleteSelectedPermanently: () -> Unit,
    onEmptyTrash: () -> Unit
) {
    val tokens = kronoTokens
    val totalBytes = remember(items) { items.sumOf { it.sizeBytes } }
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDeleteTarget by remember { mutableStateOf<TrashEntryEntity?>(null) }
    var confirmBatchDelete by remember { mutableStateOf(false) }
    var detailsTarget by remember { mutableStateOf<TrashEntryEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        if (selectedIds.isNotEmpty()) {
            KronoBatchActionBar(
                selectedCount = selectedIds.size,
                allSelected = selectedIds.size == items.size && items.isNotEmpty(),
                isTrashMode = true,
                onSelectAllToggle = onSelectAll,
                onClear = onClearSelection,
                onRestore = onRestoreSelected,
                onTrashOrDelete = { confirmBatchDelete = true }
            )
        } else {
            KronoTopBar(
                routeTitle = stringResource(R.string.route_trash),
                trailing = {
                    OutlinedButton(
                        onClick = { confirmEmpty = true },
                        enabled = items.isNotEmpty(),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("empty_trash_button"),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (items.isNotEmpty()) tokens.destructive else tokens.border
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.trash_empty_button),
                            color = if (items.isNotEmpty()) tokens.destructive else tokens.textMuted,
                            maxLines = 1
                        )
                    }
                }
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Summary strip
            item(key = "trash_summary", contentType = "summary_strip") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${items.size} item(s)",
                                style = KronoMonoNumericStyle.copy(color = tokens.textPrimary)
                            )
                            Text(
                                text = "${stringResource(R.string.trash_reclaimable)}: ${FileOperations.formatBytes(totalBytes)}",
                                style = KronoMonoNumericStyle.copy(color = tokens.accent)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.trash_retention_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted
                        )
                    }
                }
            }

            if (items.isEmpty()) {
                item(key = "trash_empty_state", contentType = "empty_state") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = tokens.textMuted,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.trash_empty_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.trash_empty_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textMuted
                            )
                        }
                    }
                }
            } else {
                items(
                    items = items,
                    key = { "trash_${it.id}" },
                    contentType = { "trash_row" }
                ) { entry ->
                    val selected = entry.id in selectedIds
                    var menuOpen by remember { mutableStateOf(false) }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = {
                                    if (selectedIds.isNotEmpty()) onToggleSelect(entry.id)
                                    else detailsTarget = entry
                                },
                                onLongClick = { onToggleSelect(entry.id) }
                            ),
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) tokens.slot else tokens.surface,
                        border = BorderStroke(1.dp, if (selected) tokens.accent else tokens.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(if (selected) tokens.accent else tokens.slot, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (selected) Icons.Rounded.CheckCircle else iconForCategory(entry.category),
                                    contentDescription = entry.category,
                                    tint = if (selected) tokens.onAccent else tokens.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${FileOperations.formatBytes(entry.sizeBytes)} • Deleted ${FileOperations.formatShortDate(entry.deletedAtMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more_options), tint = tokens.textMuted)
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                    modifier = Modifier.background(tokens.surface)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.trash_restore), color = tokens.accent) },
                                        leadingIcon = { Icon(Icons.Rounded.RestoreFromTrash, null, tint = tokens.accent, modifier = Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; onRestoreSingle(entry) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_details), color = tokens.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Info, null, tint = tokens.textMuted, modifier = Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; detailsTarget = entry }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.trash_delete_permanently), color = tokens.destructive) },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteForever, null, tint = tokens.destructive, modifier = Modifier.size(18.dp)) },
                                        onClick = { menuOpen = false; confirmDeleteTarget = entry }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        DeleteConfirmDialog(
            message = stringResource(R.string.trash_confirm_empty, items.size, FileOperations.formatBytes(totalBytes)),
            onConfirm = {
                confirmEmpty = false
                onEmptyTrash()
            },
            onDismiss = { confirmEmpty = false }
        )
    }

    if (confirmBatchDelete) {
        val selBytes = items.filter { it.id in selectedIds }.sumOf { it.sizeBytes }
        DeleteConfirmDialog(
            message = stringResource(R.string.trash_confirm_empty, selectedIds.size, FileOperations.formatBytes(selBytes)),
            onConfirm = {
                confirmBatchDelete = false
                onDeleteSelectedPermanently()
            },
            onDismiss = { confirmBatchDelete = false }
        )
    }

    confirmDeleteTarget?.let { target ->
        DeleteConfirmDialog(
            message = stringResource(R.string.trash_confirm_delete, target.displayName, FileOperations.formatBytes(target.sizeBytes)),
            onConfirm = {
                confirmDeleteTarget = null
                onDeleteSinglePermanently(target)
            },
            onDismiss = { confirmDeleteTarget = null }
        )
    }

    detailsTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { detailsTarget = null },
            containerColor = tokens.surface,
            title = { Text(entry.displayName, color = tokens.textPrimary, maxLines = 2) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Original Path: ${entry.originalPath}", style = KronoMonoNumericStyle.copy(color = tokens.textPrimary))
                    Text("Size: ${FileOperations.formatBytes(entry.sizeBytes)}", style = KronoMonoNumericStyle.copy(color = tokens.textMuted))
                    Text("Deleted: ${FileOperations.formatDate(entry.deletedAtMs)}", style = KronoMonoNumericStyle.copy(color = tokens.textMuted))
                    Text("Retention: ${entry.retentionDays} days (local-only)", style = KronoMonoNumericStyle.copy(color = tokens.accent))
                }
            },
            confirmButton = {
                Button(
                    onClick = { detailsTarget = null; onRestoreSingle(entry) },
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent, contentColor = tokens.onAccent)
                ) {
                    Text(stringResource(R.string.trash_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { detailsTarget = null }) {
                    Text(stringResource(R.string.btn_close), color = tokens.textMuted)
                }
            }
        )
    }
}
