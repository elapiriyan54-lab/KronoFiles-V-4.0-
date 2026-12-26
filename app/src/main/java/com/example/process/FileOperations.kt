package com.example.process

import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.model.StorageRoot
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FileOperations {

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt()
            .coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "${bytes} B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatDate(epochMs: Long): String {
        if (epochMs <= 0L) return "—"
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun formatShortDate(epochMs: Long): String {
        if (epochMs <= 0L) return "—"
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        return fmt.format(Date(epochMs))
    }

    fun getFreeSpaceBytes(path: String? = null): Long {
        return try {
            val target = path?.let { File(it) }?.takeIf { it.exists() }
                ?: Environment.getExternalStorageDirectory()
            val stat = StatFs(target.absolutePath)
            stat.availableBytes
        } catch (_: Throwable) {
            0L
        }
    }

    fun getTotalSpaceBytes(path: String? = null): Long {
        return try {
            val target = path?.let { File(it) }?.takeIf { it.exists() }
                ?: Environment.getExternalStorageDirectory()
            val stat = StatFs(target.absolutePath)
            stat.totalBytes
        } catch (_: Throwable) {
            0L
        }
    }

    fun hasLowStorageGuard(minRequiredBytes: Long = 10L * 1024L * 1024L): Boolean {
        val free = getFreeSpaceBytes()
        return free in 1L until minRequiredBytes
    }

    fun getExportDirectory(): File {
        val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val dir = File(docs, "KronoFiles")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getTrashDirectory(context: Context): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, ".krono_trash")
        if (!dir.exists()) dir.mkdirs()
        // Keep Android media scanners out of app-managed trash
        val noMedia = File(dir, ".nomedia")
        if (!noMedia.exists()) {
            try { noMedia.createNewFile() } catch (_: Throwable) {}
        }
        return dir
    }

    fun resolveDuplicateSafeFile(directory: File, desiredName: String): File {
        val sanitized = desiredName.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifEmpty { "krono_export" }
        var candidate = File(directory, sanitized)
        if (!candidate.exists()) return candidate

        val dotIdx = sanitized.lastIndexOf('.')
        val base = if (dotIdx > 0) sanitized.substring(0, dotIdx) else sanitized
        val ext = if (dotIdx > 0) sanitized.substring(dotIdx) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(directory, "${base}_($index)$ext")
            index++
        }
        return candidate
    }

    fun scanFile(context: Context, file: File) {
        try {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(file.absolutePath),
                null
            ) { scannedPath, _ ->
                RuntimeGuard.log("MediaScan", "Scanned: ${File(scannedPath).name}")
            }
        } catch (t: Throwable) {
            RuntimeGuard.log("MediaScan", "Scan failed: ${t.message}")
        }
    }

    fun discoverStorageRoots(context: Context): List<StorageRoot> {
        val roots = mutableListOf<StorageRoot>()
        val internal = Environment.getExternalStorageDirectory()
        if (internal != null && internal.exists()) {
            roots.add(StorageRoot("Internal Storage", internal.absolutePath, isRemovable = false))
        }
        val externalAppDirs = context.getExternalFilesDirs(null)
        externalAppDirs.forEachIndexed { idx, dir ->
            if (idx > 0 && dir != null) {
                val rootPath = dir.absolutePath.substringBefore("/Android/")
                val rootFile = File(rootPath)
                if (rootFile.exists() && roots.none { it.path == rootFile.absolutePath }) {
                    val isRemovable = try {
                        Environment.isExternalStorageRemovable(dir)
                    } catch (_: Throwable) {
                        true
                    }
                    if (isRemovable) {
                        roots.add(StorageRoot("SD / OTG (${rootFile.name})", rootFile.absolutePath, isRemovable = true))
                    }
                }
            }
        }
        return roots
    }

    fun shareFile(context: Context, path: String, uriString: String, mimeType: String): Boolean {
        return try {
            val uri = resolveShareUri(context, path, uriString) ?: return false
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share via")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (t: Throwable) {
            RuntimeGuard.log("Share", "Failed: ${t.message}")
            false
        }
    }

    fun shareMultiple(context: Context, paths: List<Pair<String, String>>): Boolean {
        return try {
            val uris = ArrayList<Uri>()
            paths.forEach { (path, uriString) ->
                resolveShareUri(context, path, uriString)?.let { uris.add(it) }
            }
            if (uris.isEmpty()) return false
            val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${uris.size} items")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (t: Throwable) {
            RuntimeGuard.log("Share", "Multi-share failed: ${t.message}")
            false
        }
    }

    fun openExternal(context: Context, path: String, uriString: String, mimeType: String): Boolean {
        return try {
            val uri = resolveShareUri(context, path, uriString) ?: return false
            val resolvedMime = mimeType.ifBlank {
                val ext = File(path).extension.lowercase(Locale.US)
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolvedMime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Open with")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            true
        } catch (t: Throwable) {
            RuntimeGuard.log("OpenWith", "Failed: ${t.message}")
            false
        }
    }

    private fun resolveShareUri(context: Context, path: String, uriString: String): Uri? {
        val file = File(path)
        if (file.exists()) {
            val fpUri = runCatching {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }.getOrNull()
            if (fpUri != null) return fpUri
        }
        return uriString.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    /**
     * Attempts deleting a file directly or via ContentResolver.
     * Returns null on success, IntentSender if RecoverableSecurityException requires user consent,
     * or throws/returns error string.
     */
    fun deleteWithRecovery(
        context: Context,
        path: String,
        uriString: String
    ): DeleteResult {
        val file = File(path)
        if (file.exists()) {
            if (file.isDirectory) {
                val deleted = file.deleteRecursively()
                return if (deleted) DeleteResult.Success else DeleteResult.Error("Cannot remove folder")
            } else if (file.delete()) {
                scanFile(context, file)
                return DeleteResult.Success
            }
        }
        if (uriString.isNotBlank()) {
            return try {
                val rows = context.contentResolver.delete(Uri.parse(uriString), null, null)
                if (rows > 0 || !file.exists()) DeleteResult.Success
                else DeleteResult.Error("Storage denied deletion")
            } catch (sec: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
                    DeleteResult.NeedsConsent(sec.userAction.actionIntent.intentSender)
                } else {
                    DeleteResult.Error(sec.message ?: "Permission denied")
                }
            } catch (t: Throwable) {
                DeleteResult.Error(t.message ?: "Delete failed")
            }
        }
        if (!file.exists() && uriString.isBlank()) {
            return DeleteResult.Success
        }
        return DeleteResult.Error("File unavailable or permission denied")
    }

    sealed class DeleteResult {
        data object Success : DeleteResult()
        data class NeedsConsent(val intentSender: IntentSender) : DeleteResult()
        data class Error(val message: String) : DeleteResult()
    }

    fun detectCategory(mimeType: String, extension: String, isDirectory: Boolean): String {
        if (isDirectory) return "Folders"
        val ext = extension.lowercase(Locale.US)
        val mime = mimeType.lowercase(Locale.US)
        return when {
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif") -> "Images"
            mime.startsWith("video/") || ext in setOf("mp4", "mkv", "avi", "mov", "webm", "3gp") -> "Videos"
            mime.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "flac", "ogg", "aac", "opus") -> "Audio"
            mime == "application/pdf" || ext == "pdf" -> "PDFs"
            ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz") -> "Archives"
            mime.startsWith("text/") || ext in setOf(
                "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "json", "xml",
                "kt", "java", "py", "js", "ts", "html", "css", "sql", "rtf", "odt"
            ) -> "Documents"
            else -> "Documents"
        }
    }
}
