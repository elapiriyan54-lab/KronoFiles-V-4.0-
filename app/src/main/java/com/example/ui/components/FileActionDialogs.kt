package com.example.ui.components

import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.db.FileIndexEntity
import com.example.model.ConflictState
import com.example.model.ExecutionMode
import com.example.model.MediaPlayerState
import com.example.process.FileOperations
import com.example.process.RuntimeGuard
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun RenameDialog(
    item: FileIndexEntity,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = kronoTokens
    var text by remember(item.id) { mutableStateOf(item.displayName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text(stringResource(R.string.menu_rename), color = tokens.textPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim()) },
                enabled = text.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.accent,
                    contentColor = tokens.onAccent
                )
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = tokens.textMuted)
            }
        }
    )
}

@Composable
fun FileDetailsDialog(
    item: FileIndexEntity,
    onDismiss: () -> Unit
) {
    val tokens = kronoTokens
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = item.displayName,
                color = tokens.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Category", item.category)
                DetailRow("MIME Type", item.mimeType)
                DetailRow("Size", FileOperations.formatBytes(item.sizeBytes))
                DetailRow("Modified", FileOperations.formatDate(item.modifiedEpochMs))
                if (item.widthPx > 0 && item.heightPx > 0) {
                    DetailRow("Resolution", "${item.widthPx} × ${item.heightPx}")
                }
                if (item.durationMs > 0L) {
                    DetailRow("Duration", "${item.durationMs / 1000L} s")
                }
                DetailRow("Path", item.path)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_close), color = tokens.accent)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    val tokens = kronoTokens
    Column {
        Text(text = label.uppercase(), style = MaterialTheme.typography.labelSmall, color = tokens.textMuted)
        Text(text = value, style = KronoMonoNumericStyle.copy(color = tokens.textPrimary))
    }
}

@Composable
fun FolderPickerDialog(
    title: String,
    folders: List<String>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = kronoTokens
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text(title, color = tokens.textPrimary) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(folders, key = { it }, contentType = { "folder_row" }) { folder ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(folder) },
                        shape = RoundedCornerShape(10.dp),
                        color = tokens.slot,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Folder, null, tint = tokens.accent, modifier = Modifier.size(18.dp))
                            Text(
                                text = folder,
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = tokens.textMuted)
            }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = kronoTokens
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text(stringResource(R.string.trash_delete_permanently), color = tokens.destructive) },
        text = { Text(message, color = tokens.textPrimary) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = tokens.destructive,
                    contentColor = tokens.onDestructive
                )
            ) {
                Text(stringResource(R.string.btn_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel), color = tokens.textMuted)
            }
        }
    )
}

@Composable
fun RestoreConflictDialog(
    conflict: ConflictState,
    onKeepBoth: () -> Unit,
    onReplace: () -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = kronoTokens
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = { Text(stringResource(R.string.conflict_title), color = tokens.textPrimary) },
        text = {
            Text(
                text = "\"${conflict.displayName}\" already exists at:\n${conflict.targetPath}",
                color = tokens.textMuted,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onKeepBoth,
                    border = BorderStroke(1.dp, tokens.accent)
                ) {
                    Text(stringResource(R.string.conflict_keep_both), color = tokens.accent)
                }
                Button(
                    onClick = onReplace,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accent,
                        contentColor = tokens.onAccent
                    )
                ) {
                    Text(stringResource(R.string.conflict_replace))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.conflict_cancel), color = tokens.textMuted)
            }
        }
    )
}

/**
 * Built-in Video/Audio playback dialog with ExecutionMode lease,
 * seek bar, codec/corrupt file fallback, and External Player option.
 */
