package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.db.AudioPlaylistEntity
import com.example.data.db.AudioQueueTrackEntity
import com.example.data.db.FileIndexEntity
import com.example.process.AudioPlaybackState
import com.example.process.AudioRepeatMode
import com.example.process.FileOperations
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens
import kotlin.math.abs
import kotlin.math.atan2

@Composable
fun AudioPlayerSheet(
    state: AudioPlaybackState,
    playlists: List<AudioPlaylistEntity>,
    selectedPlaylistId: Long,
    queueTracks: List<AudioQueueTrackEntity>,
    availableAudioFiles: List<FileIndexEntity>,
    allowHeavyAnimations: Boolean,
    onClose: () -> Unit,
    onPauseForBackground: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onRetryCurrent: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenExternal: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onSelectPlaylist: (Long) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (AudioPlaylistEntity) -> Unit,
    onMovePlaylist: (Int, Int) -> Unit,
    onPlayTrack: (AudioQueueTrackEntity) -> Unit,
    onAddAudioFile: (FileIndexEntity) -> Unit,
    onRemoveTrack: (AudioQueueTrackEntity) -> Unit,
    onMoveTrack: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    val lifecycleOwner = LocalLifecycleOwner.current

    BackHandler(onBack = onClose)

    var isLifecycleStarted by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> isLifecycleStarted = true
                Lifecycle.Event.ON_STOP -> {
                    isLifecycleStarted = false
                    onPauseForBackground()
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var isSeeking by remember { mutableStateOf(false) }
    var isScrubbingDisc by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Queue, 1 = Playlists
    var showAddTrackDialog by remember { mutableStateOf(false) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    // Vinyl disc rotation gated strictly by playback, lifecycle, seek/scrub drag, and animation toggle
    val shouldSpin = state.isPlaying && isLifecycleStarted && allowHeavyAnimations && !isSeeking && !isScrubbingDisc
    var discAngle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(shouldSpin) {
        if (!shouldSpin) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaSec = (frameNanos - lastNanos) / 1_000_000_000f
                    discAngle = (discAngle + deltaSec * 36f) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val safeDuration = state.durationMs.coerceAtLeast(1L)
    val displayPositionMs = if (isSeeking || isScrubbingDisc) (seekFraction * safeDuration).toLong() else state.positionMs
    val currentSliderValue = if (isSeeking || isScrubbingDisc) seekFraction else (state.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val activePlaylistName = if (selectedPlaylistId == 0L) "Active Queue" else {
        playlists.find { it.id == selectedPlaylistId }?.name ?: "Playlist"
    }
    val currentTrackIndex = queueTracks.indexOfFirst {
        state.currentTrack != null && (it.id == state.currentTrack.id || it.filePath == state.currentTrack.filePath)
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("audio_player_sheet"),
        color = tokens.bg
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Static Atmospheric Header Band (zero blur)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(tokens.topBandStart, tokens.topBandMid, tokens.topBandEnd)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("audio_player_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Collapse audio player",
                            tint = tokens.topBarText
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = tokens.surface,
                        border = BorderStroke(1.dp, tokens.border)
                    ) {
                        Text(
                            text = "OFFLINE AUDIO",
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    IconButton(
                        onClick = onOpenExternal,
                        enabled = state.currentTrack != null,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("audio_open_external")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open in external audio player",
                            tint = tokens.topBarText
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Monolith Card (Disc + Track Metadata + Seek + Controls)
                item(key = "audio_hero_card", contentType = "audio_hero") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = tokens.heroSurface,
                        border = BorderStroke(1.dp, tokens.heroBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            VinylDiscArtwork(
                                angleDegrees = discAngle,
                                isPlaying = shouldSpin,
                                isScrubbing = isScrubbingDisc,
                                scrubEnabled = state.isPrepared && state.durationMs > 0L,
                                progressFraction = currentSliderValue,
                                accentColor = tokens.accent,
                                discColor = tokens.ctaBg,
                                grooveColor = tokens.border,
                                centerColor = tokens.heroSurface,
                                onScrubStart = {
                                    seekFraction = (state.positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                                    isScrubbingDisc = true
                                    isSeeking = true
                                },
                                onScrubDeltaDegrees = { deltaDeg ->
                                    discAngle = (discAngle + deltaDeg + 360f) % 360f
                                    val deltaFrac = computeVinylScrubDeltaFraction(deltaDeg, state.durationMs)
                                    seekFraction = (seekFraction + deltaFrac).coerceIn(0f, 1f)
                                },
                                onScrubEnd = {
                                    val targetMs = (seekFraction * safeDuration).toLong()
                                    isScrubbingDisc = false
                                    isSeeking = false
                                    onSeek(targetMs)
                                },
                                modifier = Modifier
                                    .size(176.dp)
                                    .testTag("audio_vinyl_disc")
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = state.currentTrack?.title ?: "No track selected",
                                style = MaterialTheme.typography.titleLarge,
                                color = tokens.heroTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = state.currentTrack?.artist ?: "Add local audio from Files",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tokens.heroTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            // Tabular numeric pills: Bitrate + Queue Position
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bitrate = state.currentTrack?.bitrateKbps ?: 0
                                MetaMonoChip(
                                    text = if (bitrate > 0) "${bitrate} kbps" else "-- kbps",
                                    bg = tokens.slot,
                                    border = tokens.heroBorder,
                                    textColor = tokens.textPrimary
                                )
                                val queueLabel = if (queueTracks.isEmpty()) {
                                    "0 / 0"
                                } else {
                                    "${(currentTrackIndex + 1).coerceAtLeast(1)} / ${queueTracks.size}"
                                }
                                MetaMonoChip(
                                    text = queueLabel,
                                    bg = tokens.slot,
                                    border = tokens.heroBorder,
                                    textColor = tokens.textPrimary
                                )
                                MetaMonoChip(
                                    text = when {
                                        isScrubbingDisc -> "SCRUB"
                                        shouldSpin -> "PLAYING"
                                        state.isPlaying -> "STATIC"
                                        else -> "PAUSED"
                                    },
                                    bg = if (state.isPlaying || isScrubbingDisc) tokens.accent else tokens.slot,
                                    border = if (state.isPlaying || isScrubbingDisc) tokens.accent else tokens.heroBorder,
                                    textColor = if (state.isPlaying || isScrubbingDisc) tokens.onAccent else tokens.textMuted
                                )
                            }
                            if (state.isPrepared && state.durationMs > 0L) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isScrubbingDisc) "Release to seek" else "Spin disc to seek",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isScrubbingDisc) tokens.accent else tokens.heroTextMuted
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Seek Slider
                            Slider(
                                value = currentSliderValue,
                                onValueChange = { value ->
                                    isSeeking = true
                                    seekFraction = value
                                },
                                onValueChangeFinished = {
                                    val targetMs = (seekFraction * safeDuration).toLong()
                                    isSeeking = false
                                    onSeek(targetMs)
                                },
                                enabled = state.isPrepared,
                                colors = SliderDefaults.colors(
                                    thumbColor = tokens.accent,
                                    activeTrackColor = tokens.accent,
                                    inactiveTrackColor = tokens.heroBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("audio_seek_slider")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatDurationMs(displayPositionMs),
                                    style = KronoMonoNumericStyle,
                                    color = tokens.heroTextMuted
                                )
                                Text(
                                    text = formatDurationMs(state.durationMs),
                                    style = KronoMonoNumericStyle,
                                    color = tokens.heroTextMuted
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Transport Controls Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onToggleShuffle,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (state.shuffleEnabled) tokens.accent else Color.Transparent)
                                        .testTag("audio_shuffle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shuffle,
                                        contentDescription = "Toggle shuffle",
                                        tint = if (state.shuffleEnabled) tokens.onAccent else tokens.heroTextMuted
                                    )
                                }

                                IconButton(
                                    onClick = onPrev,
                                    enabled = queueTracks.isNotEmpty(),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("audio_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipPrevious,
                                        contentDescription = "Previous track",
                                        tint = tokens.heroTextPrimary
                                    )
                                }

                                // High-contrast Pill CTA Play/Pause
                                Button(
                                    onClick = {
                                        if (state.currentTrack == null && queueTracks.isNotEmpty()) {
                                            onPlayTrack(queueTracks.first())
                                        } else {
                                            onTogglePlayPause()
                                        }
                                    },
                                    shape = RoundedCornerShape(28.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.ctaBg,
                                        contentColor = tokens.ctaText
                                    ),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .height(56.dp)
                                        .testTag("audio_play_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (state.isPlaying) "Pause" else "Play"
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (state.isPlaying) "Pause" else "Play",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                IconButton(
                                    onClick = onNext,
                                    enabled = queueTracks.isNotEmpty(),
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("audio_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipNext,
                                        contentDescription = "Next track",
                                        tint = tokens.heroTextPrimary
                                    )
                                }

                                IconButton(
                                    onClick = onCycleRepeat,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (state.repeatMode != AudioRepeatMode.Off) tokens.accent else Color.Transparent)
                                        .testTag("audio_repeat_button")
                                ) {
                                    Icon(
                                        imageVector = if (state.repeatMode == AudioRepeatMode.One) {
                                            Icons.Filled.RepeatOne
                                        } else {
                                            Icons.Filled.Repeat
                                        },
                                        contentDescription = "Repeat mode: ${state.repeatMode.label}",
                                        tint = if (state.repeatMode != AudioRepeatMode.Off) tokens.onAccent else tokens.heroTextMuted
                                    )
                                }
                            }
                        }
                    }
                }

                // Error / Corrupt Audio / Focus Loss Banner
                if (state.errorMessage != null || state.audioFocusLost) {
                    item(key = "audio_error_banner", contentType = "audio_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.destructive),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = tokens.destructive,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = state.errorMessage ?: "Audio focus lost — playback paused",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = tokens.textPrimary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onRetryCurrent,
                                        border = BorderStroke(1.dp, tokens.border),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Retry")
                                    }
                                    OutlinedButton(
                                        onClick = onOpenExternal,
                                        border = BorderStroke(1.dp, tokens.border),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("External")
                                    }
                                    TextButton(
                                        onClick = onOpenDiagnostics,
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Logs", color = tokens.accent)
                                    }
                                }
                            }
                        }
                    }
                }

                // Segmented Tabs: Queue vs Playlists + Primary Add Action
                item(key = "audio_tabs_bar", contentType = "audio_tabs") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.border)
                        ) {
                            Row(modifier = Modifier.padding(4.dp)) {
                                TabSegmentPill(
                                    label = "Queue (${queueTracks.size})",
                                    selected = activeTab == 0,
                                    onClick = { activeTab = 0 },
                                    modifier = Modifier.testTag("audio_tab_queue")
                                )
                                TabSegmentPill(
                                    label = "Playlists (${playlists.size + 1})",
                                    selected = activeTab == 1,
                                    onClick = { activeTab = 1 },
                                    modifier = Modifier.testTag("audio_tab_playlists")
                                )
                            }
                        }

                        if (activeTab == 0) {
                            Button(
                                onClick = { showAddTrackDialog = true },
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.ctaBg,
                                    contentColor = tokens.ctaText
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("audio_add_track_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add", style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            Button(
                                onClick = {
                                    newPlaylistName = ""
                                    showNewPlaylistDialog = true
                                },
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tokens.ctaBg,
                                    contentColor = tokens.ctaText
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("audio_new_playlist_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                if (activeTab == 0) {
                    item(key = "active_playlist_label", contentType = "audio_header") {
                        Text(
                            text = "Showing: $activePlaylistName — long-press handle or use arrows to reorder",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    if (queueTracks.isEmpty()) {
                        item(key = "empty_queue_card", contentType = "audio_empty") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = tokens.surface,
                                border = BorderStroke(1.dp, tokens.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = tokens.textMuted,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = "No queued tracks",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Tap Add to pick indexed audio files from device storage.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textMuted
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = queueTracks,
                            key = { _, item -> "aq_${item.id}" },
                            contentType = { _, _ -> "audio_track" }
                        ) { index, track ->
                            val isActive = state.currentTrack?.id == track.id &&
                                state.currentTrack.filePath == track.filePath
                            ReorderableQueueRow(
                                track = track,
                                index = index,
                                total = queueTracks.size,
                                isActive = isActive,
                                isPlaying = isActive && state.isPlaying,
                                onPlay = { onPlayTrack(track) },
                                onMove = { delta -> onMoveTrack(index, delta) },
                                onRemove = { onRemoveTrack(track) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                } else {
                    // Built-in Active Queue row (cannot be deleted or reordered)
                    item(key = "pl_default_0", contentType = "playlist_row") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selectedPlaylistId == 0L) tokens.slot else tokens.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selectedPlaylistId == 0L) tokens.accent else tokens.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectPlaylist(0L)
                                    activeTab = 0
                                }
                                .testTag("playlist_row_default")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                    contentDescription = null,
                                    tint = if (selectedPlaylistId == 0L) tokens.accent else tokens.textPrimary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Active Queue",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Default playback queue",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textMuted
                                    )
                                }
                            }
                        }
                    }

                    if (playlists.isEmpty()) {
                        item(key = "empty_playlists_card", contentType = "audio_empty") {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = tokens.surface,
                                border = BorderStroke(1.dp, tokens.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No custom playlists yet",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = tokens.textPrimary
                                    )
                                    Text(
                                        text = "Create a playlist to organize offline tracks.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textMuted
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = playlists,
                            key = { _, item -> "pl_${item.id}" },
                            contentType = { _, _ -> "playlist_row" }
                        ) { index, playlist ->
                            val isSelected = selectedPlaylistId == playlist.id
                            ReorderablePlaylistRow(
                                playlist = playlist,
                                index = index,
                                total = playlists.size,
                                isSelected = isSelected,
                                onSelect = {
                                    onSelectPlaylist(playlist.id)
                                    activeTab = 0
                                },
                                onMove = { delta -> onMovePlaylist(index, delta) },
                                onDelete = { onDeletePlaylist(playlist) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddTrackDialog) {
        AlertDialog(
            onDismissRequest = { showAddTrackDialog = false },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text("Add Indexed Audio", style = MaterialTheme.typography.titleLarge) },
            text = {
                if (availableAudioFiles.isEmpty()) {
                    Text(
                        text = "No local audio files are indexed yet. Grant media access and scan storage from Home or Files.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tokens.textMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = availableAudioFiles,
                            key = { _, item -> "pick_audio_${item.id}" },
                            contentType = { _, _ -> "audio_pick" }
                        ) { _, file ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = tokens.slot,
                                border = BorderStroke(1.dp, tokens.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddAudioFile(file)
                                        showAddTrackDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = tokens.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = tokens.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = FileOperations.formatBytes(file.sizeBytes),
                                            style = KronoMonoNumericStyle,
                                            color = tokens.textMuted
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Add track",
                                        tint = tokens.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddTrackDialog = false }) {
                    Text("Close", color = tokens.accent)
                }
            }
        )
    }

    if (showNewPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            containerColor = tokens.surface,
            titleContentColor = tokens.textPrimary,
            textContentColor = tokens.textPrimary,
            title = { Text("New Playlist", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tokens.accent,
                        unfocusedBorderColor = tokens.border,
                        focusedTextColor = tokens.textPrimary,
                        unfocusedTextColor = tokens.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_playlist_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newPlaylistName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreatePlaylist(trimmed)
                            showNewPlaylistDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.ctaBg,
                        contentColor = tokens.ctaText
                    ),
                    modifier = Modifier.testTag("create_playlist_confirm")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) {
                    Text("Cancel", color = tokens.textMuted)
                }
            }
        )
    }
}

@Composable
private fun VinylDiscArtwork(
    angleDegrees: Float,
    isPlaying: Boolean,
    isScrubbing: Boolean,
    scrubEnabled: Boolean,
    progressFraction: Float,
    accentColor: Color,
    discColor: Color,
    grooveColor: Color,
    centerColor: Color,
    onScrubStart: () -> Unit,
    onScrubDeltaDegrees: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnScrubStart by rememberUpdatedState(onScrubStart)
    val latestOnScrubDelta by rememberUpdatedState(onScrubDeltaDegrees)
    val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)

    Box(
        modifier = modifier.pointerInput(scrubEnabled) {
            if (!scrubEnabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val cx = size.width / 2f
                val cy = size.height / 2f
                var prevAngle = Math.toDegrees(
                    atan2((down.position.y - cy).toDouble(), (down.position.x - cx).toDouble())
                ).toFloat()
                var scrubbing = false

                drag(down.id) { change ->
                    val dx = change.position.x - cx
                    val dy = change.position.y - cy
                    // Avoid unstable atan2 angle jumps right at the spindle center
                    if (dx * dx + dy * dy < 144f) return@drag
                    val nextAngle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                    val delta = computeAngleDeltaDegrees(prevAngle, nextAngle)
                    prevAngle = nextAngle
                    if (!scrubbing && abs(delta) >= 0.8f) {
                        scrubbing = true
                        latestOnScrubStart()
                    }
                    if (scrubbing) {
                        change.consume()
                        latestOnScrubDelta(delta)
                    }
                }
                if (scrubbing) {
                    latestOnScrubEnd()
                }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        // Static outer progress track ring (opaque) so seek progress updates live during scrub
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 6f
            val inset = strokeW / 2f
            val ringSize = androidx.compose.ui.geometry.Size(size.width - strokeW, size.height - strokeW)
            drawArc(
                color = grooveColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = ringSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
            if (progressFraction > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * progressFraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = ringSize,
                    style = Stroke(width = if (isScrubbing) strokeW + 2f else strokeW, cap = StrokeCap.Round)
                )
            }
        }

        // Rotating inner vinyl disc
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp)
                .graphicsLayer { rotationZ = angleDegrees }
        ) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer vinyl body (opaque solid)
            drawCircle(color = discColor, radius = radius, center = center)
            drawCircle(
                color = if (isScrubbing) accentColor else grooveColor,
                radius = radius - 2f,
                center = center,
                style = Stroke(width = if (isScrubbing) 3.5f else 2.5f)
            )

            // Concentric solid vinyl grooves (zero blur / zero shaders)
            val grooves = listOf(0.84f, 0.72f, 0.60f, 0.48f)
            grooves.forEach { factor ->
                drawCircle(
                    color = grooveColor,
                    radius = radius * factor,
                    center = center,
                    style = Stroke(width = 1.5f)
                )
            }

            // Directional marker arc so rotation and manual scrub are crisp and obvious
            drawArc(
                color = if (isPlaying || isScrubbing) accentColor else grooveColor,
                startAngle = -35f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 0.72f, center.y - radius * 0.72f),
                size = androidx.compose.ui.geometry.Size(radius * 1.44f, radius * 1.44f),
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )

            // Center label & spindle
            drawCircle(color = accentColor, radius = radius * 0.30f, center = center)
            drawCircle(color = centerColor, radius = radius * 0.09f, center = center)
        }
    }
}

