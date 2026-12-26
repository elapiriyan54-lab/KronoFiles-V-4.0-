package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FileIndexDao {
    @Query("SELECT * FROM file_index WHERE isTrashed = 0 ORDER BY modifiedEpochMs DESC LIMIT :limit")
    fun observeRecentFiles(limit: Int = 40): Flow<List<FileIndexEntity>>

    @Query("SELECT * FROM file_index WHERE isTrashed = 0 AND category = :category ORDER BY displayName ASC LIMIT :limit")
    fun observeByCategory(category: String, limit: Int = 200): Flow<List<FileIndexEntity>>

    @Query("SELECT * FROM file_index WHERE isTrashed = 0 ORDER BY modifiedEpochMs DESC LIMIT :limit OFFSET :offset")
    suspend fun getChunkedAll(limit: Int, offset: Int): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE isTrashed = 0 AND category = :category ORDER BY modifiedEpochMs DESC LIMIT :limit OFFSET :offset")
    suspend fun getChunkedByCategory(category: String, limit: Int, offset: Int): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE isTrashed = 0 AND isRemovable = 1 ORDER BY modifiedEpochMs DESC LIMIT :limit OFFSET :offset")
    suspend fun getChunkedRemovable(limit: Int, offset: Int): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE isTrashed = 0 AND (parentFolder LIKE '%/Download%' OR parentFolder LIKE '%/download%') ORDER BY modifiedEpochMs DESC LIMIT :limit OFFSET :offset")
    suspend fun getChunkedDownloads(limit: Int, offset: Int): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE isTrashed = 0 AND (displayName LIKE '%' || :query || '%' OR extension LIKE '%' || :query || '%' OR parentFolder LIKE '%' || :query || '%') ORDER BY modifiedEpochMs DESC LIMIT :limit")
    suspend fun searchFiles(query: String, limit: Int = 150): List<FileIndexEntity>

    @Query("SELECT * FROM file_index WHERE isTrashed = 0 AND modifiedEpochMs BETWEEN :startMs AND :endMs ORDER BY modifiedEpochMs DESC LIMIT 200")
    suspend fun getFilesInDateRange(startMs: Long, endMs: Long): List<FileIndexEntity>

    @Query("SELECT modifiedEpochMs FROM file_index WHERE isTrashed = 0 AND modifiedEpochMs BETWEEN :startMs AND :endMs")
    suspend fun getModifiedTimestampsInRange(startMs: Long, endMs: Long): List<Long>

    @Query("SELECT * FROM file_index WHERE path = :path LIMIT 1")
    suspend fun getByPath(path: String): FileIndexEntity?

    @Query("SELECT * FROM file_index WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): FileIndexEntity?

    @Query("SELECT DISTINCT parentFolder FROM file_index WHERE isTrashed = 0 ORDER BY parentFolder ASC LIMIT 80")
    suspend fun getKnownFolders(): List<String>

    @Query("SELECT COUNT(*) FROM file_index WHERE isTrashed = 0")
    fun observeTotalCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM file_index WHERE isTrashed = 0 AND category = :category")
    fun observeCountByCategory(category: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM file_index WHERE isTrashed = 0 AND (parentFolder LIKE '%/Download%' OR parentFolder LIKE '%/download%')")
    fun observeDownloadsCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM file_index WHERE isTrashed = 0")
    fun observeTotalBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<FileIndexEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FileIndexEntity): Long

    @Query("UPDATE file_index SET isTrashed = :trashed WHERE id = :id")
    suspend fun setTrashed(id: Long, trashed: Boolean)

    @Query("DELETE FROM file_index WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM file_index WHERE path = :path")
    suspend fun deleteByPath(path: String)

    @Query("DELETE FROM file_index")
    suspend fun clearAll()
}

@Dao
interface TrashDao {
    @Query("SELECT * FROM trash_entries ORDER BY deletedAtMs DESC")
    fun observeTrash(): Flow<List<TrashEntryEntity>>

    @Query("SELECT * FROM trash_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TrashEntryEntity?

    @Query("SELECT * FROM trash_entries ORDER BY deletedAtMs DESC")
    suspend fun getAll(): List<TrashEntryEntity>

    @Query("SELECT COUNT(*) FROM trash_entries")
    fun observeCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM trash_entries")
    fun observeTotalBytes(): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: TrashEntryEntity): Long

    @Query("DELETE FROM trash_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trash_entries")
    suspend fun clearAll()
}

@Dao
interface ExportJobDao {
    @Query("SELECT * FROM export_jobs ORDER BY createdAtMs DESC LIMIT 50")
    fun observeJobs(): Flow<List<ExportJobEntity>>

    @Query("SELECT COUNT(*) FROM export_jobs")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: ExportJobEntity): Long

    @Query("DELETE FROM export_jobs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM export_jobs")
    suspend fun clearAll()
}

@Dao
interface SyncQueueDao {
    @Query("SELECT * FROM sync_queue ORDER BY createdAtMs DESC")
    fun observeQueue(): Flow<List<SyncQueueEntity>>

    @Query("SELECT COUNT(*) FROM sync_queue")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM sync_queue WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SyncQueueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: SyncQueueEntity): Long

    @Query("UPDATE sync_queue SET status = :status, errorMessage = :errorMessage, bytesTransferred = :bytes, retryCount = :retryCount, nextRetryAtMs = :nextRetryAtMs, completedAtMs = :completedAtMs WHERE id = :id")
    suspend fun updateState(
        id: Long,
        status: String,
        errorMessage: String? = null,
        bytes: Long = 0L,
        retryCount: Int = 0,
        nextRetryAtMs: Long = 0L,
        completedAtMs: Long? = null
    )

    @Query("UPDATE sync_queue SET status = 'PAUSED' WHERE status = 'QUEUED' OR status = 'UPLOADING'")
    suspend fun pauseAllActive()

    @Query("UPDATE sync_queue SET status = 'QUEUED', errorMessage = NULL WHERE status = 'PAUSED'")
    suspend fun resumeAllPaused()

    @Query("DELETE FROM sync_queue WHERE status = 'COMPLETED' OR status = 'CANCELLED'")
    suspend fun clearFinished()

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AudioDao {
    @Query("SELECT * FROM audio_playlists ORDER BY sortOrder ASC, createdAtMs ASC")
    fun observePlaylists(): Flow<List<AudioPlaylistEntity>>

    @Query("SELECT * FROM audio_queue_tracks WHERE playlistId = :playlistId ORDER BY sortOrder ASC, id ASC")
    fun observeTracks(playlistId: Long): Flow<List<AudioQueueTrackEntity>>

    @Query("SELECT * FROM audio_queue_tracks WHERE playlistId = :playlistId ORDER BY sortOrder ASC, id ASC")
    suspend fun getTracksOnce(playlistId: Long): List<AudioQueueTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: AudioPlaylistEntity): Long

    @Query("UPDATE audio_playlists SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updatePlaylistOrder(id: Long, sortOrder: Int)

    @Query("DELETE FROM audio_playlists WHERE id = :id")
    suspend fun deletePlaylistById(id: Long)

    @Query("DELETE FROM audio_queue_tracks WHERE playlistId = :playlistId")
    suspend fun deleteTracksForPlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: AudioQueueTrackEntity): Long

    @Query("UPDATE audio_queue_tracks SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateTrackOrder(id: Long, sortOrder: Int)

    @Query("DELETE FROM audio_queue_tracks WHERE id = :id")
    suspend fun deleteTrackById(id: Long)
}
