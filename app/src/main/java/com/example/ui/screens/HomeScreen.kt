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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.FileIndexEntity
import com.example.model.ExecutionMode
import com.example.model.FileCategory
import com.example.model.KronoRoute
import com.example.model.PdfProgressState
import com.example.model.PermissionStatus
import com.example.model.StorageStats
import com.example.process.FileOperations
import com.example.process.RuntimeGuard
import com.example.ui.components.FileRowItem
import com.example.ui.components.KronoTopBar
import com.example.ui.components.PdfProgressCard
import com.example.ui.components.PermissionCard
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

@Composable
fun HomeScreen(
    stats: StorageStats,
    recentFiles: List<FileIndexEntity>,
    permission: PermissionStatus,
    executionMode: ExecutionMode,
    isIndexing: Boolean,
    isDarkTheme: Boolean,
    pdfProgress: PdfProgressState,
    onToggleTheme: () -> Unit,
    onRequestMediaPermissions: () -> Unit,
    onOpenAllFilesAccess: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onScanNow: () -> Unit,
    onNavigate: (KronoRoute) -> Unit,
    onOpenCategory: (FileCategory) -> Unit,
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

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) RuntimeGuard.enterMode(ExecutionMode.Scrolling)
        else RuntimeGuard.exitMode(ExecutionMode.Scrolling)
    }

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        KronoTopBar(
            routeTitle = stringResource(R.string.route_home),
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clickable(onClick = onToggleTheme)
                            .testTag("home_theme_toggle"),
                        shape = RoundedCornerShape(999.dp),
                        color = tokens.heroSurface,
                        border = BorderStroke(1.dp, tokens.heroBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Switch theme",
                                tint = tokens.heroTextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isDarkTheme) "Light" else "Dark",
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.heroTextPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (permission.hasAnyReadAccess) {
                        IconButton(
                            onClick = onScanNow,
                            enabled = !isIndexing,
                            modifier = Modifier.testTag("home_scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.home_scan_now),
                                tint = tokens.topBarText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pdfProgress.isRunning) {
                item(key = "home_pdf_progress", contentType = "progress") {
                    PdfProgressCard(progress = pdfProgress, onCancel = onCancelPdf)
                }
            }

            // Compact, non-intrusive permission strip
            if (!permission.hasAnyReadAccess) {
                item(key = "home_permission_strip", contentType = "permission") {
                    PermissionCard(
                        status = permission,
                        onRequestMediaPermissions = onRequestMediaPermissions,
                        onOpenAllFilesAccess = onOpenAllFilesAccess,
                        onOpenAppSettings = onOpenAppSettings
                    )
                }
            }

            // 1. Hero Storage Usage Gauge Card (high-contrast frost monolith in Dark / alabaster card in Light)
            item(key = "home_storage_gauge", contentType = "storage_gauge") {
                val total = stats.deviceTotalBytes
                val free = stats.deviceFreeBytes
                val used = (total - free).coerceAtLeast(0L)
                val usedFraction = if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                val usedPercent = (usedFraction * 100f).toInt()

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = tokens.heroSurface,
                    border = BorderStroke(1.dp, tokens.heroBorder)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Device Storage",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.heroTextPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (total > 0L) {
                                        "${FileOperations.formatBytes(used)} of ${FileOperations.formatBytes(total)}"
                                    } else {
                                        "Local storage metrics unavailable"
                                    },
                                    style = KronoMonoNumericStyle.copy(color = tokens.heroTextMuted)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = tokens.ctaBg
                            ) {
                                Text(
                                    text = if (total > 0L) "$usedPercent% USED" else "—",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tokens.ctaText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        LinearProgressIndicator(
                            progress = { usedFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = tokens.accent,
                            trackColor = if (tokens.isDark) androidx.compose.ui.graphics.Color(0xFFD1DAE6) else tokens.slot
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StorageBreakdownSlot(
                                label = "Used",
                                value = if (total > 0L) FileOperations.formatBytes(used) else "—",
                                onHero = true,
                                modifier = Modifier.weight(1f)
                            )
                            StorageBreakdownSlot(
                                label = "Free",
                                value = if (total > 0L) FileOperations.formatBytes(free) else "—",
                                onHero = true,
                                modifier = Modifier.weight(1f)
                            )
                            StorageBreakdownSlot(
                                label = "Indexed",
                                value = "${stats.totalIndexed}",
                                onHero = true,
                                modifier = Modifier.weight(1f)
                            )
                            StorageBreakdownSlot(
                                label = "Trash",
                                value = "${stats.trashCount}",
                                onHero = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Tappable Category Cards Grid (2x3: Images, Videos, PDFs, Documents, Audio, Downloads)
            item(key = "home_categories_header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Categories",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "Tap to browse",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted
                    )
                }
            }

            item(key = "home_categories_row1", contentType = "category_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryCard(
                        icon = Icons.Rounded.Image,
                        title = "Images",
                        count = stats.imageCount,
                        onClick = { onOpenCategory(FileCategory.Images) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_cat_images")
                    )
                    CategoryCard(
                        icon = Icons.Rounded.VideoFile,
                        title = "Videos",
                        count = stats.videoCount,
                        onClick = { onOpenCategory(FileCategory.Videos) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_cat_videos")
                    )
                }
            }

            item(key = "home_categories_row2", contentType = "category_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryCard(
                        icon = Icons.Rounded.PictureAsPdf,
                        title = "PDFs",
                        count = stats.pdfCount,
                        onClick = { onOpenCategory(FileCategory.Pdfs) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_cat_pdfs")
                    )
                    CategoryCard(
                        icon = Icons.Rounded.Description,
                        title = "Documents",
                        count = stats.documentCount,
                        onClick = { onOpenCategory(FileCategory.Documents) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_cat_documents")
                    )
                }
            }

            item(key = "home_categories_row3", contentType = "category_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryCard(
                        icon = Icons.Rounded.AudioFile,
                        title = "Audio",
                        count = stats.audioCount,
                        onClick = { onOpenCategory(FileCategory.Audio) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_cat_audio")
                    )
                    CategoryCard(
                        icon = Icons.Rounded.Download,
                        title = "Downloads",
                        count = stats.downloadCount,
                        onClick = { onOpenCategory(FileCategory.Downloads) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_cat_downloads")
                    )
                }
            }

            // 3. Quick Actions Row
            item(key = "home_quick_actions", contentType = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionChip(
                        icon = Icons.Rounded.Folder,
                        label = stringResource(R.string.action_select_all_files),
                        onClick = { onOpenCategory(FileCategory.All) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_files")
                    )
                    QuickActionChip(
                        icon = Icons.Rounded.PictureAsPdf,
                        label = stringResource(R.string.action_pdf_render),
                        onClick = { onNavigate(KronoRoute.DocStudio) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_pdf")
                    )
                    QuickActionChip(
                        icon = Icons.Rounded.CloudUpload,
                        label = stringResource(R.string.action_drive_queue),
                        onClick = { onNavigate(KronoRoute.Drive) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_quick_drive")
                    )
                }
            }

            // 4. Recent Files Section
            item(key = "home_recent_header", contentType = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_recent_files),
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "${stats.totalIndexed} indexed",
                        style = KronoMonoNumericStyle.copy(color = tokens.textMuted)
                    )
                }
            }

            if (recentFiles.isEmpty()) {
                item(key = "home_empty_recent", contentType = "empty_state") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.home_empty_recent),
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.textMuted
                            )
                            if (permission.hasAnyReadAccess) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = onScanNow,
                                    enabled = !isIndexing,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("home_index_now_button"),
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.accent,
                                        contentColor = tokens.onAccent
                                    )
                                ) {
                                    Text(if (isIndexing) "Indexing…" else stringResource(R.string.home_scan_now))
                                }
                            }
                        }
                    }
                }
            } else {
                items(
                    items = recentFiles,
                    key = { "home_${it.id}" },
                    contentType = { "file_row" }
                ) { item ->
                    FileRowItem(
                        item = item,
                        selected = false,
                        executionMode = executionMode,
                        onClick = { onOpenFile(item) },
                        onLongClick = { onNavigate(KronoRoute.Files) },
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

            // 5. Quiet Offline Status Strip
            item(key = "home_offline_strip", contentType = "status_strip") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate(KronoRoute.Diagnostics) }
                        .testTag("home_diagnostics_strip"),
                    shape = RoundedCornerShape(14.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = tokens.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.home_offline_status),
                                style = MaterialTheme.typography.labelLarge,
                                color = tokens.textPrimary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = executionMode.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textMuted
                            )
                            Icon(
                                imageVector = Icons.Rounded.MonitorHeart,
                                contentDescription = "Diagnostics",
                                tint = tokens.accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageBreakdownSlot(
    label: String,
    value: String,
    onHero: Boolean,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    val bgColor = if (onHero && tokens.isDark) androidx.compose.ui.graphics.Color(0xFFDCE4EF) else tokens.slot
    val valColor = if (onHero) tokens.heroTextPrimary else tokens.textPrimary
    val lblColor = if (onHero) tokens.heroTextMuted else tokens.textMuted
    Column(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = "tnum",
                color = valColor
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = lblColor,
            maxLines = 1
        )
    }
}

@Composable
private fun CategoryCard(
    icon: ImageVector,
    title: String,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    Surface(
        modifier = modifier
            .height(74.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = tokens.surface,
        border = BorderStroke(1.dp, tokens.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(tokens.slot, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = tokens.accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$count items",
                    style = KronoMonoNumericStyle.copy(color = tokens.textMuted),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    Surface(
        modifier = modifier
            .height(50.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = tokens.surface,
        border = BorderStroke(1.dp, tokens.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tokens.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
