package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens

/**
 * Top Atmospheric Header Band (static gradient matching 52316.jpg reference).
 * Zero blur / zero heavy shaders; crisp 1dp bottom border.
 */
@Composable
fun KronoTopBar(
    routeTitle: String,
    trailing: @Composable (() -> Unit)? = null
) {
    val tokens = kronoTokens
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tokens.topBandStart,
                        tokens.topBandMid,
                        tokens.topBandEnd
                    )
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .height(48.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.topBarText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = tokens.ctaBg,
                    border = BorderStroke(1.dp, tokens.border)
                ) {
                    Text(
                        text = routeTitle.uppercase(),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.ctaText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            trailing?.invoke()
        }
        HorizontalDivider(thickness = 1.dp, color = tokens.border)
    }
}

/**
 * Fixed-height batch action bar for multi-select / "Select All" mode.
 */
@Composable
fun KronoBatchActionBar(
    selectedCount: Int,
    allSelected: Boolean,
    isTrashMode: Boolean = false,
    onSelectAllToggle: () -> Unit,
    onClear: () -> Unit,
    onPdfRender: () -> Unit = {},
    onMove: () -> Unit = {},
    onCopy: () -> Unit = {},
    onShare: () -> Unit = {},
    onDrive: () -> Unit = {},
    onTrashOrDelete: () -> Unit,
    onRestore: () -> Unit = {}
) {
    val tokens = kronoTokens
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.topBandStart)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        color = tokens.heroSurface,
        border = BorderStroke(1.dp, tokens.heroBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.testTag("batch_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.files_clear),
                    tint = tokens.heroTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = "$selectedCount",
                style = KronoMonoNumericStyle.copy(color = tokens.accent),
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onSelectAllToggle,
                modifier = Modifier.testTag("batch_select_all_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelectAll,
                    contentDescription = stringResource(R.string.files_select_all),
                    tint = if (allSelected) tokens.accent else tokens.heroTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            if (isTrashMode) {
                IconButton(
                    onClick = onRestore,
                    modifier = Modifier.testTag("batch_restore_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestoreFromTrash,
                        contentDescription = stringResource(R.string.trash_restore),
                        tint = tokens.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onTrashOrDelete,
                    modifier = Modifier.testTag("batch_delete_perm_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.trash_delete_permanently),
                        tint = tokens.destructive,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onPdfRender,
                    modifier = Modifier.testTag("batch_pdf_render_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = stringResource(R.string.menu_pdf_render),
                        tint = tokens.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onMove,
                    modifier = Modifier.testTag("batch_move_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DriveFileMove,
                        contentDescription = stringResource(R.string.menu_move),
                        tint = tokens.heroTextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("batch_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FileCopy,
                        contentDescription = stringResource(R.string.menu_copy),
                        tint = tokens.heroTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("batch_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.menu_share),
                        tint = tokens.heroTextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onDrive,
                    modifier = Modifier.testTag("batch_drive_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = stringResource(R.string.menu_upload_drive),
                        tint = tokens.heroTextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onTrashOrDelete,
                    modifier = Modifier.testTag("batch_trash_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.menu_move_trash),
                        tint = tokens.destructive,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