@Composable
fun MediaPlayerDialog(
    state: MediaPlayerState,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val tokens = kronoTokens
    var playbackError by remember(state.path) { mutableStateOf<String?>(null) }
    var isPlaying by remember(state.path) { mutableStateOf(false) }
    var positionMs by remember(state.path) { mutableIntStateOf(0) }
    var durationMs by remember(state.path) { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        RuntimeGuard.enterMode(ExecutionMode.PlayingMedia)
        onDispose { RuntimeGuard.exitMode(ExecutionMode.PlayingMedia) }
    }

    val audioPlayer = remember(state.path, state.isVideo) {
        if (!state.isVideo) {
            try {
                MediaPlayer().apply {
                    val file = File(state.path)
                    if (file.exists() && file.canRead()) {
                        setDataSource(state.path)
                    } else if (state.uriString.isNotBlank()) {
                        setDataSource(context, Uri.parse(state.uriString))
                    }
                    setOnErrorListener { _, what, extra ->
                        playbackError = "Codec/file error ($what/$extra). Try external player."
                        true
                    }
                    prepareAsync()
                    setOnPreparedListener { mp ->
                        durationMs = mp.duration.coerceAtLeast(1)
                        mp.start()
                        isPlaying = true
                    }
                }
            } catch (t: Throwable) {
                playbackError = t.message ?: "Unable to play audio file"
                null
            }
        } else null
    }

    DisposableEffect(audioPlayer) {
        onDispose {
            try {
                audioPlayer?.stop()
                audioPlayer?.release()
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(audioPlayer, isPlaying) {
        while (audioPlayer != null && isPlaying) {
            try {
                positionMs = audioPlayer.currentPosition
            } catch (_: Throwable) {
            }
            delay(400)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tokens.surface,
        title = {
            Text(
                text = state.title,
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (playbackError != null) {
                    Surface(
                        color = tokens.slot,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, tokens.destructive)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Playback Fallback", style = MaterialTheme.typography.titleSmall, color = tokens.destructive)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(playbackError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = tokens.textMuted)
                        }
                    }
                } else if (state.isVideo) {
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(tokens.bg),
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val file = File(state.path)
                                if (file.exists() && file.canRead()) {
                                    setVideoPath(state.path)
                                } else if (state.uriString.isNotBlank()) {
                                    setVideoURI(Uri.parse(state.uriString))
                                }
                                setOnErrorListener { _, what, extra ->
                                    playbackError = "Unsupported codec or corrupt video ($what/$extra)."
                                    true
                                }
                                setOnPreparedListener {
                                    start()
                                    isPlaying = true
                                }
                            }
                        }
                    )
                } else {
                    Surface(
                        color = tokens.slot,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, durationMs.coerceAtLeast(1).toFloat()),
                                onValueChange = {
                                    positionMs = it.toInt()
                                    try { audioPlayer?.seekTo(positionMs) } catch (_: Throwable) {}
                                },
                                valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accent,
                                    activeTrackColor = tokens.accent,
                                    inactiveTrackColor = tokens.border
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${positionMs / 1000}s", style = KronoMonoNumericStyle.copy(color = tokens.textMuted))
                                Text("${durationMs / 1000}s", style = KronoMonoNumericStyle.copy(color = tokens.textMuted))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = {
                                    val target = (positionMs - 10_000).coerceAtLeast(0)
                                    try { audioPlayer?.seekTo(target); positionMs = target } catch (_: Throwable) {}
                                }) {
                                    Icon(Icons.Rounded.SkipPrevious, "Rewind 10s", tint = tokens.textPrimary)
                                }
                                IconButton(onClick = {
                                    try {
                                        if (isPlaying) {
                                            audioPlayer?.pause()
                                            isPlaying = false
                                        } else {
                                            audioPlayer?.start()
                                            isPlaying = true
                                        }
                                    } catch (_: Throwable) {}
                                }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = tokens.accent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                IconButton(onClick = {
                                    val target = (positionMs + 10_000).coerceAtMost(durationMs)
                                    try { audioPlayer?.seekTo(target); positionMs = target } catch (_: Throwable) {}
                                }) {
                                    Icon(Icons.Rounded.SkipNext, "Forward 10s", tint = tokens.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onOpenExternal,
                border = BorderStroke(1.dp, tokens.border)
            ) {
                Icon(Icons.Rounded.OpenInNew, null, tint = tokens.accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("External Player", color = tokens.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_close), color = tokens.textMuted)
            }
        }
    )
}
