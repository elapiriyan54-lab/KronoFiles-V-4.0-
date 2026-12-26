package com.example.data.repo

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.example.data.db.ExportJobDao
import com.example.data.db.ExportJobEntity
import com.example.data.db.FileIndexDao
import com.example.data.db.FileIndexEntity
import com.example.data.db.TrashDao
import com.example.data.db.TrashEntryEntity
import com.example.model.ExecutionMode
import com.example.model.FileCategory
import com.example.model.PermissionStatus
import com.example.model.SortMode
import com.example.model.StorageStats
import com.example.process.FileOperations
import com.example.process.RuntimeGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class KronoRepository(
    private val context: Context,
    private val fileDao: FileIndexDao,
    private val trashDao: TrashDao,
    private val exportDao: ExportJobDao
) {
    val recentFilesFlow: Flow<List<FileIndexEntity>> = fileDao.observeRecentFiles(30)
    val trashFlow: Flow<List<TrashEntryEntity>> = trashDao.observeTrash()
    val exportJobsFlow: Flow<List<ExportJobEntity>> = exportDao.observeJobs()

    fun observeStats(syncCountFlow: Flow<Int>): Flow<StorageStats> {
        val coreCounts = combine(
            fileDao.observeTotalCount(),
            fileDao.observeCountByCategory("Images"),
            fileDao.observeCountByCategory("Documents"),
            fileDao.observeCountByCategory("PDFs"),
            fileDao.observeCountByCategory("Videos")
        ) { total, imgs, docs, pdfs, vids ->
            listOf(total, imgs, docs, pdfs, vids)
        }
        val extraCounts = combine(
            fileDao.observeCountByCategory("Audio"),
            fileDao.observeDownloadsCount(),
            fileDao.observeTotalBytes(),
            trashDao.observeCount(),
            trashDao.observeTotalBytes()
        ) { audio, downloads, bytes, trashCnt, trashBytes ->
            Triple(Pair(audio, downloads), bytes, Pair(trashCnt, trashBytes))
        }
        return combine(coreCounts, extraCounts, exportDao.observeCount(), syncCountFlow) { core, extra, exports, syncs ->
            StorageStats(
                totalIndexed = core[0],
                imageCount = core[1],
                documentCount = core[2],
                pdfCount = core[3],
                videoCount = core[4],
                audioCount = extra.first.first,
                downloadCount = extra.first.second,
                totalBytes = extra.second,
                trashCount = extra.third.first,
                trashBytes = extra.third.second,
                exportCount = exports,
                syncCount = syncs,
                deviceFreeBytes = FileOperations.getFreeSpaceBytes(),
                deviceTotalBytes = FileOperations.getTotalSpaceBytes()
            )
        }
    }

    /**
     * Explicit user-triggered or post-permission MediaStore + folder discovery.
     * Never called on cold launch before permission is granted.
     * Excludes .nomedia directories and Trash items.
     */
    suspend fun indexDeviceFiles(permission: PermissionStatus): Int = withContext(Dispatchers.IO) {
        if (!permission.hasAnyReadAccess) return@withContext 0
        RuntimeGuard.enterMode(ExecutionMode.Indexing)
        val discovered = LinkedHashMap<String, FileIndexEntity>()

        try {
            // 1. MediaStore query (Images, Video, Audio, Files)
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Files.getContentUri("external")
            }

            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.DISPLAY_NAME,
                MediaStore.Files.FileColumns.DATA,
                MediaStore.Files.FileColumns.SIZE,
                MediaStore.Files.FileColumns.MIME_TYPE,
                MediaStore.Files.FileColumns.DATE_MODIFIED,
                MediaStore.MediaColumns.WIDTH,
                MediaStore.MediaColumns.HEIGHT,
                MediaStore.MediaColumns.DURATION
            )

            val excludedFolders = HashSet<String>()
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val wCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                val hCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                val durCol = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)

                var count = 0
                while (cursor.moveToNext() && count < 1500) {
                    val path = cursor.getString(dataCol) ?: continue
                    if (path.contains("/.krono_trash") || path.contains("/.trash") || path.contains("/.Trash")) continue
                    val file = File(path)
                    if (file.name.startsWith(".")) continue
                    val parent = file.parent ?: continue
                    if (parent in excludedFolders) continue
                    if (File(parent, ".nomedia").exists()) {
                        excludedFolders.add(parent)
                        continue
                    }

                    val name = cursor.getString(nameCol) ?: file.name
                    val mime = cursor.getString(mimeCol).orEmpty()
                    val ext = file.extension.lowercase(Locale.US)
                    val isDir = file.isDirectory
                    val category = FileOperations.detectCategory(mime, ext, isDir)
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id).toString()
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val modMs = cursor.getLong(dateCol) * 1000L
                    val w = if (wCol >= 0) cursor.getInt(wCol) else 0
                    val h = if (hCol >= 0) cursor.getInt(hCol) else 0
                    val dur = if (durCol >= 0) cursor.getLong(durCol) else 0L

                    discovered[path] = FileIndexEntity(
                        path = path,
                        uriString = uri,
                        displayName = name,
                        extension = ext,
                        mimeType = mime.ifBlank { "*/*" },
                        category = category,
                        sizeBytes = size,
                        modifiedEpochMs = if (modMs > 0) modMs else file.lastModified(),
                        parentFolder = parent,
                        widthPx = w,
                        heightPx = h,
                        durationMs = dur,
                        isDirectory = isDir,
                        isRemovable = isRemovablePath(path)
                    )
                    count++
                }
            }

            // 2. Direct top-level Documents/KronoFiles and root folders if full files access is granted
            if (permission.hasAllFilesAccess) {
                val roots = FileOperations.discoverStorageRoots(context)
                roots.forEach { root ->
                    val rootDir = File(root.path)
                    val commonDirs = listOf(
                        rootDir,
                        File(rootDir, "Documents"),
                        File(rootDir, "Documents/KronoFiles"),
                        File(rootDir, "Download")
                    )
                    commonDirs.forEach { dir ->
                        if (dir.exists() && dir.isDirectory && !File(dir, ".nomedia").exists()) {
                            dir.listFiles()?.take(180)?.forEach { child ->
                                if (!child.name.startsWith(".") && !discovered.containsKey(child.absolutePath)) {
                                    if (!child.absolutePath.contains(".krono_trash")) {
                                        val isDir = child.isDirectory
                                        val ext = child.extension.lowercase(Locale.US)
                                        discovered[child.absolutePath] = FileIndexEntity(
                                            path = child.absolutePath,
                                            uriString = "",
                                            displayName = child.name,
                                            extension = ext,
                                            mimeType = if (isDir) "inode/directory" else "*/*",
                                            category = FileOperations.detectCategory("", ext, isDir),
                                            sizeBytes = if (isDir) 0L else child.length(),
                                            modifiedEpochMs = child.lastModified(),
                                            parentFolder = dir.absolutePath,
                                            isDirectory = isDir,
                                            isRemovable = root.isRemovable
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (discovered.isNotEmpty()) {
                val batch = discovered.values.toList()
                batch.chunked(200).forEach { fileDao.upsertAll(it) }
            }
            RuntimeGuard.log("Indexer", "Indexed ${discovered.size} local item(s)")
            discovered.size
        } catch (t: Throwable) {
            RuntimeGuard.log("Indexer", "Error: ${t.message}")
            0
        } finally {
            RuntimeGuard.exitMode(ExecutionMode.Indexing)
        }
    }

    suspend fun loadFilesChunk(
        category: FileCategory,
        limit: Int,
        offset: Int,
        sortMode: SortMode
    ): List<FileIndexEntity> = withContext(Dispatchers.IO) {
        val raw = when (category) {
            FileCategory.All -> fileDao.getChunkedAll(limit, offset)
            FileCategory.SdOtg -> fileDao.getChunkedRemovable(limit, offset)
            FileCategory.Downloads -> fileDao.getChunkedDownloads(limit, offset)
            else -> fileDao.getChunkedByCategory(category.label, limit, offset)
        }
        applySort(raw, sortMode)
    }

    suspend fun search(
        query: String,
        category: FileCategory,
        sortMode: SortMode
    ): List<FileIndexEntity> = withContext(Dispatchers.IO) {
        val base = if (query.isBlank()) {
            when (category) {
                FileCategory.All -> fileDao.getChunkedAll(150, 0)
                FileCategory.SdOtg -> fileDao.getChunkedRemovable(150, 0)
                FileCategory.Downloads -> fileDao.getChunkedDownloads(150, 0)
                else -> fileDao.getChunkedByCategory(category.label, 150, 0)
            }
        } else {
            fileDao.searchFiles(query.trim(), 150)
                .filter {
                    when (category) {
                        FileCategory.All -> true
                        FileCategory.SdOtg -> it.isRemovable
                        FileCategory.Downloads -> it.parentFolder.contains("/Download", ignoreCase = true)
                        else -> it.category == category.label
                    }
                }
        }
        applySort(base, sortMode)
    }

    suspend fun getFilesForDateRange(startMs: Long, endMs: Long): List<FileIndexEntity> =
        withContext(Dispatchers.IO) {
            fileDao.getFilesInDateRange(startMs, endMs)
        }

    suspend fun getTimestampsForMonth(startMs: Long, endMs: Long): List<Long> =
        withContext(Dispatchers.IO) {
            fileDao.getModifiedTimestampsInRange(startMs, endMs)
        }

    suspend fun getKnownFolders(): List<String> = withContext(Dispatchers.IO) {
        val known = fileDao.getKnownFolders().toMutableSet()
        known.add(FileOperations.getExportDirectory().absolutePath)
        known.sorted()
    }

    suspend fun clearIndexCache() = withContext(Dispatchers.IO) {
        fileDao.clearAll()
        RuntimeGuard.log("Cache", "Room FileIndexEntity cache cleared")
    }

    suspend fun registerExportedFile(job: ExportJobEntity) = withContext(Dispatchers.IO) {
        val file = File(job.outputPath)
        if (!file.exists()) return@withContext
        val ext = file.extension.lowercase(Locale.US)
        fileDao.upsert(
            FileIndexEntity(
                path = file.absolutePath,
                uriString = "",
                displayName = file.name,
                extension = ext,
                mimeType = if (ext == "pdf") "application/pdf" else "text/plain",
                category = FileOperations.detectCategory("", ext, false),
                sizeBytes = file.length(),
                modifiedEpochMs = file.lastModified(),
                parentFolder = file.parent ?: "",
                isDirectory = false,
                isRemovable = false
            )
        )
    }

    suspend fun renameFile(item: FileIndexEntity, newName: String): Result<FileIndexEntity> =
        withContext(Dispatchers.IO) {
            val cleanName = newName.trim()
            if (cleanName.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Name cannot be empty"))
            val oldFile = File(item.path)
            if (!oldFile.exists()) return@withContext Result.failure(IllegalStateException("Original file not accessible"))
            val target = File(oldFile.parentFile, cleanName)
            if (target.exists()) return@withContext Result.failure(IllegalStateException("A file named \"$cleanName\" already exists"))
            val ok = oldFile.renameTo(target)
            if (!ok) return@withContext Result.failure(IllegalStateException("Rename denied by storage"))
            FileOperations.scanFile(context, target)
            val updated = item.copy(
                path = target.absolutePath,
                displayName = target.name,
                extension = target.extension.lowercase(Locale.US),
                modifiedEpochMs = target.lastModified()
            )
            fileDao.deleteById(item.id)
            val newId = fileDao.upsert(updated.copy(id = 0L))
            RuntimeGuard.log("Rename", "${item.displayName} -> ${target.name}")
            Result.success(updated.copy(id = newId))
        }

    suspend fun moveOrCopyFile(
        item: FileIndexEntity,
        destinationFolder: String,
        isMove: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        val src = File(item.path)
        val destDir = File(destinationFolder)
        if (!src.exists()) return@withContext Result.failure(IllegalStateException("Source file unavailable"))
        if (!destDir.exists()) destDir.mkdirs()
        val dest = FileOperations.resolveDuplicateSafeFile(destDir, src.name)
        return@withContext try {
            src.copyTo(dest, overwrite = false)
            if (isMove) {
                src.delete()
                fileDao.deleteById(item.id)
            }
            val ext = dest.extension.lowercase(Locale.US)
            fileDao.upsert(
                item.copy(
                    id = 0L,
                    path = dest.absolutePath,
                    displayName = dest.name,
                    extension = ext,
                    parentFolder = destDir.absolutePath,
                    modifiedEpochMs = dest.lastModified(),
                    isRemovable = isRemovablePath(dest.absolutePath)
                )
            )
            FileOperations.scanFile(context, dest)
            RuntimeGuard.log(if (isMove) "Move" else "Copy", "${src.name} -> ${destDir.name}")
            Result.success(dest.absolutePath)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun moveToTrash(item: FileIndexEntity): Result<TrashEntryEntity> =
        withContext(Dispatchers.IO) {
            val trashDir = FileOperations.getTrashDirectory(context)
            val src = File(item.path)
            var storedTrashPath = item.path
            if (src.exists() && !src.isDirectory && src.canRead()) {
                val dest = FileOperations.resolveDuplicateSafeFile(trashDir, "${System.currentTimeMillis()}_${src.name}")
                try {
                    if (src.renameTo(dest)) {
                        storedTrashPath = dest.absolutePath
                    } else {
                        src.copyTo(dest, overwrite = false)
                        if (src.delete()) {
                            storedTrashPath = dest.absolutePath
                        } else {
                            dest.delete()
                        }
                    }
                } catch (_: Throwable) {
                    // Track logically if scoped storage prevents physical move
                }
            }
            val entry = TrashEntryEntity(
                originalPath = item.path,
                trashPath = storedTrashPath,
                originalUriString = item.uriString,
                displayName = item.displayName,
                mimeType = item.mimeType,
                category = item.category,
                sizeBytes = item.sizeBytes
            )
            val id = trashDao.insert(entry)
            fileDao.setTrashed(item.id, true)
            RuntimeGuard.log("Trash", "Moved to Trash: ${item.displayName}")
            Result.success(entry.copy(id = id))
        }

    suspend fun restoreFromTrash(entry: TrashEntryEntity, replaceIfExists: Boolean = false, keepBoth: Boolean = false): RestoreResult =
        withContext(Dispatchers.IO) {
            val orig = File(entry.originalPath)
            val fallbackDir = File(FileOperations.getExportDirectory(), "Restored")
            var target = if (orig.parentFile?.canWrite() == true) orig else {
                if (!fallbackDir.exists()) fallbackDir.mkdirs()
                File(fallbackDir, entry.displayName)
            }

            if (target.exists() && entry.trashPath != entry.originalPath && !replaceIfExists && !keepBoth) {
                return@withContext RestoreResult.Conflict(target.absolutePath)
            }

            if (keepBoth && target.exists()) {
                target = FileOperations.resolveDuplicateSafeFile(target.parentFile ?: fallbackDir, target.name)
            }

            val trashFile = File(entry.trashPath)
            if (trashFile.exists() && entry.trashPath != entry.originalPath) {
                try {
                    if (replaceIfExists && target.exists()) target.delete()
                    if (!trashFile.renameTo(target)) {
                        trashFile.copyTo(target, overwrite = replaceIfExists)
                        trashFile.delete()
                    }
                    FileOperations.scanFile(context, target)
                } catch (t: Throwable) {
                    return@withContext RestoreResult.Error(t.message ?: "Restore failed")
                }
            }

            val existing = fileDao.getByPath(entry.originalPath)
            if (existing != null) {
                fileDao.setTrashed(existing.id, false)
            } else {
                fileDao.upsert(
                    FileIndexEntity(
                        path = target.absolutePath,
                        uriString = entry.originalUriString,
                        displayName = target.name,
                        extension = target.extension.lowercase(Locale.US),
                        mimeType = entry.mimeType,
                        category = entry.category,
                        sizeBytes = entry.sizeBytes,
                        modifiedEpochMs = System.currentTimeMillis(),
                        parentFolder = target.parent ?: ""
                    )
                )
            }
            trashDao.deleteById(entry.id)
            RuntimeGuard.log("Trash", "Restored: ${entry.displayName}")
            RestoreResult.Success(target.absolutePath)
        }

    suspend fun deletePermanentlyFromTrash(entry: TrashEntryEntity): FileOperations.DeleteResult =
        withContext(Dispatchers.IO) {
            val res = FileOperations.deleteWithRecovery(context, entry.trashPath, entry.originalUriString)
            if (res is FileOperations.DeleteResult.Success) {
                trashDao.deleteById(entry.id)
                fileDao.deleteByPath(entry.originalPath)
                RuntimeGuard.log("Trash", "Permanently deleted: ${entry.displayName}")
            }
            res
        }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val entries = trashDao.getAll()
        var deleted = 0
        entries.forEach { entry ->
            val res = FileOperations.deleteWithRecovery(context, entry.trashPath, entry.originalUriString)
            if (res is FileOperations.DeleteResult.Success) {
                trashDao.deleteById(entry.id)
                fileDao.deleteByPath(entry.originalPath)
                deleted++
            }
        }
        RuntimeGuard.log("Trash", "Empty Trash removed $deleted/${entries.size} item(s)")
        deleted
    }

    sealed class RestoreResult {
        data class Success(val path: String) : RestoreResult()
        data class Conflict(val targetPath: String) : RestoreResult()
        data class Error(val message: String) : RestoreResult()
    }

    private fun applySort(items: List<FileIndexEntity>, sortMode: SortMode): List<FileIndexEntity> =
        when (sortMode) {
            SortMode.DateDesc, SortMode.Relevance -> items.sortedByDescending { it.modifiedEpochMs }
            SortMode.NameAsc -> items.sortedBy { it.displayName.lowercase(Locale.US) }
            SortMode.SizeDesc -> items.sortedByDescending { it.sizeBytes }
            SortMode.TypeAsc -> items.sortedWith(compareBy({ it.category }, { it.displayName.lowercase(Locale.US) }))
        }

    private fun isRemovablePath(path: String): Boolean {
        val normalized = path.lowercase(Locale.US)
        return !normalized.startsWith("/storage/emulated/0") &&
            (normalized.startsWith("/storage/") || normalized.contains("/mnt/media_rw/"))
    }
}
