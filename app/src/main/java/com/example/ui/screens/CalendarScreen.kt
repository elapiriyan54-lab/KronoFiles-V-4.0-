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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.FileIndexEntity
import com.example.model.ExecutionMode
import com.example.model.PermissionStatus
import com.example.ui.components.FileRowItem
import com.example.ui.components.KronoBatchActionBar
import com.example.ui.components.KronoTopBar
import com.example.ui.components.PermissionCard
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens
import java.text.DateFormatSymbols
import java.util.Calendar

@Composable
fun CalendarScreen(
    year: Int,
    month: Int,
    selectedDay: Int,
    daysWithFiles: Set<Int>,
    dayFiles: List<FileIndexEntity>,
    selectedIds: Set<Long>,
    permission: PermissionStatus,
    executionMode: ExecutionMode,
    onShiftMonth: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onSelectDay: (Int) -> Unit,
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
    var weekOnlyMode by remember { mutableStateOf(false) }

    val monthName = remember(month) { DateFormatSymbols().months.getOrElse(month) { "" } }
    val calMeta = remember(year, month) {
        val c = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstOffset = c.get(Calendar.DAY_OF_WEEK) - 1
        val maxDays = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        firstOffset to maxDays
    }
    val (firstDayOffset, daysInMonth) = calMeta
    val weekHeaders = listOf("S", "M", "T", "W", "T", "F", "S")

    Column(modifier = Modifier.fillMaxSize().background(tokens.bg)) {
        if (selectedIds.isNotEmpty()) {
            KronoBatchActionBar(
                selectedCount = selectedIds.size,
                allSelected = selectedIds.size == dayFiles.size && dayFiles.isNotEmpty(),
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
                routeTitle = stringResource(R.string.route_calendar),
                trailing = {
                    OutlinedButton(
                        onClick = onJumpToday,
                        modifier = Modifier.height(48.dp).testTag("calendar_today_button"),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Text(stringResource(R.string.calendar_today), color = tokens.accent)
                    }
                }
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (!permission.hasAnyReadAccess) {
                item(key = "cal_perm", contentType = "permission") {
                    PermissionCard(
                        status = permission,
                        onRequestMediaPermissions = onRequestMediaPermissions,
                        onOpenAllFilesAccess = onOpenAllFilesAccess,
                        onOpenAppSettings = onOpenAppSettings
                    )
                }
            }

            // Flat Calendar Card (strictly solid opaque day chips + dot indicator)
            item(key = "cal_grid", contentType = "calendar") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onShiftMonth(-1) }) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous month", tint = tokens.textPrimary)
                            }
                            Text(
                                text = "$monthName $year",
                                style = MaterialTheme.typography.titleSmall,
                                color = tokens.textPrimary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clickable { weekOnlyMode = !weekOnlyMode },
                                    shape = RoundedCornerShape(999.dp),
                                    color = tokens.slot,
                                    border = BorderStroke(1.dp, tokens.border)
                                ) {
                                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (weekOnlyMode) stringResource(R.string.calendar_week) else stringResource(R.string.calendar_month),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.accent
                                        )
                                    }
                                }
                                IconButton(onClick = { onShiftMonth(1) }) {
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next month", tint = tokens.textPrimary)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekHeaders.forEach { d ->
                                Text(
                                    text = d,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))

                        val totalCells = firstDayOffset + daysInMonth
                        val rowsCount = (totalCells + 6) / 7
                        val selectedRow = (firstDayOffset + selectedDay - 1) / 7

                        val rowIndices = if (weekOnlyMode) listOf(selectedRow) else (0 until rowsCount).toList()
                        rowIndices.forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (col in 0..6) {
                                    val dayNum = row * 7 + col - firstDayOffset + 1
                                    if (dayNum in 1..daysInMonth) {
                                        val isSelected = dayNum == selectedDay
                                        val hasFiles = dayNum in daysWithFiles
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .aspectRatio(1f)
                                                .clickable { onSelectDay(dayNum) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) tokens.slot else tokens.bg,
                                            border = BorderStroke(1.dp, if (isSelected) tokens.accent else tokens.border)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = KronoMonoNumericStyle.copy(
                                                        color = if (isSelected) tokens.accent else tokens.textPrimary
                                                    )
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                if (hasFiles) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(tokens.accent)
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.height(5.dp))
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "cal_day_header", contentType = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$selectedDay $monthName $year",
                        style = MaterialTheme.typography.titleSmall,
                        color = tokens.textPrimary
                    )
                    Text(
                        text = "${dayFiles.size} file(s)",
                        style = KronoMonoNumericStyle.copy(color = tokens.textMuted)
                    )
                }
            }

            if (dayFiles.isEmpty()) {
                item(key = "cal_empty_day", contentType = "empty_state") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Text(
                            text = stringResource(R.string.calendar_empty_date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = tokens.textMuted,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(dayFiles, key = { "cf_${it.id}" }, contentType = { "file_row" }) { item ->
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
