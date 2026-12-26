package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "file_index",
    indices = [
        Index(value = ["path"], unique = true),
        Index(value = ["category"]),
        Index(value = ["modifiedEpochMs"]),
        Index(value = ["displayName"])
    ]
)
data class FileIndexEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val path: String,
    val uriString: String,
    val displayName: String,
    val extension: String,
    val mimeType: String,
    val category: String,
    val sizeBytes: Long,
    val modifiedEpochMs: Long,
    val parentFolder: String,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val durationMs: Long = 0L,
    val isDirectory: Boolean = false,
    val isRemovable: Boolean = false,
    val isTrashed: Boolean = false,
    val indexedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "trash_entries",
    indices = [Index(value = ["originalPath"]), Index(value = ["deletedAtMs"])]
)
data class TrashEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val originalPath: String,
    val trashPath: String,
    val originalUriString: String,
    val displayName: String,
    val mimeType: String,
    val category: String,
    val sizeBytes: Long,
    val deletedAtMs: Long = System.currentTimeMillis(),
    val retentionDays: Int = 30
)

@Entity(
    tableName = "export_jobs",
    indices = [Index(value = ["createdAtMs"])]
)
data class ExportJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val outputName: String,
    val outputPath: String,
    val format: String,
    val sourceCount: Int,
    val outputBytes: Long,
    val status: String, // COMPLETED, CANCELLED, FAILED
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sync_queue",
    indices = [Index(value = ["status"]), Index(value = ["createdAtMs"])]
)
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val filePath: String,
    val displayName: String,
    val mimeType: String,
    val totalBytes: Long,
    val bytesTransferred: Long = 0L,
    val status: String, // QUEUED, UPLOADING, PAUSED, FAILED, COMPLETED, CANCELLED
    val retryCount: Int = 0,
    val nextRetryAtMs: Long = 0L,
    val errorMessage: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val completedAtMs: Long? = null
)

@Entity(
    tableName = "audio_playlists",
    indices = [Index(value = ["sortOrder"])]
)
data class AudioPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sortOrder: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audio_queue_tracks",
    indices = [Index(value = ["playlistId"]), Index(value = ["sortOrder"])]
)
data class AudioQueueTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playlistId: Long = 0L, // 0 = Active Queue
    val filePath: String,
    val uriString: String,
    val title: String,
    val artist: String = "Unknown Artist",
    val durationMs: Long = 0L,
    val bitrateKbps: Int = 0,
    val sortOrder: Int = 0,
    val addedAtMs: Long = System.currentTimeMillis()
)
