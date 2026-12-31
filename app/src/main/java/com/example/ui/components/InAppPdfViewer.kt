package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.process.FileOperations
import com.example.ui.theme.KronoMonoNumericStyle
import com.example.ui.theme.kronoTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Native Android PdfRenderer viewer — renders strictly ONE page at a time on Dispatchers.IO
 * with bounded bitmap resolution and explicit recycling so heap memory stays flat.
 */
@Composable
fun InAppPdfViewer(
    item: FileIndexEntity,
    onDismiss: () -> Unit,
    onShare: (FileIndexEntity) -> Unit,
    onTrash: (FileIndexEntity) -> Unit,
    onOpenExternal: (FileIndexEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tokens = kronoTokens
    val renderMutex = remember { Mutex() }

    var pfd by remember(item.path, item.uriString) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember(item.path, item.uriString) { mutableStateOf<PdfRenderer?>(null) }
    var pageCount by remember(item.path, item.uriString) { mutableIntStateOf(0) }
    var currentPage by remember(item.path, item.uriString) { mutableIntStateOf(0) }
    var pageBitmap by remember(item.path, item.uriString) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(item.path, item.uriString) { mutableStateOf(true) }
    var errorMessage by remember(item.path, item.uriString) { mutableStateOf<String?>(null) }

    var menuExpanded by remember { mutableStateOf(false) }
    var scale by remember(currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(currentPage) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    BackHandler(onBack = onDismiss)

    // Open PdfRenderer once on Dispatchers.IO
    LaunchedEffect(item.path, item.uriString) {
        isLoading = true
        errorMessage = null
        val opened = withContext(Dispatchers.IO) {
            openPdfRenderer(context, item.path, item.uriString)
        }
        opened.onSuccess { (descriptor, pdfRenderer) ->
            pfd = descriptor
            renderer = pdfRenderer
            pageCount = pdfRenderer.pageCount
            if (pdfRenderer.pageCount <= 0) {
                errorMessage = "PDF contains no pages."
                isLoading = false
            }
        }.onFailure { err ->
            errorMessage = err.message ?: "Unable to open PDF."
            isLoading = false
        }
    }

    // Stream exactly ONE page at a time whenever currentPage changes
    LaunchedEffect(renderer, currentPage) {
        val activeRenderer = renderer ?: return@LaunchedEffect
        if (activeRenderer.pageCount <= 0) return@LaunchedEffect
        val safePage = currentPage.coerceIn(0, activeRenderer.pageCount - 1)
        isLoading = true
        val newBitmap = withContext(Dispatchers.IO) {
            renderMutex.withLock {
                renderSinglePdfPage(activeRenderer, safePage, maxDimPx = 1600)
            }
        }
        if (newBitmap != null) {
            val previous = pageBitmap
            pageBitmap = newBitmap
            if (previous != null && previous != newBitmap && !previous.isRecycled) {
                previous.recycle()
            }
            errorMessage = null
        } else {
            errorMessage = "Unable to render page ${safePage + 1}."
        }
        isLoading = false
    }

    // Always recycle bitmap and close PdfRenderer + ParcelFileDescriptor cleanly without racing render
    DisposableEffect(item.path, item.uriString) {
        onDispose {
            val bmp = pageBitmap
            pageBitmap = null
            val r = renderer
            val d = pfd
            renderer = null
            pfd = null
            CoroutineScope(Dispatchers.IO).launch {
                renderMutex.withLock {
                    if (bmp != null && !bmp.isRecycled) bmp.recycle()
                    runCatching { r?.close() }
                    runCatching { d?.close() }
                }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("in_app_pdf_viewer"),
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
                            .testTag("pdf_viewer_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close PDF viewer",
                            tint = tokens.textPrimary
                        )
                    }

                    Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(
                            text = item.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (pageCount > 0) {
                                "${currentPage + 1} / $pageCount • ${FileOperations.formatBytes(item.sizeBytes)}"
                            } else {
                                FileOperations.formatBytes(item.sizeBytes)
                            },
                            style = KronoMonoNumericStyle,
                            color = tokens.textMuted,
                            modifier = Modifier.testTag("pdf_viewer_page_counter")
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pdf_viewer_menu")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More PDF options",
                                tint = tokens.textPrimary
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = tokens.surface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Share", color = tokens.textPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Share, null, tint = tokens.accent) },
                                onClick = {
                                    menuExpanded = false
                                    onShare(item)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Open Externally", color = tokens.textPrimary) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = tokens.accent) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenExternal(item)
                                },
                                modifier = Modifier.testTag("pdf_viewer_open_external")
                            )
                            DropdownMenuItem(
                                text = { Text("Move to Trash", color = tokens.destructive) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = tokens.destructive) },
                                onClick = {
                                    menuExpanded = false
                                    onTrash(item)
                                }
                            )
                        }
                    }
                }
            }

            // Center zoomable PDF page viewport
            var swipeAccum by remember(currentPage) { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(tokens.bg)
                    .onSizeChanged { containerSize = it }
                    .pointerInput(currentPage, pageCount) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2f
                                }
                            }
                        )
                    }
                    .pointerInput(currentPage, pageCount) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            val maxX = ((containerSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                            val maxY = ((containerSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                            offset = if (newScale > 1.02f) {
                                Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                )
                            } else Offset.Zero
                            scale = newScale
                        }
                    }
                    .pointerInput(currentPage, pageCount, scale) {
                        if (scale > 1.05f || pageCount <= 1) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = { swipeAccum = 0f },
                            onDragEnd = {
                                if (swipeAccum < -90f && currentPage < pageCount - 1) {
                                    currentPage++
                                } else if (swipeAccum > 90f && currentPage > 0) {
                                    currentPage--
                                }
                                swipeAccum = 0f
                            },
                            onDragCancel = { swipeAccum = 0f }
                        ) { _, dragAmount ->
                            swipeAccum += dragAmount
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val bmp = pageBitmap
                when {
                    errorMessage != null && bmp == null -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = tokens.surface,
                            border = BorderStroke(1.dp, tokens.border),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    tint = tokens.destructive,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Cannot preview PDF",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.textPrimary
                                )
                                Text(
                                    text = errorMessage ?: "File may be password-protected or corrupted.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.textMuted
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = { onOpenExternal(item) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = tokens.ctaBg,
                                        contentColor = tokens.ctaText
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Open Externally")
                                }
                            }
                        }
                    }
                    bmp != null && !bmp.isRecycled -> {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = androidx.compose.ui.graphics.Color.White,
                            border = BorderStroke(1.dp, tokens.border),
                            modifier = Modifier
                                .padding(12.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF page ${currentPage + 1} of $pageCount",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = tokens.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    else -> {
                        CircularProgressIndicator(
                            color = tokens.accent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }

            // Bottom opaque page navigation bar
            Surface(
                color = tokens.surface,
                border = BorderStroke(1.dp, tokens.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { if (currentPage > 0) currentPage-- },
                        enabled = currentPage > 0 && pageCount > 0,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pdf_viewer_prev_page")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.NavigateBefore,
                            contentDescription = "Previous PDF page",
                            tint = if (currentPage > 0) tokens.textPrimary else tokens.border
                        )
                    }

                    if (pageCount > 1) {
                        Slider(
                            value = currentPage.toFloat(),
                            onValueChange = { value ->
                                val idx = value.roundToInt().coerceIn(0, pageCount - 1)
                                if (idx != currentPage) currentPage = idx
                            },
                            valueRange = 0f..(pageCount - 1).toFloat(),
                            colors = SliderDefaults.colors(
                                thumbColor = tokens.accent,
                                activeTrackColor = tokens.accent,
                                inactiveTrackColor = tokens.border
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pdf_viewer_page_slider")
                        )
                    } else {
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (pageCount == 1) "Page 1 of 1" else "Loading PDF…",
                                style = KronoMonoNumericStyle,
                                color = tokens.textMuted
                            )
                        }
                    }

                    IconButton(
                        onClick = { if (currentPage < pageCount - 1) currentPage++ },
                        enabled = pageCount > 0 && currentPage < pageCount - 1,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pdf_viewer_next_page")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
                            contentDescription = "Next PDF page",
                            tint = if (currentPage < pageCount - 1) tokens.textPrimary else tokens.border
                        )
                    }
                }
            }
        }
    }
}

