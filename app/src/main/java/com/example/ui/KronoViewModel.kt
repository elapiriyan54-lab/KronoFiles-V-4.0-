package com.example.ui

import android.app.Application
import android.content.IntentSender
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.KronoApplication
import com.example.data.db.AudioPlaylistEntity
import com.example.data.db.AudioQueueTrackEntity
import com.example.data.db.ExportJobEntity
import com.example.data.db.FileIndexEntity
import com.example.data.db.SyncQueueEntity
import com.example.data.db.TrashEntryEntity
import com.example.data.prefs.KronoPrefsState
import com.example.data.repo.KronoRepository
import com.example.model.ConflictState
import com.example.model.ExecutionMode
import com.example.model.ExportFormat
import com.example.model.FileCategory
import com.example.model.ImageViewerState
import com.example.model.KronoRoute
import com.example.model.MediaPlayerState
import com.example.model.PdfPageSize
import com.example.model.PdfProgressState
import com.example.model.PdfQuality
import com.example.model.PdfViewerState
import com.example.model.PermissionStatus
import com.example.model.SearchQuickFilter
import com.example.model.SortMode
import com.example.model.StorageStats
import com.example.process.AudioPlaybackState
import com.example.process.AudioRepeatMode
import com.example.process.FileOperations
import com.example.process.PermissionHelper
import com.example.process.RuntimeGuard
import com.example.process.ThumbnailLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class SnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val undoTrashEntry: TrashEntryEntity? = null,
    val undoAudioTrack: AudioQueueTrackEntity? = null
)

class KronoViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as KronoApplication).container
    private val repo = container.repository
    private val prefs = container.preferences
    private val pdfEngine = container.pdfEngine
    private val driveEngine = container.driveQueueEngine
    private val audioDao = container.audioDao
    private val audioEngine = container.audioEngine

    // Navigation & Radial state
    private val _currentRoute = MutableStateFlow(KronoRoute.Home)
    val currentRoute: StateFlow<KronoRoute> = _currentRoute.asStateFlow()

    private val _radialOpen = MutableStateFlow(false)
    val radialOpen: StateFlow<Boolean> = _radialOpen.asStateFlow()

    // Preferences
    val prefsState: StateFlow<KronoPrefsState> = prefs.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), KronoPrefsState())

    // Permissions
    private val _permissionStatus = MutableStateFlow(PermissionStatus())
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    // Runtime Guard & logs
    val executionMode: StateFlow<ExecutionMode> = RuntimeGuard.executionMode
    val logsFlow: StateFlow<List<String>> = RuntimeGuard.logs

    // Reactive Room streams (never seeded with dummy data)
    val recentFiles: StateFlow<List<FileIndexEntity>> = repo.recentFilesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trashItems: StateFlow<List<TrashEntryEntity>> = repo.trashFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exportJobs: StateFlow<List<ExportJobEntity>> = repo.exportJobsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncQueue: StateFlow<List<SyncQueueEntity>> = driveEngine.queueFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val storageStats: StateFlow<StorageStats> = repo.observeStats(driveEngine.countFlow)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StorageStats())

    // Files tab state (lazy loaded only when Files is visited)
    private val _filesList = MutableStateFlow<List<FileIndexEntity>>(emptyList())
    val filesList: StateFlow<List<FileIndexEntity>> = _filesList.asStateFlow()

    private val _filesCategory = MutableStateFlow(FileCategory.All)
    val filesCategory: StateFlow<FileCategory> = _filesCategory.asStateFlow()

    private val _filesSort = MutableStateFlow(SortMode.DateDesc)
    val filesSort: StateFlow<SortMode> = _filesSort.asStateFlow()

    private val _filesGridView = MutableStateFlow(false)
    val filesGridView: StateFlow<Boolean> = _filesGridView.asStateFlow()

    private val _filesLoadedCount = MutableStateFlow(0)
    private val pageSize = 60

    // Multi-select state (shared for active screen)
    private val _selectedFileIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedFileIds: StateFlow<Set<Long>> = _selectedFileIds.asStateFlow()

    private val _selectedTrashIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedTrashIds: StateFlow<Set<Long>> = _selectedTrashIds.asStateFlow()

    // Search state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchCategory = MutableStateFlow(FileCategory.All)
    val searchCategory: StateFlow<FileCategory> = _searchCategory.asStateFlow()

    private val _searchSort = MutableStateFlow(SortMode.Relevance)
    val searchSort: StateFlow<SortMode> = _searchSort.asStateFlow()

    private val _searchQuickFilter = MutableStateFlow(SearchQuickFilter.None)
    val searchQuickFilter: StateFlow<SearchQuickFilter> = _searchQuickFilter.asStateFlow()

    private val _searchResults = MutableStateFlow<List<FileIndexEntity>>(emptyList())
    val searchResults: StateFlow<List<FileIndexEntity>> = _searchResults.asStateFlow()

    private val _searchLatencyMs = MutableStateFlow<Long?>(null)
    val searchLatencyMs: StateFlow<Long?> = _searchLatencyMs.asStateFlow()

    private var searchJob: Job? = null

    // DocStudio state
    private val _docStudioQueue = MutableStateFlow<List<FileIndexEntity>>(emptyList())
    val docStudioQueue: StateFlow<List<FileIndexEntity>> = _docStudioQueue.asStateFlow()

    private val _pdfProgress = MutableStateFlow(PdfProgressState())
    val pdfProgress: StateFlow<PdfProgressState> = _pdfProgress.asStateFlow()

    private var pdfJob: Job? = null

    // Calendar state
    private val _calendarYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    val calendarYear: StateFlow<Int> = _calendarYear.asStateFlow()

    private val _calendarMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH))
    val calendarMonth: StateFlow<Int> = _calendarMonth.asStateFlow()

    private val _calendarSelectedDay = MutableStateFlow(Calendar.getInstance().get(Calendar.DAY_OF_MONTH))
    val calendarSelectedDay: StateFlow<Int> = _calendarSelectedDay.asStateFlow()

    private val _calendarDaysWithFiles = MutableStateFlow<Set<Int>>(emptySet())
    val calendarDaysWithFiles: StateFlow<Set<Int>> = _calendarDaysWithFiles.asStateFlow()

    private val _calendarDayFiles = MutableStateFlow<List<FileIndexEntity>>(emptyList())
    val calendarDayFiles: StateFlow<List<FileIndexEntity>> = _calendarDayFiles.asStateFlow()

    // Dialog / modal states
    private val _renameTarget = MutableStateFlow<FileIndexEntity?>(null)
    val renameTarget: StateFlow<FileIndexEntity?> = _renameTarget.asStateFlow()

    private val _detailsTarget = MutableStateFlow<FileIndexEntity?>(null)
    val detailsTarget: StateFlow<FileIndexEntity?> = _detailsTarget.asStateFlow()

    private val _folderPickerTargets = MutableStateFlow<Pair<List<FileIndexEntity>, Boolean>?>(null) // items, isMove
    val folderPickerTargets: StateFlow<Pair<List<FileIndexEntity>, Boolean>?> = _folderPickerTargets.asStateFlow()

    private val _knownFolders = MutableStateFlow<List<String>>(emptyList())
    val knownFolders: StateFlow<List<String>> = _knownFolders.asStateFlow()

    private val _deleteConfirmFile = MutableStateFlow<FileIndexEntity?>(null)
    val deleteConfirmFile: StateFlow<FileIndexEntity?> = _deleteConfirmFile.asStateFlow()

    private val _restoreConflict = MutableStateFlow<ConflictState?>(null)
    val restoreConflict: StateFlow<ConflictState?> = _restoreConflict.asStateFlow()

    private val _mediaPlayerState = MutableStateFlow<MediaPlayerState?>(null)
    val mediaPlayerState: StateFlow<MediaPlayerState?> = _mediaPlayerState.asStateFlow()

    private val _imageViewerState = MutableStateFlow<ImageViewerState?>(null)
    val imageViewerState: StateFlow<ImageViewerState?> = _imageViewerState.asStateFlow()

    private val _pdfViewerState = MutableStateFlow<PdfViewerState?>(null)
    val pdfViewerState: StateFlow<PdfViewerState?> = _pdfViewerState.asStateFlow()

    // Offline Audio Player state (real Room playlists/queue — zero seed data)
    private val _audioPlayerOpen = MutableStateFlow(false)
    val audioPlayerOpen: StateFlow<Boolean> = _audioPlayerOpen.asStateFlow()

    val audioState: StateFlow<AudioPlaybackState> = audioEngine.state

    val audioPlaylists: StateFlow<List<AudioPlaylistEntity>> = audioDao.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPlaylistId = MutableStateFlow(0L)
    val selectedPlaylistId: StateFlow<Long> = _selectedPlaylistId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val audioQueueTracks: StateFlow<List<AudioQueueTrackEntity>> = _selectedPlaylistId
        .flatMapLatest { playlistId -> audioDao.observeTracks(playlistId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val availableAudioFiles: StateFlow<List<FileIndexEntity>> =
        container.database.fileIndexDao().observeByCategory("Audio")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var audioPollJob: Job? = null

    init {
        audioEngine.setOnTrackEnded {
            playNextAudioTrack(fromAutoComplete = true)
        }
        viewModelScope.launch {
            audioEngine.state.collect { st ->
                val shouldPoll = st.isPlaying && _audioPlayerOpen.value
                if (shouldPoll && audioPollJob?.isActive != true) {
                    audioPollJob = viewModelScope.launch {
                        while (true) {
                            delay(250L)
                            audioEngine.pollPosition()
                        }
                    }
                } else if (!shouldPoll) {
                    audioPollJob?.cancel()
                    audioPollJob = null
                }
            }
        }
    }

    private val _isIndexing = MutableStateFlow(false)
    val isIndexing: StateFlow<Boolean> = _isIndexing.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<SnackbarEvent>(extraBufferCapacity = 8)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    private val _recoverableConsentEvents = MutableSharedFlow<IntentSender>(extraBufferCapacity = 4)
    val recoverableConsentEvents = _recoverableConsentEvents.asSharedFlow()

    // Navigation
    fun navigateTo(route: KronoRoute) {
        _radialOpen.value = false
        clearSelections()
        _currentRoute.value = route
        when (route) {
            KronoRoute.Files -> loadFilesChunk(reset = true)
            KronoRoute.Calendar -> refreshCalendarMonth()
            else -> {}
        }
    }

    fun openFilesCategory(category: FileCategory) {
        _radialOpen.value = false
        clearSelections()
        _filesCategory.value = category
        _currentRoute.value = KronoRoute.Files
        loadFilesChunk(reset = true)
    }

    fun setRadialOpen(open: Boolean) {
        _radialOpen.value = open
    }

    // Permissions (checked onResume, zero auto-scan on cold launch)
    fun refreshPermissions() {
        val status = PermissionHelper.checkStatus(getApplication())
        val wasGranted = _permissionStatus.value.hasAnyReadAccess
        _permissionStatus.value = status
        if (!wasGranted && status.hasAnyReadAccess) {
            RuntimeGuard.log("Permission", "Storage access granted (${status.statusLabel})")
        }
    }

    fun triggerIndexStorage() {
        if (_isIndexing.value) return
        val status = PermissionHelper.checkStatus(getApplication())
        _permissionStatus.value = status
        if (!status.hasAnyReadAccess) {
            emitSnackbar("Grant storage permission first")
            return
        }
        viewModelScope.launch {
            _isIndexing.value = true
            val count = repo.indexDeviceFiles(status)
            _isIndexing.value = false
            emitSnackbar("Indexed $count local item(s)")
            if (_currentRoute.value == KronoRoute.Files) loadFilesChunk(reset = true)
            if (_currentRoute.value == KronoRoute.Calendar) refreshCalendarMonth()
        }
    }

    // Files lazy chunk loading
    fun setFilesCategory(category: FileCategory) {
        _filesCategory.value = category
        clearSelections()
        loadFilesChunk(reset = true)
    }

    fun setFilesSort(sort: SortMode) {
        _filesSort.value = sort
        loadFilesChunk(reset = true)
    }

    fun toggleFilesViewMode() {
        _filesGridView.value = !_filesGridView.value
    }

    fun loadFilesChunk(reset: Boolean) {
        viewModelScope.launch {
            val offset = if (reset) 0 else _filesLoadedCount.value
            val chunk = repo.loadFilesChunk(_filesCategory.value, pageSize, offset, _filesSort.value)
            if (reset) {
                _filesList.value = chunk
                _filesLoadedCount.value = chunk.size
            } else if (chunk.isNotEmpty()) {
                val merged = (_filesList.value + chunk).distinctBy { it.id }
                _filesList.value = merged
                _filesLoadedCount.value = merged.size
            }
        }
    }

    // Multi-select
    fun toggleFileSelection(id: Long) {
        val current = _selectedFileIds.value
        _selectedFileIds.value = if (id in current) current - id else current + id
    }

    fun selectAllVisibleFiles(items: List<FileIndexEntity>) {
        val ids = items.map { it.id }.toSet()
        _selectedFileIds.value = if (_selectedFileIds.value.size == ids.size && ids.isNotEmpty()) {
            emptySet()
        } else {
            ids
        }
    }

    fun toggleTrashSelection(id: Long) {
        val current = _selectedTrashIds.value
        _selectedTrashIds.value = if (id in current) current - id else current + id
    }

    fun selectAllTrash() {
        val ids = trashItems.value.map { it.id }.toSet()
        _selectedTrashIds.value = if (_selectedTrashIds.value.size == ids.size && ids.isNotEmpty()) {
            emptySet()
        } else ids
    }

    fun clearSelections() {
        _selectedFileIds.value = emptySet()
        _selectedTrashIds.value = emptySet()
    }

    // Search with 220ms debounce
    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        scheduleSearch()
    }

    fun setSearchCategory(cat: FileCategory) {
        _searchCategory.value = cat
        scheduleSearch()
    }

    fun setSearchSort(sort: SortMode) {
        _searchSort.value = sort
        scheduleSearch()
    }

    fun setSearchQuickFilter(filter: SearchQuickFilter) {
        _searchQuickFilter.value = if (_searchQuickFilter.value == filter) SearchQuickFilter.None else filter
        scheduleSearch()
    }

    fun applyRecentSearch(query: String) {
        _searchQuery.value = query
        scheduleSearch(saveRecent = false)
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch { prefs.removeRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { prefs.clearRecentSearches() }
    }

    private fun scheduleSearch(saveRecent: Boolean = true) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(210L)
            val q = _searchQuery.value.trim()
            val cat = _searchCategory.value
            val quick = _searchQuickFilter.value
            if (q.isEmpty() && cat == FileCategory.All && quick == SearchQuickFilter.None) {
                _searchResults.value = emptyList()
                _searchLatencyMs.value = null
                return@launch
            }
            val start = System.currentTimeMillis()
            val raw = repo.search(q, cat, _searchSort.value)
            val now = System.currentTimeMillis()
            val filtered = when (quick) {
                SearchQuickFilter.None -> raw
                SearchQuickFilter.Today -> raw.filter { now - it.modifiedEpochMs <= 24L * 3600_000L }
                SearchQuickFilter.ThisWeek -> raw.filter { now - it.modifiedEpochMs <= 7L * 24L * 3600_000L }
                SearchQuickFilter.Over10Mb -> raw.filter { it.sizeBytes >= 10L * 1024L * 1024L }
            }
            _searchResults.value = filtered
            _searchLatencyMs.value = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            if (saveRecent && q.length >= 2) prefs.addRecentSearch(q)
        }
    }

    // Calendar
    fun shiftCalendarMonth(delta: Int) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, _calendarYear.value)
            set(Calendar.MONTH, _calendarMonth.value)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        _calendarYear.value = cal.get(Calendar.YEAR)
        _calendarMonth.value = cal.get(Calendar.MONTH)
        _calendarSelectedDay.value = 1
        refreshCalendarMonth()
    }

    fun jumpCalendarToday() {
        val now = Calendar.getInstance()
        _calendarYear.value = now.get(Calendar.YEAR)
        _calendarMonth.value = now.get(Calendar.MONTH)
        _calendarSelectedDay.value = now.get(Calendar.DAY_OF_MONTH)
        refreshCalendarMonth()
    }

    fun selectCalendarDay(day: Int) {
        _calendarSelectedDay.value = day
        loadCalendarDayFiles()
    }

    fun refreshCalendarMonth() {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, _calendarYear.value)
                set(Calendar.MONTH, _calendarMonth.value)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startMs = cal.timeInMillis
            cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            val endMs = cal.timeInMillis

            val stamps = repo.getTimestampsForMonth(startMs, endMs)
            val daySet = HashSet<Int>()
            val c = Calendar.getInstance()
            stamps.forEach { ts ->
                c.timeInMillis = ts
                daySet.add(c.get(Calendar.DAY_OF_MONTH))
            }
            _calendarDaysWithFiles.value = daySet
            loadCalendarDayFiles()
        }
    }

    private fun loadCalendarDayFiles() {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, _calendarYear.value)
                set(Calendar.MONTH, _calendarMonth.value)
                set(Calendar.DAY_OF_MONTH, _calendarSelectedDay.value)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startMs = cal.timeInMillis
            val endMs = startMs + 24L * 3600_000L - 1L
            _calendarDayFiles.value = repo.getFilesForDateRange(startMs, endMs)
        }
    }

    // File actions (Images & PDFs ALWAYS open inside KronoFiles built-in viewers by default)
    fun openItem(item: FileIndexEntity, contextList: List<FileIndexEntity> = emptyList()) {
        val isImage = isImageFile(item)
        val isPdf = isPdfFile(item)
        when {
            item.category == "Audio" -> openAudioFile(item)
            item.category == "Videos" -> {
                _mediaPlayerState.value = MediaPlayerState(
                    fileId = item.id,
                    title = item.displayName,
                    path = item.path,
                    uriString = item.uriString,
                    mimeType = item.mimeType,
                    isVideo = true
                )
            }
            isImage -> {
                val imageSiblings = contextList.filter { isImageFile(it) }.ifEmpty { listOf(item) }
                val idx = imageSiblings.indexOfFirst { it.path == item.path }.coerceAtLeast(0)
                _radialOpen.value = false
                _imageViewerState.value = ImageViewerState(
                    items = imageSiblings,
                    currentIndex = idx
                )
            }
            isPdf -> {
                _radialOpen.value = false
                _pdfViewerState.value = PdfViewerState(item = item)
            }
            else -> openExternalExplicit(item)
        }
    }

    fun openExternalExplicit(item: FileIndexEntity) {
        val ok = FileOperations.openExternal(getApplication(), item.path, item.uriString, item.mimeType)
        if (!ok) emitSnackbar("No external app found to open this file")
    }

    fun dismissMediaPlayer() {
        _mediaPlayerState.value = null
    }

    fun dismissImageViewer() {
        _imageViewerState.value = null
    }

    fun dismissPdfViewer() {
        _pdfViewerState.value = null
    }

    private fun isImageFile(item: FileIndexEntity): Boolean {
        val ext = item.extension.lowercase()
        val mime = item.mimeType.lowercase()
        return item.category == "Images" ||
            mime.startsWith("image/") ||
            ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    }

    private fun isPdfFile(item: FileIndexEntity): Boolean {
        val ext = item.extension.lowercase()
        val mime = item.mimeType.lowercase()
        return item.category == "PDFs" ||
            mime == "application/pdf" ||
            ext == "pdf"
    }

    // Offline Audio Player controls
    fun openAudioFile(item: FileIndexEntity) {
        _radialOpen.value = false
        _audioPlayerOpen.value = true
        viewModelScope.launch {
            val pid = _selectedPlaylistId.value
            val existing = withContext(Dispatchers.IO) {
                audioDao.getTracksOnce(pid).find { it.filePath == item.path }
            }
            val track = if (existing != null) {
                existing
            } else {
                val (artist, durMs, bitrate) = audioEngine.extractMetadata(item.path, item.uriString, item.displayName)
                val nextOrder = withContext(Dispatchers.IO) { audioDao.getTracksOnce(pid).size }
                val inserted = AudioQueueTrackEntity(
                    playlistId = pid,
                    filePath = item.path,
                    uriString = item.uriString,
                    title = item.displayName,
                    artist = artist,
                    durationMs = if (durMs > 0L) durMs else item.durationMs,
                    bitrateKbps = bitrate,
                    sortOrder = nextOrder
                )
                val newId = withContext(Dispatchers.IO) { audioDao.insertTrack(inserted) }
                inserted.copy(id = newId)
            }
            audioEngine.playTrack(track)
        }
    }

    fun closeAudioPlayer() {
        _audioPlayerOpen.value = false
        audioPollJob?.cancel()
        audioPollJob = null
    }

    fun pauseAudioForBackground() {
        if (audioEngine.state.value.isPlaying) {
            audioEngine.pause()
        }
    }

    fun toggleAudioPlayPause() {
        audioEngine.togglePlayPause()
    }

    fun seekAudio(targetMs: Long) {
        audioEngine.seekTo(targetMs)
    }

    fun retryCurrentAudioTrack() {
        audioEngine.state.value.currentTrack?.let { audioEngine.playTrack(it) }
    }

    fun playQueueTrack(track: AudioQueueTrackEntity) {
        audioEngine.playTrack(track)
    }

    fun playNextAudioTrack(fromAutoComplete: Boolean = false) {
        val state = audioEngine.state.value
        val tracks = audioQueueTracks.value
        if (tracks.isEmpty()) return

        if (fromAutoComplete && state.repeatMode == AudioRepeatMode.One) {
            state.currentTrack?.let { audioEngine.playTrack(it) }
            return
        }

        val currentIdx = tracks.indexOfFirst {
            state.currentTrack != null && (it.id == state.currentTrack.id || it.filePath == state.currentTrack.filePath)
        }
        val nextTrack = when {
            state.shuffleEnabled && tracks.size > 1 -> {
                val candidates = tracks.filterIndexed { i, _ -> i != currentIdx }
                candidates.random()
            }
            currentIdx in 0 until tracks.lastIndex -> tracks[currentIdx + 1]
            state.repeatMode == AudioRepeatMode.All || !fromAutoComplete -> tracks.first()
            else -> null
        }
        nextTrack?.let { audioEngine.playTrack(it) }
    }

    fun playPrevAudioTrack() {
        val state = audioEngine.state.value
        val tracks = audioQueueTracks.value
        if (tracks.isEmpty()) return
        if (state.positionMs > 4000L) {
            audioEngine.seekTo(0L)
            return
        }
        val currentIdx = tracks.indexOfFirst {
            state.currentTrack != null && (it.id == state.currentTrack.id || it.filePath == state.currentTrack.filePath)
        }
        val prevIdx = if (currentIdx <= 0) tracks.lastIndex else currentIdx - 1
        audioEngine.playTrack(tracks[prevIdx])
    }

    fun toggleAudioShuffle() {
        audioEngine.toggleShuffle()
    }

    fun cycleAudioRepeat() {
        audioEngine.cycleRepeat()
    }

    fun openCurrentAudioExternal() {
        val track = audioEngine.state.value.currentTrack ?: return
        val ok = FileOperations.openExternal(getApplication(), track.filePath, track.uriString, "audio/*")
        if (!ok) emitSnackbar("No external audio player found")
    }

    fun selectPlaylist(playlistId: Long) {
        _selectedPlaylistId.value = playlistId
    }

    fun createPlaylist(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val nextOrder = audioPlaylists.value.size
            val newId = withContext(Dispatchers.IO) {
                audioDao.insertPlaylist(AudioPlaylistEntity(name = trimmed, sortOrder = nextOrder))
            }
            _selectedPlaylistId.value = newId
            emitSnackbar("Created playlist \"$trimmed\"")
        }
    }

    fun deletePlaylist(playlist: AudioPlaylistEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                audioDao.deleteTracksForPlaylist(playlist.id)
                audioDao.deletePlaylistById(playlist.id)
            }
            if (_selectedPlaylistId.value == playlist.id) {
                _selectedPlaylistId.value = 0L
            }
            emitSnackbar("Deleted playlist \"${playlist.name}\"")
        }
    }

    fun movePlaylist(index: Int, delta: Int) {
        val list = audioPlaylists.value.toMutableList()
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        val tmp = list[index]
        list[index] = list[target]
        list[target] = tmp
        viewModelScope.launch(Dispatchers.IO) {
            list.forEachIndexed { idx, playlist ->
                audioDao.updatePlaylistOrder(playlist.id, idx)
            }
        }
    }

    fun addAudioFileToCurrentPlaylist(item: FileIndexEntity) {
        viewModelScope.launch {
            val pid = _selectedPlaylistId.value
            val (artist, durMs, bitrate) = audioEngine.extractMetadata(item.path, item.uriString, item.displayName)
            val nextOrder = withContext(Dispatchers.IO) { audioDao.getTracksOnce(pid).size }
            withContext(Dispatchers.IO) {
                audioDao.insertTrack(
                    AudioQueueTrackEntity(
                        playlistId = pid,
                        filePath = item.path,
                        uriString = item.uriString,
                        title = item.displayName,
                        artist = artist,
                        durationMs = if (durMs > 0L) durMs else item.durationMs,
                        bitrateKbps = bitrate,
                        sortOrder = nextOrder
                    )
                )
            }
            emitSnackbar("Added \"${item.displayName}\"")
        }
    }

    fun removeTrackFromQueue(track: AudioQueueTrackEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                audioDao.deleteTrackById(track.id)
            }
            _snackbarEvents.tryEmit(
                SnackbarEvent(
                    message = "Removed \"${track.title}\"",
                    actionLabel = "Undo",
                    undoAudioTrack = track
                )
            )
        }
    }

    fun undoRemoveTrack(track: AudioQueueTrackEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            audioDao.insertTrack(track)
        }
    }

    fun moveQueueTrack(index: Int, delta: Int) {
        val list = audioQueueTracks.value.toMutableList()
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        val tmp = list[index]
        list[index] = list[target]
        list[target] = tmp
        viewModelScope.launch(Dispatchers.IO) {
            list.forEachIndexed { idx, track ->
                audioDao.updateTrackOrder(track.id, idx)
            }
        }
    }

    fun shareItem(item: FileIndexEntity) {
        if (!FileOperations.shareFile(getApplication(), item.path, item.uriString, item.mimeType)) {
            emitSnackbar("Unable to share file")
        }
    }

    fun shareSelected(items: List<FileIndexEntity>) {
        val pairs = items.map { it.path to it.uriString }
        if (!FileOperations.shareMultiple(getApplication(), pairs)) {
            emitSnackbar("Unable to share selected files")
        }
    }

    fun requestRename(item: FileIndexEntity) {
        _renameTarget.value = item
    }

    fun dismissRename() {
        _renameTarget.value = null
    }

    fun confirmRename(newName: String) {
        val target = _renameTarget.value ?: return
        _renameTarget.value = null
        viewModelScope.launch {
            repo.renameFile(target, newName)
                .onSuccess {
                    emitSnackbar("Renamed to ${it.displayName}")
                    loadFilesChunk(reset = true)
                    scheduleSearch(saveRecent = false)
                }
                .onFailure { emitSnackbar(it.message ?: "Rename failed") }
        }
    }

    fun requestDetails(item: FileIndexEntity) {
        _detailsTarget.value = item
    }

    fun dismissDetails() {
        _detailsTarget.value = null
    }

    fun requestMoveOrCopy(items: List<FileIndexEntity>, isMove: Boolean) {
        viewModelScope.launch {
            _knownFolders.value = repo.getKnownFolders()
            _folderPickerTargets.value = items to isMove
        }
    }

    fun dismissFolderPicker() {
        _folderPickerTargets.value = null
    }

    fun confirmMoveOrCopy(destinationFolder: String) {
        val pair = _folderPickerTargets.value ?: return
        _folderPickerTargets.value = null
        val (items, isMove) = pair
        viewModelScope.launch {
            var ok = 0
            items.forEach {
                if (repo.moveOrCopyFile(it, destinationFolder, isMove).isSuccess) ok++
            }
            clearSelections()
            emitSnackbar("${if (isMove) "Moved" else "Copied"} $ok item(s)")
            loadFilesChunk(reset = true)
        }
    }

    fun moveItemToTrash(item: FileIndexEntity) {
        viewModelScope.launch {
            repo.moveToTrash(item)
                .onSuccess { entry ->
                    if (_pdfViewerState.value?.item?.path == item.path) {
                        _pdfViewerState.value = null
                    }
                    _imageViewerState.value?.let { current ->
                        val remaining = current.items.filterNot { it.path == item.path }
                        _imageViewerState.value = if (remaining.isEmpty()) null else {
                            current.copy(
                                items = remaining,
                                currentIndex = current.currentIndex.coerceIn(0, remaining.lastIndex)
                            )
                        }
                    }
                    _snackbarEvents.tryEmit(
                        SnackbarEvent(
                            message = "Moved to Trash",
                            actionLabel = "Undo",
                            undoTrashEntry = entry
                        )
                    )
                    loadFilesChunk(reset = true)
                    scheduleSearch(saveRecent = false)
                    loadCalendarDayFiles()
                }
                .onFailure { emitSnackbar(it.message ?: "Could not move to Trash") }
        }
    }

    fun moveSelectedToTrash(items: List<FileIndexEntity>) {
        viewModelScope.launch {
            var lastEntry: TrashEntryEntity? = null
            var count = 0
            items.forEach {
                val res = repo.moveToTrash(it)
                if (res.isSuccess) {
                    lastEntry = res.getOrNull()
                    count++
                }
            }
            clearSelections()
            _snackbarEvents.tryEmit(
                SnackbarEvent(
                    message = "Moved $count item(s) to Trash",
                    actionLabel = if (count == 1) "Undo" else null,
                    undoTrashEntry = if (count == 1) lastEntry else null
                )
            )
            loadFilesChunk(reset = true)
            scheduleSearch(saveRecent = false)
            loadCalendarDayFiles()
        }
    }

    fun undoTrash(entry: TrashEntryEntity) {
        viewModelScope.launch {
            when (val res = repo.restoreFromTrash(entry)) {
                is KronoRepository.RestoreResult.Success -> {
                    emitSnackbar("Restored ${entry.displayName}")
                    loadFilesChunk(reset = true)
                }
                is KronoRepository.RestoreResult.Conflict -> {
                    _restoreConflict.value = ConflictState(entry.id, entry.displayName, res.targetPath)
                }
                is KronoRepository.RestoreResult.Error -> emitSnackbar(res.message)
            }
        }
    }

    fun requestPermanentDelete(item: FileIndexEntity) {
        _deleteConfirmFile.value = item
    }

    fun dismissDeleteConfirm() {
        _deleteConfirmFile.value = null
    }

    fun confirmPermanentDeleteFile() {
        val target = _deleteConfirmFile.value ?: return
        _deleteConfirmFile.value = null
        viewModelScope.launch {
            when (val res = FileOperations.deleteWithRecovery(getApplication(), target.path, target.uriString)) {
                is FileOperations.DeleteResult.Success -> {
                    repo.moveToTrash(target).getOrNull()?.let { repo.deletePermanentlyFromTrash(it) }
                    emitSnackbar("Deleted permanently")
                    loadFilesChunk(reset = true)
                }
                is FileOperations.DeleteResult.NeedsConsent -> _recoverableConsentEvents.tryEmit(res.intentSender)
                is FileOperations.DeleteResult.Error -> emitSnackbar(res.message)
            }
        }
    }

    // Trash actions
    fun restoreTrashItem(entry: TrashEntryEntity, replace: Boolean = false, keepBoth: Boolean = false) {
        viewModelScope.launch {
            when (val res = repo.restoreFromTrash(entry, replace, keepBoth)) {
                is KronoRepository.RestoreResult.Success -> {
                    emitSnackbar("Restored ${entry.displayName}")
                    _restoreConflict.value = null
                }
                is KronoRepository.RestoreResult.Conflict -> {
                    _restoreConflict.value = ConflictState(entry.id, entry.displayName, res.targetPath)
                }
                is KronoRepository.RestoreResult.Error -> emitSnackbar(res.message)
            }
        }
    }

    fun resolveConflict(replace: Boolean, keepBoth: Boolean) {
        val conflict = _restoreConflict.value ?: return
        _restoreConflict.value = null
        val entry = trashItems.value.find { it.id == conflict.trashId } ?: return
        restoreTrashItem(entry, replace = replace, keepBoth = keepBoth)
    }

    fun dismissConflict() {
        _restoreConflict.value = null
    }

    fun deleteTrashItemPermanently(entry: TrashEntryEntity) {
        viewModelScope.launch {
            when (val res = repo.deletePermanentlyFromTrash(entry)) {
                is FileOperations.DeleteResult.Success -> emitSnackbar("Removed ${entry.displayName}")
                is FileOperations.DeleteResult.NeedsConsent -> _recoverableConsentEvents.tryEmit(res.intentSender)
                is FileOperations.DeleteResult.Error -> emitSnackbar(res.message)
            }
        }
    }

    fun restoreSelectedTrash() {
        val ids = _selectedTrashIds.value
        val targets = trashItems.value.filter { it.id in ids }
        viewModelScope.launch {
            targets.forEach { repo.restoreFromTrash(it) }
            clearSelections()
            emitSnackbar("Restored ${targets.size} item(s)")
        }
    }

    fun deleteSelectedTrashPermanently() {
        val ids = _selectedTrashIds.value
        val targets = trashItems.value.filter { it.id in ids }
        viewModelScope.launch {
            var removed = 0
            targets.forEach {
                when (val res = repo.deletePermanentlyFromTrash(it)) {
                    is FileOperations.DeleteResult.Success -> removed++
                    is FileOperations.DeleteResult.NeedsConsent -> _recoverableConsentEvents.tryEmit(res.intentSender)
                    is FileOperations.DeleteResult.Error -> {}
                }
            }
            clearSelections()
            emitSnackbar("Permanently removed $removed item(s)")
        }
    }

    fun emptyTrashAll() {
        viewModelScope.launch {
            val count = repo.emptyTrash()
            clearSelections()
            emitSnackbar("Trash emptied ($count item(s))")
        }
    }

    // DocStudio & Streaming Batch PDF Render
    fun queueForDocStudio(items: List<FileIndexEntity>, openStudio: Boolean = true) {
        val merged = (_docStudioQueue.value + items).distinctBy { it.path }
        _docStudioQueue.value = merged
        clearSelections()
        if (openStudio) navigateTo(KronoRoute.DocStudio)
        emitSnackbar("Queued ${items.size} file(s) in DocStudio")
    }

    fun removeFromDocStudioQueue(path: String) {
        _docStudioQueue.value = _docStudioQueue.value.filterNot { it.path == path }
    }

    fun moveDocStudioQueueItem(index: Int, delta: Int) {
        val list = _docStudioQueue.value.toMutableList()
        val target = index + delta
        if (index in list.indices && target in list.indices) {
            val tmp = list[index]
            list[index] = list[target]
            list[target] = tmp
            _docStudioQueue.value = list
        }
    }

    fun clearDocStudioQueue() {
        _docStudioQueue.value = emptyList()
    }

    fun startStreamingPdfRender(
        baseName: String,
        pageSize: PdfPageSize,
        landscape: Boolean,
        quality: PdfQuality
    ) {
        val sources = _docStudioQueue.value
        if (sources.isEmpty()) {
            emitSnackbar("Add files to the queue first")
            return
        }
        pdfJob?.cancel()
        pdfJob = viewModelScope.launch {
            _pdfProgress.value = PdfProgressState(isRunning = true, currentIndex = 0, totalCount = sources.size)
            val result = pdfEngine.renderBatchToPdf(
                sources = sources,
                desiredBaseName = baseName,
                pageSize = pageSize,
                landscape = landscape,
                quality = quality
            ) { idx, total, fileName ->
                _pdfProgress.value = PdfProgressState(
                    isRunning = true,
                    currentIndex = idx,
                    totalCount = total,
                    currentFileName = fileName
                )
            }
            _pdfProgress.value = PdfProgressState(isRunning = false)
            result.onSuccess { job ->
                repo.registerExportedFile(job)
                emitSnackbar("Saved ${job.outputName} to Documents/KronoFiles/")
            }.onFailure { err ->
                emitSnackbar(err.message ?: "PDF render failed")
            }
        }
    }

    fun cancelPdfRender() {
        pdfJob?.cancel()
        _pdfProgress.value = PdfProgressState(isRunning = false)
        emitSnackbar("PDF render cancelled")
    }

    fun exportComposedDocument(baseName: String, content: String, format: ExportFormat) {
        viewModelScope.launch {
            pdfEngine.exportComposedDocument(baseName, content, format)
                .onSuccess { job ->
                    repo.registerExportedFile(job)
                    emitSnackbar("Saved ${job.outputName}")
                }
                .onFailure { emitSnackbar(it.message ?: "Export failed") }
        }
    }

    // Drive Queue
    fun enqueueToDrive(items: List<FileIndexEntity>) {
        viewModelScope.launch {
            val added = driveEngine.enqueueFiles(items, prefsState.value.wifiOnlyDrive)
            clearSelections()
            emitSnackbar("Queued $added item(s) for Drive")
        }
    }

    fun pauseDriveQueue() {
        viewModelScope.launch { driveEngine.pauseAll() }
    }

    fun resumeDriveQueue() {
        viewModelScope.launch { driveEngine.resumeAll(prefsState.value.wifiOnlyDrive) }
    }

    fun retryDriveItem(id: Long) {
        viewModelScope.launch { driveEngine.retryItem(id, prefsState.value.wifiOnlyDrive) }
    }

    fun cancelDriveItem(id: Long) {
        viewModelScope.launch { driveEngine.cancelItem(id) }
    }

    fun removeDriveItem(id: Long) {
        viewModelScope.launch { driveEngine.removeItem(id) }
    }

    fun clearFinishedDriveItems() {
        viewModelScope.launch { driveEngine.clearFinished() }
    }

    // Settings & Diagnostics
    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch { prefs.setDarkTheme(dark) }
    }

    fun setHeavyAnimations(enabled: Boolean) {
        viewModelScope.launch { prefs.setHeavyAnimations(enabled) }
    }

    fun setWifiOnlyDrive(enabled: Boolean) {
        viewModelScope.launch { prefs.setWifiOnlyDrive(enabled) }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch { prefs.setLanguageCode(code) }
    }

    fun clearThumbCache() {
        ThumbnailLoader.clearCache()
        emitSnackbar("Thumbnail cache cleared")
    }

    fun clearIndexCache() {
        viewModelScope.launch {
            repo.clearIndexCache()
            _filesList.value = emptyList()
            _searchResults.value = emptyList()
            emitSnackbar("Room index cache cleared")
        }
    }

    fun exportDiagnosticReport() {
        val stats = storageStats.value
        val summary = "FileIndex=${stats.totalIndexed}, Trash=${stats.trashCount}, Exports=${stats.exportCount}, SyncQueue=${stats.syncCount}"
        val out = RuntimeGuard.exportReportFile(getApplication(), summary)
        FileOperations.shareFile(getApplication(), out.absolutePath, "", "text/plain")
    }

    fun copyLogs() {
        val text = logsFlow.value.joinToString("\n")
        FileOperations.copyToClipboard(getApplication(), "KronoFiles Logs", text)
        emitSnackbar("Logs copied to clipboard")
    }

    fun copyText(label: String, value: String) {
        FileOperations.copyToClipboard(getApplication(), label, value)
        emitSnackbar("Copied $label")
    }

    fun emitSnackbar(message: String) {
        _snackbarEvents.tryEmit(SnackbarEvent(message))
    }

    override fun onCleared() {
        pdfJob?.cancel()
        searchJob?.cancel()
        audioPollJob?.cancel()
        audioEngine.releasePlayer()
        super.onCleared()
    }
}
