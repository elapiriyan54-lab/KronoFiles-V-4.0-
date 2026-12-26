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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.FileIndexEntity
import com.example.model.ExecutionMode
import com.example.model.FileCategory
import com.example.model.PdfProgressState
import com.example.model.PermissionStatus
import com.example.model.SortMode
import com.example.process.RuntimeGuard
import com.example.ui.components.FileGridTile
import com.example.ui.components.FileRowItem
import com.example.ui.components.KronoBatchActionBar
import com.example.ui.components.KronoTopBar
import com.example.ui.components.PdfProgressCard
import com.example.ui.components.PermissionCard
import com.example.ui.theme.kronoTokens

@Composable
fun FilesScreen(
    files: List<FileIndexEntity>,
    category: FileCategory,
    sortMode: SortMode,
    isGridView: Boolean,
    selectedIds: Set<Long>,
    permission: PermissionStatus,
    executionMode: ExecutionMode,
    pdfProgress: PdfProgressState,
    onCategorySelect: (FileCategory) -> Unit,
    onSortSelect: (SortMode) -> Unit,
    onToggleViewMode: () -> Unit,
    onLoadMore: () -> Unit,
    onScanNow: () -> Unit,
    onRequestMediaPermissions: () -> Unit,
    onOpenAllFilesAccess: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onBatchPdfRender: () -> Unit,
    onBatchMove: () -> Unit,
    onBatchCopy: () -> Unit,
    onBatchShare: () -> Unit,
    onBatchDrive: () -> Unit,
    onBatchTrash: () -> Unit,
    onCancelPdf: () -> Unit,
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
    val gridState = rememberLazyGridState()
    var sortMenuOpen by remember { mutableStateOf(false) }

    val scrolling = if (isGridView) gridState.isScrollInProgress else listState.isScrollInProgress
    LaunchedEffect(scrolling) {
        if (scrolling) RuntimeGuard.enterMode(ExecutionMode.Scrolling)
        else RuntimeGuard.exitMode(ExecutionMode.Scrolling)
    }

    val shouldLoadMoreList by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            files.isNotEmpty() && last >= files.size - 8
        }
    }
    val shouldLoadMoreGrid by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            files.isNotEmpty() && last >= files.size - 12
        }
    }
    LaunchedEffect(shouldLoadMoreList, isGridView) {
        if (!isGridView && shouldLoadMoreList) onLoadMore()
    }
    LaunchedEffect(shouldLoadMoreGrid, isGridView) {
        if (isGridView && shouldLoadMoreGrid) onLoadMore()
    }

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        if (selectedIds.isNotEmpty()) {
            KronoBatchActionBar(
                selectedCount = selectedIds.size,
                allSelected = selectedIds.size == files.size && files.isNotEmpty(),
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
                routeTitle = stringResource(R.string.route_files),
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (files.isNotEmpty()) {
                            IconButton(
                                onClick = onSelectAll,
                                modifier = Modifier.testTag("files_select_all_icon")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SelectAll,
                                    contentDescription = stringResource(R.string.files_select_all),
                                    tint = tokens.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onToggleViewMode,
                            modifier = Modifier.testTag("files_view_toggle")
                        ) {
                            Icon(
                                imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = if (isGridView) stringResource(R.string.files_view_list) else stringResource(R.string.files_view_grid),
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { sortMenuOpen = true },
                                modifier = Modifier.testTag("files_sort_button")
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
                                listOf(SortMode.DateDesc, SortMode.NameAsc, SortMode.SizeDesc, SortMode.TypeAsc).forEach { mode ->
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
                        IconButton(
                            onClick = onScanNow,
                            modifier = Modifier.testTag("files_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.home_scan_now),
                                tint = tokens.textMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )
        }

        // Category Filter Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val cats = listOf(
                FileCategory.All,
                FileCategory.Images,
                FileCategory.Videos,
                FileCategory.Pdfs,
                FileCategory.Documents,
                FileCategory.Audio,
                FileCategory.Downloads,
                FileCategory.Folders,
                FileCategory.SdOtg
            )
            items(cats, key = { it.name }, contentType = { "filter_chip" }) { cat ->
                val active = cat == category
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable { onCategorySelect(cat) }
                        .testTag("files_filter_${cat.name.lowercase()}"),
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) tokens.accent else tokens.surface,
                    border = BorderStroke(1.dp, if (active) tokens.accent else tokens.border)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp),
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
        }

        if (pdfProgress.isRunning) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                PdfProgressCard(progress = pdfProgress, onCancel = onCancelPdf)
            }
        }

        if (!permission.hasAnyReadAccess) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                PermissionCard(
                    status = permission,
                    onRequestMediaPermissions = onRequestMediaPermissions,
                    onOpenAllFilesAccess = onOpenAllFilesAccess,
                    onOpenAppSettings = onOpenAppSettings
                )
            }
        }
        if (files.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${category.label}: ${stringResource(R.string.files_empty)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textMuted
                        )
                        if (permission.hasAnyReadAccess) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onScanNow,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.accent,
                                    contentColor = tokens.onAccent
                                )
                            ) {
                                Text(stringResource(R.string.home_scan_now))
                            }
                        }
                    }
                }
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                gridItems(
                    items = files,
                    key = { "grid_${it.id}" },
                    contentType = { "file_tile" }
                ) { item ->
                    val isSel = item.id in selectedIds
                    FileGridTile(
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
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = files,
                    key = { "file_${it.id}" },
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
