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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.db.FileIndexEntity
import com.example.model.ExecutionMode
import com.example.model.FileCategory
import com.example.model.KronoRoute
import com.example.model.PermissionStatus
import com.example.model.SearchQuickFilter
import com.example.model.SortMode
import com.example.process.RuntimeGuard
import com.example.ui.components.FileRowItem
import com.example.ui.components.KronoBatchActionBar
import com.example.ui.components.KronoTopBar
import com.example.ui.components.PermissionCard
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

@Composable
fun SearchScreen(
    query: String,
    category: FileCategory,
    sortMode: SortMode,
    quickFilter: SearchQuickFilter,
    results: List<FileIndexEntity>,
    recentSearches: List<String>,
    latencyMs: Long?,
    selectedIds: Set<Long>,
    permission: PermissionStatus,
    executionMode: ExecutionMode,
    onQueryChange: (String) -> Unit,
    onCategorySelect: (FileCategory) -> Unit,
    onSortSelect: (SortMode) -> Unit,
    onQuickFilterSelect: (SearchQuickFilter) -> Unit,
    onApplyRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearAllRecent: () -> Unit,
    onRequestMediaPermissions: () -> Unit,
    onOpenAllFilesAccess: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onNavigateDiagnostics: () -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchPdfRender: () -> Unit,
    onBatchMove: () -> Unit,
    onBatchCopy: () -> Unit,
    onBatchShare: () -> Unit,
    onBatchDrive: () -> Unit,
    onBatchTrash: () -> Unit,
    onOpenFile: (FileIndexEntity) -> Unit,
    onShareFile: (FileIndexEntity) -> Unit,
    onRenameFile: (FileIndexEntity) -> Unit,
    onMoveFile: (FileIndexEntity) -> Unit,
    onCopyFile: (FileIndexEntity) -> Unit,
    onPdfRenderFile: (FileIndexEntity) -> Unit,
    onDriveFile: (FileIndexEntity) -> Unit,
    onTrashFile: (FileIndexEntity) -> Unit,
    onDeletePermFile: (FileIndexEntity) -> Unit,
    onDetailsFile: (FileIndexEntity) -> Unit
) {
    val tokens = kronoTokens
    val listState = rememberLazyListState()
    var sortMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) RuntimeGuard.enterMode(ExecutionMode.Scrolling)
        else RuntimeGuard.exitMode(ExecutionMode.Scrolling)
    }

    val hasActiveFilter = query.isNotBlank() || category != FileCategory.All || quickFilter != SearchQuickFilter.None

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        if (selectedIds.isNotEmpty()) {
            KronoBatchActionBar(
                selectedCount = selectedIds.size,
                allSelected = selectedIds.size == results.size && results.isNotEmpty(),
                onSelectAllToggle = onSelectAll,
                onClear = onClearSelection,
                onPdfRender = onBatchPdfRender,
                onMove = onBatchMove,
                onCopy = onBatchCopy,
                onShare = onBatchShare,
                onDrive = onBatchDrive,
                onTrashOrDelete = onBatchTrash
            )
        } else {
            KronoTopBar(
                routeTitle = stringResource(R.string.route_search),
                trailing = {
                    Box {
                        IconButton(
                            onClick = { sortMenuOpen = true },
                            modifier = Modifier.testTag("search_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort",
                                tint = tokens.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                            modifier = Modifier.background(tokens.surface)
                        ) {
                            listOf(SortMode.Relevance, SortMode.DateDesc, SortMode.NameAsc, SortMode.SizeDesc).forEach { mode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = mode.label,
                                            color = if (mode == sortMode) tokens.accent else tokens.textPrimary
                                        )
                                    },
                                    onClick = {
                                        sortMenuOpen = false
                                        onSortSelect(mode)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }

        // Solid Search Input Field
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.search_hint),
                    color = tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, null, tint = tokens.accent, modifier = Modifier.size(20.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, "Clear", tint = tokens.textMuted, modifier = Modifier.size(18.dp))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = tokens.surface,
                unfocusedContainerColor = tokens.surface,
                focusedBorderColor = tokens.accent,
                unfocusedBorderColor = tokens.border,
                focusedTextColor = tokens.textPrimary,
                unfocusedTextColor = tokens.textPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("search_input")
        )

        // Category + Quick Filter Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(FileCategory.entries, key = { "sc_${it.name}" }, contentType = { "filter_chip" }) { cat ->
                val active = cat == category
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { onCategorySelect(cat) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) tokens.accent else tokens.surface,
                    border = BorderStroke(1.dp, if (active) tokens.accent else tokens.border)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) tokens.onAccent else tokens.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
            items(
                listOf(SearchQuickFilter.Today, SearchQuickFilter.ThisWeek, SearchQuickFilter.Over10Mb),
                key = { "sq_${it.name}" },
                contentType = { "quick_filter_chip" }
            ) { qf ->
                val active = qf == quickFilter
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { onQuickFilterSelect(qf) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) tokens.slot else tokens.surface,
                    border = BorderStroke(1.dp, if (active) tokens.accent else tokens.border)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 13.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = qf.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) tokens.accent else tokens.textMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (!permission.hasAnyReadAccess) {
                item(key = "search_perm", contentType = "permission") {
                    PermissionCard(
                        status = permission,
                        onRequestMediaPermissions = onRequestMediaPermissions,
                        onOpenAllFilesAccess = onOpenAllFilesAccess,
                        onOpenAppSettings = onOpenAppSettings
                    )
                }
            }

            if (!hasActiveFilter) {
                if (recentSearches.isNotEmpty()) {
                    item(key = "recent_search_hdr", contentType = "header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.search_recent),
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.textPrimary
                            )
                            TextButton(onClick = onClearAllRecent) {
                                Text(stringResource(R.string.search_clear_all), color = tokens.accent)
                            }
                        }
                    }
                    items(recentSearches, key = { "rs_$it" }, contentType = { "recent_row" }) { term ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onApplyRecent(term) },
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.History, null, tint = tokens.textMuted, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = term,
                                    color = tokens.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(onClick = { onRemoveRecent(term) }) {
                                    Icon(Icons.Rounded.Close, "Remove", tint = tokens.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                } else {
                    item(key = "search_idle_empty", contentType = "empty_state") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Text(
                                text = stringResource(R.string.search_empty_prompt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textMuted,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                }
            } else {
                item(key = "search_meta", contentType = "filter_meta") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${results.size} match(es)",
                            style = KronoMonoNumericStyle.copy(color = tokens.textMuted)
                        )
                        latencyMs?.let {
                            Text(
                                text = "${it} ms local",
                                style = KronoMonoNumericStyle.copy(color = tokens.accent)
                            )
                        }
                    }
                }

                if (results.isEmpty()) {
                    item(key = "search_no_results", contentType = "empty_state") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                Text(
                                    text = stringResource(R.string.search_no_results),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tokens.textMuted
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                TextButton(onClick = onNavigateDiagnostics) {
                                    Text("Open Diagnostics", color = tokens.accent)
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = results,
                        key = { "sr_${it.id}" },
                        contentType = { "file_row" }
                    ) { item ->
                        val isSel = item.id in selectedIds
                        FileRowItem(
                            item = item,
                            selected = isSel,
                            executionMode = executionMode,
                            onClick = { if (selectedIds.isNotEmpty()) onToggleSelect(item.id) else onOpenFile(item) },
                            onLongClick = { onToggleSelect(item.id) },
                            onOpen = { onOpenFile(item) },
                            onShare = { onShareFile(item) },
                            onRename = { onRenameFile(item) },
                            onMove = { onMoveFile(item) },
                            onCopy = { onCopyFile(item) },
                            onPdfRender = { onPdfRenderFile(item) },
                            onUploadDrive = { onDriveFile(item) },
                            onMoveTrash = { onTrashFile(item) },
                            onDeletePermanently = { onDeletePermFile(item) },
                            onDetails = { onDetailsFile(item) }
                        )
                    }
                }
            }
        }
    }
}
