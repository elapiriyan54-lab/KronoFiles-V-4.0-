package com.example.output

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.db.FileIndexEntity
import com.example.data.db.SyncQueueDao
import com.example.data.db.SyncQueueEntity
import com.example.model.ExecutionMode
import com.example.process.RuntimeGuard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.math.pow

/**
 * Offline-first Google Drive upload queue manager backed by Room SyncQueueEntity.
 * Respects Wi-Fi Only policy, exponential backoff retry scheduling, pause/resume, and cancel.
 * Honest state reporting: never fabricates upload success without a configured OAuth client.
 */
class DriveQueueEngine(
    private val context: Context,
    private val syncQueueDao: SyncQueueDao
) {
    val queueFlow: Flow<List<SyncQueueEntity>> = syncQueueDao.observeQueue()
    val countFlow: Flow<Int> = syncQueueDao.observeCount()

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun isWifiConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    suspend fun enqueueFiles(items: List<FileIndexEntity>, wifiOnly: Boolean): Int = withContext(Dispatchers.IO) {
        var added = 0
        items.forEach { file ->
            if (!file.isDirectory) {
                val blockedReason = when {
                    !isNetworkAvailable() -> "Queued offline — waiting for network"
                    wifiOnly && !isWifiConnected() -> "Paused — Wi-Fi Only policy active"
                    else -> "Waiting for Google Drive OAuth configuration"
                }
                val initialStatus = if (wifiOnly && !isWifiConnected()) "PAUSED" else "QUEUED"
                syncQueueDao.insert(
                    SyncQueueEntity(
                        filePath = file.path,
                        displayName = file.displayName,
                        mimeType = file.mimeType,
                        totalBytes = file.sizeBytes,
                        status = initialStatus,
                        errorMessage = blockedReason
                    )
                )
                added++
            }
        }
        RuntimeGuard.log("DriveQueue", "Enqueued $added item(s)")
        added
    }

    suspend fun pauseAll() = withContext(Dispatchers.IO) {
        syncQueueDao.pauseAllActive()
        RuntimeGuard.exitMode(ExecutionMode.Syncing)
        RuntimeGuard.log("DriveQueue", "Paused all active transfers")
    }

    suspend fun resumeAll(wifiOnly: Boolean) = withContext(Dispatchers.IO) {
        if (wifiOnly && !isWifiConnected()) {
            RuntimeGuard.log("DriveQueue", "Resume deferred — Wi-Fi required")
            return@withContext
        }
        syncQueueDao.resumeAllPaused()
        RuntimeGuard.log("DriveQueue", "Resumed paused items")
    }

    suspend fun retryItem(id: Long, wifiOnly: Boolean) = withContext(Dispatchers.IO) {
        val existing = syncQueueDao.getById(id) ?: return@withContext
        val nextRetryCount = existing.retryCount + 1
        val backoffMs = (15_000L * 2.0.pow((nextRetryCount - 1).coerceAtMost(5))).toLong()
        val msg = when {
            !isNetworkAvailable() -> "Offline — retry scheduled"
            wifiOnly && !isWifiConnected() -> "Waiting for Wi-Fi connection"
            else -> "Google Drive OAuth scope not configured in this offline build"
        }
        syncQueueDao.updateState(
            id = id,
            status = "FAILED",
            errorMessage = msg,
            bytes = existing.bytesTransferred,
            retryCount = nextRetryCount,
            nextRetryAtMs = System.currentTimeMillis() + backoffMs
        )
        RuntimeGuard.log("DriveQueue", "Retry #$nextRetryCount recorded for ${existing.displayName} (backoff ${backoffMs / 1000}s)")
    }

    suspend fun cancelItem(id: Long) = withContext(Dispatchers.IO) {
        syncQueueDao.updateState(id = id, status = "CANCELLED", errorMessage = "Cancelled by user")
    }

    suspend fun removeItem(id: Long) = withContext(Dispatchers.IO) {
        syncQueueDao.deleteById(id)
    }

    suspend fun clearFinished() = withContext(Dispatchers.IO) {
        syncQueueDao.clearFinished()
    }
}
