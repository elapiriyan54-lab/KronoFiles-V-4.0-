package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.db.FileIndexEntity
import com.example.model.ImageViewerState
import com.example.process.FileOperations
import com.example.process.ThumbnailLoader
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun InAppImageViewer(
    state: ImageViewerState,
    onDismiss: () -> Unit,
    onShare: (FileIndexEntity) -> Unit,
    onTrash: (FileIndexEntity) -> Unit,
    onDetails: (FileIndexEntity) -> Unit,
    onOpenExternal: (FileIndexEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = kronoTokens
    val items = state.items
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val safeInitial = state.currentIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(
        initialPage = safeInitial,
        pageCount = { items.size }
    )
    var menuExpanded by remember { mutableStateOf(false) }
    var currentZoom by remember { mutableFloatStateOf(1f) }
    val activeItem = items[pagerState.currentPage.coerceIn(0, items.lastIndex)]

    LaunchedEffect(pagerState.currentPage) {
        currentZoom = 1f
    }

    BackHandler(onBack = onDismiss)

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("in_app_image_viewer"),
        color = tokens.bg
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top opaque bar
            Surface(
                color = tokens.surface,
                border = BorderStroke(1.dp, tokens.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("image_viewer_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close image viewer",
                            tint = tokens.textPrimary
                        )
                    }

                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = activeItem.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${pagerState.currentPage + 1} / ${items.size}",
                            style = KronoMonoNumericStyle,
                            color = tokens.textMuted
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("image_viewer_menu")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More image options",
                                tint = tokens.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = tokens.surface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Details", color = tokens.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Info, null, tint = tokens.accent) },
                                onClick = {
                                    menuExpanded = false
                                    onDetails(activeItem)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Open Externally", color = tokens.textPrimary) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = tokens.accent) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenExternal(activeItem)
                                },
                                modifier = Modifier.testTag("image_viewer_open_external")
                            )
                        }
                    }
                }
            }

            // Center swipeable & zoomable image pager
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = currentZoom <= 1.05f,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(tokens.bg)
            ) { page ->
                val item = items[page]
                ZoomableImagePage(
                    item = item,
                    isActivePage = page == pagerState.currentPage,
                    onZoomChange = { zoom ->
                        if (page == pagerState.currentPage) currentZoom = zoom
                    }
                )
            }

            // Bottom opaque info & action bar
            Surface(
                color = tokens.surface,
                border = BorderStroke(1.dp, tokens.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val infoParts = buildList {
                        if (activeItem.widthPx > 0 && activeItem.heightPx > 0) {
                            add("${activeItem.widthPx}×${activeItem.heightPx}")
                        }
                        add(FileOperations.formatBytes(activeItem.sizeBytes))
                        if (activeItem.extension.isNotBlank()) {
                            add(activeItem.extension.uppercase(Locale.US))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.slot,
                        border = BorderStroke(1.dp, tokens.border),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("image_viewer_info_badge")
                    ) {
                        Text(
                            text = infoParts.joinToString(" • "),
                            style = KronoMonoNumericStyle,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    IconButton(
                        onClick = { onShare(activeItem) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("image_viewer_share")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share image",
                            tint = tokens.accent
                        )
                    }

                    IconButton(
                        onClick = { onTrash(activeItem) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("image_viewer_trash")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Move image to Trash",
                            tint = tokens.destructive
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImagePage(
    item: FileIndexEntity,
    isActivePage: Boolean,
    onZoomChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val tokens = kronoTokens
    var bitmap by remember(item.path, item.uriString) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(item.path, item.uriString) { mutableStateOf(false) }
    var scale by remember(item.path) { mutableFloatStateOf(1f) }
    var offset by remember(item.path) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    LaunchedEffect(item.path, item.uriString) {
        failed = false
        val decoded = withContext(Dispatchers.IO) {
            decodeViewerBitmap(context, item.path, item.uriString, maxDimPx = 1920)
        }
        bitmap = decoded
        failed = decoded == null
    }

    DisposableEffect(bitmap) {
        val current = bitmap
        onDispose {
            if (current != null && !current.isRecycled) {
                current.recycle()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.path) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                        onZoomChange(scale)
                    }
                )
            }
            .pointerInput(item.path) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    val maxX = ((containerSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                    val maxY = ((containerSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                    val nextOffset = if (newScale > 1.02f) {
                        Offset(
                            x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                            y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                        )
                    } else {
                        Offset.Zero
                    }
                    scale = newScale
                    offset = nextOffset
                    onZoomChange(newScale)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        when {
            loaded != null && !loaded.isRecycled -> {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = item.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }
            failed -> {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = tokens.surface,
                    border = BorderStroke(1.dp, tokens.border),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BrokenImage,
                            contentDescription = null,
                            tint = tokens.textMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Unable to decode image",
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "File may be moved, corrupt, or restricted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textMuted
                        )
                    }
                }
            }
            else -> {
                CircularProgressIndicator(color = tokens.accent, modifier = Modifier.size(32.dp))
            }
        }
    }
}

private fun decodeViewerBitmap(
    context: Context,
    path: String,
    uriString: String,
    maxDimPx: Int
): Bitmap? {
    return try {
        val file = File(path)
        val rawBitmap: Bitmap?
        val orientation: Int

        if (file.exists() && file.canRead()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = ThumbnailLoader.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx, maxDimPx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            rawBitmap = BitmapFactory.decodeFile(path, opts)
            orientation = runCatching {
                ExifInterface(path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } else if (uriString.isNotBlank()) {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sample = ThumbnailLoader.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx, maxDimPx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            rawBitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
            orientation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } else ExifInterface.ORIENTATION_NORMAL
        } else {
            return null
        }

        if (rawBitmap == null) return null
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return rawBitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
        if (rotated != rawBitmap) rawBitmap.recycle()
        rotated
    } catch (_: Throwable) {
        null
    }
}