internal fun computeAngleDeltaDegrees(prevAngleDeg: Float, nextAngleDeg: Float): Float {
    var delta = nextAngleDeg - prevAngleDeg
    while (delta > 180f) delta -= 360f
    while (delta < -180f) delta += 360f
    return delta
}

internal fun computeVinylScrubDeltaFraction(deltaDegrees: Float, durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    val msPerRevolution = minOf(30_000f, durationMs.toFloat().coerceAtLeast(10_000f))
    val deltaMs = (deltaDegrees / 360f) * msPerRevolution
    return deltaMs / durationMs.toFloat()
}

@Composable
private fun MetaMonoChip(
    text: String,
    bg: Color,
    border: Color,
    textColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun TabSegmentPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) tokens.ctaBg else Color.Transparent,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) tokens.ctaText else tokens.textMuted
            )
        }
    }
}

@Composable
private fun ReorderableQueueRow(
    track: AudioQueueTrackEntity,
    index: Int,
    total: Int,
    isActive: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    val stepPx = with(LocalDensity.current) { 56.dp.toPx() }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val currentMove by rememberUpdatedState(onMove)
    val currentIndex by rememberUpdatedState(index)
    val currentTotal by rememberUpdatedState(total)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) tokens.slot else tokens.surface,
        border = BorderStroke(1.dp, if (isActive) tokens.accent else tokens.border),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = dragOffsetY }
            .clickable(onClick = onPlay)
            .testTag("queue_track_${track.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Drag handle (long-press vertical drag)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .pointerInput(track.id) {
                        detectDragGesturesAfterLongPress(
                            onDragEnd = { dragOffsetY = 0f },
                            onDragCancel = { dragOffsetY = 0f }
                        ) { change, dragAmount ->
                            change.consume()
                            dragOffsetY += dragAmount.y
                            if (dragOffsetY > stepPx && currentIndex < currentTotal - 1) {
                                currentMove(1)
                                dragOffsetY -= stepPx
                            } else if (dragOffsetY < -stepPx && currentIndex > 0) {
                                currentMove(-1)
                                dragOffsetY += stepPx
                            }
                        }
                    }
            ) {
                Icon(
                    imageVector = Icons.Filled.DragIndicator,
                    contentDescription = "Drag to reorder track",
                    tint = tokens.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = if (isActive) tokens.accent else tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = formatDurationMs(track.durationMs),
                        style = KronoMonoNumericStyle,
                        color = tokens.textMuted
                    )
                    if (isPlaying) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.accent
                        )
                    }
                }
            }

            IconButton(
                onClick = { onMove(-1) },
                enabled = index > 0,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowUpward,
                    contentDescription = "Move track up",
                    tint = if (index > 0) tokens.textPrimary else tokens.border,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = { onMove(1) },
                enabled = index < total - 1,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowDownward,
                    contentDescription = "Move track down",
                    tint = if (index < total - 1) tokens.textPrimary else tokens.border,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("remove_track_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Remove track from queue",
                    tint = tokens.destructive,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ReorderablePlaylistRow(
    playlist: AudioPlaylistEntity,
    index: Int,
    total: Int,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onMove: (Int) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    val stepPx = with(LocalDensity.current) { 56.dp.toPx() }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val currentMove by rememberUpdatedState(onMove)
    val currentIndex by rememberUpdatedState(index)
    val currentTotal by rememberUpdatedState(total)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) tokens.slot else tokens.surface,
        border = BorderStroke(1.dp, if (isSelected) tokens.accent else tokens.border),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationY = dragOffsetY }
            .clickable(onClick = onSelect)
            .testTag("playlist_row_${playlist.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .pointerInput(playlist.id) {
                        detectDragGesturesAfterLongPress(
                            onDragEnd = { dragOffsetY = 0f },
                            onDragCancel = { dragOffsetY = 0f }
                        ) { change, dragAmount ->
                            change.consume()
                            dragOffsetY += dragAmount.y
                            if (dragOffsetY > stepPx && currentIndex < currentTotal - 1) {
                                currentMove(1)
                                dragOffsetY -= stepPx
                            } else if (dragOffsetY < -stepPx && currentIndex > 0) {
                                currentMove(-1)
                                dragOffsetY += stepPx
                            }
                        }
                    }
            ) {
                Icon(
                    imageVector = Icons.Filled.DragIndicator,
                    contentDescription = "Drag to reorder playlist",
                    tint = tokens.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isSelected) tokens.accent else tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isSelected) "Active playlist" else "Tap to open",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted
                )
            }

            IconButton(
                onClick = { onMove(-1) },
                enabled = index > 0,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowUpward,
                    contentDescription = "Move playlist up",
                    tint = if (index > 0) tokens.textPrimary else tokens.border,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = { onMove(1) },
                enabled = index < total - 1,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowDownward,
                    contentDescription = "Move playlist down",
                    tint = if (index < total - 1) tokens.textPrimary else tokens.border,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_playlist_${playlist.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete playlist",
                    tint = tokens.destructive,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}
