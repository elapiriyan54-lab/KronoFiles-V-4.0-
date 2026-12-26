package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.FileIndexEntity
import com.example.model.ExecutionMode
import com.example.process.FileOperations
import com.example.process.ThumbnailLoader
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

fun iconForCategory(category: String): ImageVector = when (category) {
    "Images" -> Icons.Rounded.Image
    "Videos" -> Icons.Rounded.VideoFile
    "Audio" -> Icons.Rounded.AudioFile
    "PDFs" -> Icons.Rounded.PictureAsPdf
    "Archives" -> Icons.Rounded.Archive
    "Folders" -> Icons.Rounded.Folder
    else -> Icons.Rounded.Description
}

@Composable
private fun FileThumbBox(
    item: FileIndexEntity,
    executionMode: ExecutionMode,
    sizeDp: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = kronoTokens
    var bitmap by remember(item.path) {
        mutableStateOf<Bitmap?>(ThumbnailLoader.getCached("${item.path}@144"))
    }

    LaunchedEffect(item.path, executionMode) {
        if (bitmap == null &&
            (item.category == "Images" || item.category == "Videos") &&
            !executionMode.shouldThrottleThumbnails
        ) {
            bitmap = ThumbnailLoader.loadThumbnail(
                context = context,
                path = item.path,
                uriString = item.uriString,
                category = item.category,
                targetSizePx = 144
            )
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tokens.slot),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = iconForCategory(item.category),
                contentDescription = item.category,
                tint = if (item.category == "PDFs" || item.category == "Folders") tokens.accent else tokens.textMuted,
                modifier = Modifier.size((sizeDp * 0.48f).dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRowItem(
    item: FileIndexEntity,
    selected: Boolean,
    executionMode: ExecutionMode,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onPdfRender: () -> Unit,
    onUploadDrive: () -> Unit,
    onMoveTrash: () -> Unit,
    onDeletePermanently: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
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
            Box {
                FileThumbBox(
                    item = item,
                    executionMode = executionMode,
                    sizeDp = 46,
                    modifier = Modifier.size(46.dp)
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(tokens.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = tokens.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val sizeLabel = if (item.isDirectory) "FOLDER" else FileOperations.formatBytes(item.sizeBytes)
                    Text(
                        text = item.extension.uppercase().ifEmpty { item.category.uppercase() },
                        style = KronoMonoNumericStyle.copy(color = tokens.accent),
                        maxLines = 1
                    )
                    Text(
                        text = sizeLabel,
                        style = KronoMonoNumericStyle.copy(color = tokens.textMuted),
                        maxLines = 1
                    )
                    Text(
                        text = FileOperations.formatShortDate(item.modifiedEpochMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_options),
                        tint = tokens.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                FileOverflowMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    onOpen = { menuExpanded = false; onOpen() },
                    onShare = { menuExpanded = false; onShare() },
                    onRename = { menuExpanded = false; onRename() },
                    onMove = { menuExpanded = false; onMove() },
                    onCopy = { menuExpanded = false; onCopy() },
                    onPdfRender = { menuExpanded = false; onPdfRender() },
                    onUploadDrive = { menuExpanded = false; onUploadDrive() },
                    onMoveTrash = { menuExpanded = false; onMoveTrash() },
                    onDeletePermanently = { menuExpanded = false; onDeletePermanently() },
                    onDetails = { menuExpanded = false; onDetails() }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridTile(
    item: FileIndexEntity,
    selected: Boolean,
    executionMode: ExecutionMode,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onPdfRender: () -> Unit,
    onUploadDrive: () -> Unit,
    onMoveTrash: () -> Unit,
    onDeletePermanently: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) tokens.slot else tokens.surface,
        border = BorderStroke(1.dp, if (selected) tokens.accent else tokens.border)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.15f)
            ) {
                FileThumbBox(
                    item = item,
                    executionMode = executionMode,
                    sizeDp = 72,
                    modifier = Modifier.fillMaxSize()
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(tokens.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = tokens.onAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (item.isDirectory) "FOLDER" else FileOperations.formatBytes(item.sizeBytes),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textMuted,
                        maxLines = 1
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = tokens.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    FileOverflowMenu(
                        expanded = menuExpanded,
                        onDismiss = { menuExpanded = false },
                        onOpen = { menuExpanded = false; onOpen() },
                        onShare = { menuExpanded = false; onShare() },
                        onRename = { menuExpanded = false; onRename() },
                        onMove = { menuExpanded = false; onMove() },
                        onCopy = { menuExpanded = false; onCopy() },
                        onPdfRender = { menuExpanded = false; onPdfRender() },
                        onUploadDrive = { menuExpanded = false; onUploadDrive() },
                        onMoveTrash = { menuExpanded = false; onMoveTrash() },
                        onDeletePermanently = { menuExpanded = false; onDeletePermanently() },
                        onDetails = { menuExpanded = false; onDetails() }
                    )
                }
            }
        }
    }
}

@Composable
private fun FileOverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onPdfRender: () -> Unit,
    onUploadDrive: () -> Unit,
    onMoveTrash: () -> Unit,
    onDeletePermanently: () -> Unit,
    onDetails: () -> Unit
) {
    val tokens = kronoTokens
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(tokens.surface)
    ) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_open), color = tokens.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.OpenInNew, null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp)) },
            onClick = onOpen
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_share), color = tokens.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.Share, null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp)) },
            onClick = onShare
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_rename), color = tokens.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.TextFields, null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp)) },
            onClick = onRename
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_move), color = tokens.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.DriveFileMove, null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp)) },
            onClick = onMove
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_copy), color = tokens.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.FileCopy, null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp)) },
            onClick = onCopy
        )
        HorizontalDivider(color = tokens.border)
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_pdf_render), color = tokens.accent) },
            leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null, tint = tokens.accent, modifier = Modifier.size(18.dp)) },
            onClick = onPdfRender
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_upload_drive), color = tokens.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.CloudUpload, null, tint = tokens.textPrimary, modifier = Modifier.size(18.dp)) },
            onClick = onUploadDrive
        )
        HorizontalDivider(color = tokens.border)
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_move_trash), color = tokens.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = tokens.destructive, modifier = Modifier.size(18.dp)) },
            onClick = onMoveTrash
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_delete_perm), color = tokens.destructive) },
            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = tokens.destructive, modifier = Modifier.size(18.dp)) },
            onClick = onDeletePermanently
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_details), color = tokens.textMuted) },
            leadingIcon = { Icon(Icons.Rounded.Info, null, tint = tokens.textMuted, modifier = Modifier.size(18.dp)) },
            onClick = onDetails
        )
    }
}