private fun openPdfRenderer(
    context: Context,
    path: String,
    uriString: String
): Result<Pair<ParcelFileDescriptor, PdfRenderer>> {
    return runCatching {
        val file = File(path)
        val descriptor = if (file.exists() && file.canRead()) {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        } else if (uriString.isNotBlank()) {
            context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
                ?: throw IllegalStateException("Cannot open PDF file descriptor.")
        } else {
            throw IllegalStateException("PDF file is unavailable.")
        }
        try {
            val renderer = PdfRenderer(descriptor)
            descriptor to renderer
        } catch (t: Throwable) {
            runCatching { descriptor.close() }
            throw IllegalStateException(
                if (t is SecurityException) "Password-protected PDF cannot be opened inline."
                else (t.message ?: "Invalid or corrupted PDF file."),
                t
            )
        }
    }
}

private fun renderSinglePdfPage(
    renderer: PdfRenderer,
    pageIndex: Int,
    maxDimPx: Int
): Bitmap? {
    return try {
        renderer.openPage(pageIndex).use { page ->
            val srcW = page.width.coerceAtLeast(1)
            val srcH = page.height.coerceAtLeast(1)
            val targetScale = min(maxDimPx.toFloat() / srcW, maxDimPx.toFloat() / srcH).coerceIn(0.5f, 3f)
            val outW = (srcW * targetScale).toInt().coerceAtLeast(1)
            val outH = (srcH * targetScale).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    } catch (_: Throwable) {
        null
    }
}
