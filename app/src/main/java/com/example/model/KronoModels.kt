package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.vector.ImageVector

enum class KronoRoute(val routeKey: String, val label: String) {
    Home("home", "Home"),
    Files("files", "Files"),
    Search("search", "Search"),
    Trash("trash", "Trash"),
    DocStudio("docstudio", "DocStudio"),
    Calendar("calendar", "Calendar"),
    Drive("drive", "Drive"),
    Diagnostics("diagnostics", "Diagnostics"),
    About("about", "About");

    fun icon(): ImageVector = when (this) {
        Home -> Icons.Rounded.Home
        Files -> Icons.Rounded.Folder
        Search -> Icons.Rounded.Search
        Trash -> Icons.Rounded.DeleteOutline
        DocStudio -> Icons.Rounded.Description
        Calendar -> Icons.Rounded.CalendarMonth
        Drive -> Icons.Rounded.CloudUpload
        Diagnostics -> Icons.Rounded.MonitorHeart
        About -> Icons.Rounded.Info
    }

    val isDockRoute: Boolean
        get() = this == Home || this == Files || this == Search || this == Trash
}

/**
 * 6 slots arranged 360° around center Close '×' button.
 * Explicitly excludes Home and Files per specification.
 */
enum class RadialSlot(val route: KronoRoute, val label: String) {
    DocStudio(KronoRoute.DocStudio, "DocStudio"),
    Calendar(KronoRoute.Calendar, "Calendar"),
    Drive(KronoRoute.Drive, "Drive"),
    Trash(KronoRoute.Trash, "Trash"),
    Diagnostics(KronoRoute.Diagnostics, "Diagnostics"),
    About(KronoRoute.About, "About")
}

enum class ExecutionMode(val label: String) {
    Idle("Idle"),
    Scrolling("Scrolling"),
    Indexing("Indexing"),
    ExportingPdf("Exporting PDF"),
    Syncing("Syncing"),
    PlayingMedia("Playing Media");

    val shouldThrottleThumbnails: Boolean
        get() = this == Scrolling || this == ExportingPdf || this == PlayingMedia
}

enum class FileCategory(val label: String) {
    All("All"),
    Images("Images"),
    Documents("Documents"),
    Pdfs("PDFs"),
    Videos("Videos"),
    Audio("Audio"),
    Downloads("Downloads"),
    Archives("Archives"),
    Folders("Folders"),
    SdOtg("SD/OTG")
}

enum class SortMode(val label: String) {
    DateDesc("Date"),
    NameAsc("Name"),
    SizeDesc("Size"),
    TypeAsc("Type"),
    Relevance("Relevance")
}

enum class SearchQuickFilter(val label: String) {
    None("Any"),
    Today("Today"),
    ThisWeek("This Week"),
    Over10Mb("> 10 MB")
}

enum class ExportFormat(val ext: String, val mimeType: String, val label: String) {
    Pdf("pdf", "application/pdf", "PDF"),
    Txt("txt", "text/plain", "TXT"),
    Csv("csv", "text/csv", "CSV"),
    Json("json", "application/json", "JSON"),
    Md("md", "text/markdown", "MD")
}

enum class PdfPageSize(val label: String, val widthPt: Int, val heightPt: Int) {
    A4("A4", 595, 842),
    Letter("Letter", 612, 792),
    FitImage("Fit Image", 0, 0)
}

enum class PdfQuality(val label: String, val maxDimPx: Int, val jpegQuality: Int) {
    Balanced("Balanced", 1600, 82),
    Compact("Compact", 1100, 68),
    Archival("Archival", 2200, 92)
}

data class PermissionStatus(
    val hasMediaImages: Boolean = false,
    val hasMediaVideo: Boolean = false,
    val hasMediaAudio: Boolean = false,
    val hasLegacyStorage: Boolean = false,
    val hasAllFilesAccess: Boolean = false,
    val hasNotifications: Boolean = false,
    val checkedOnce: Boolean = false
) {
    val hasAnyReadAccess: Boolean
        get() = hasAllFilesAccess || hasMediaImages || hasMediaVideo || hasMediaAudio || hasLegacyStorage

    val statusLabel: String
        get() = when {
            hasAllFilesAccess -> "Full Access"
            hasAnyReadAccess -> "Scoped Media"
            else -> "Access Needed"
        }
}

data class StorageStats(
    val totalIndexed: Int = 0,
    val imageCount: Int = 0,
    val documentCount: Int = 0,
    val pdfCount: Int = 0,
    val videoCount: Int = 0,
    val audioCount: Int = 0,
    val downloadCount: Int = 0,
    val folderCount: Int = 0,
    val totalBytes: Long = 0L,
    val trashCount: Int = 0,
    val trashBytes: Long = 0L,
    val exportCount: Int = 0,
    val syncCount: Int = 0,
    val deviceFreeBytes: Long = 0L,
    val deviceTotalBytes: Long = 0L
)

data class PdfProgressState(
    val isRunning: Boolean = false,
    val currentIndex: Int = 0,
    val totalCount: Int = 0,
    val currentFileName: String = "",
    val outputPath: String = "",
    val errorMessage: String? = null
)

data class ConflictState(
    val trashId: Long,
    val displayName: String,
    val targetPath: String
)

data class MediaPlayerState(
    val fileId: Long = 0L,
    val title: String = "",
    val path: String = "",
    val uriString: String = "",
    val mimeType: String = "",
    val isVideo: Boolean = false,
    val playlistPaths: List<String> = emptyList(),
    val currentIndex: Int = 0
)

data class ImageViewerState(
    val items: List<com.example.data.db.FileIndexEntity> = emptyList(),
    val currentIndex: Int = 0
)

data class PdfViewerState(
    val item: com.example.data.db.FileIndexEntity
)

data class StorageRoot(
    val label: String,
    val path: String,
    val isRemovable: Boolean
)
