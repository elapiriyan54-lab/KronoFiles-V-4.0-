package com.example.ui

import android.app.Activity
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.KronoRoute
import com.example.process.FileOperations
import com.example.process.PermissionHelper
import com.example.ui.components.AudioPlayerSheet
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.FileDetailsDialog
import com.example.ui.components.FolderPickerDialog
import com.example.ui.components.InAppImageViewer
import com.example.ui.components.InAppPdfViewer
import com.example.ui.components.KronoPrismDock
import com.example.ui.components.KronoRadialOverlay
import com.example.ui.components.MediaPlayerDialog
import com.example.ui.components.RenameDialog
import com.example.ui.components.RestoreConflictDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.DocStudioScreen
import com.example.ui.screens.DriveScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.TrashScreen
import com.example.ui.theme.KronoFilesTheme
import com.example.ui.theme.kronoTokens
import java.util.Locale

@Composable
fun KronoAppShell(
    viewModel: KronoViewModel
) {
    val context = LocalContext.current
    val prefs by viewModel.prefsState.collectAsStateWithLifecycle()
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val radialOpen by viewModel.radialOpen.collectAsStateWithLifecycle()
    val permission by viewModel.permissionStatus.collectAsStateWithLifecycle()
    val executionMode by viewModel.executionMode.collectAsStateWithLifecycle()
    val stats by viewModel.storageStats.collectAsStateWithLifecycle()
    val recentFiles by viewModel.recentFiles.collectAsStateWithLifecycle()
    val filesList by viewModel.filesList.collectAsStateWithLifecycle()
    val filesCategory by viewModel.filesCategory.collectAsStateWithLifecycle()
    val filesSort by viewModel.filesSort.collectAsStateWithLifecycle()
    val filesGridView by viewModel.filesGridView.collectAsStateWithLifecycle()
    val selectedFileIds by viewModel.selectedFileIds.collectAsStateWithLifecycle()
    val selectedTrashIds by viewModel.selectedTrashIds.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchCategory by viewModel.searchCategory.collectAsStateWithLifecycle()
    val searchSort by viewModel.searchSort.collectAsStateWithLifecycle()
    val searchQuickFilter by viewModel.searchQuickFilter.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val searchLatencyMs by viewModel.searchLatencyMs.collectAsStateWithLifecycle()
    val trashItems by viewModel.trashItems.collectAsStateWithLifecycle()
    val docStudioQueue by viewModel.docStudioQueue.collectAsStateWithLifecycle()
    val exportJobs by viewModel.exportJobs.collectAsStateWithLifecycle()
    val pdfProgress by viewModel.pdfProgress.collectAsStateWithLifecycle()
    val syncQueue by viewModel.syncQueue.collectAsStateWithLifecycle()
    val logs by viewModel.logsFlow.collectAsStateWithLifecycle()
    val isIndexing by viewModel.isIndexing.collectAsStateWithLifecycle()
    val calYear by viewModel.calendarYear.collectAsStateWithLifecycle()
    val calMonth by viewModel.calendarMonth.collectAsStateWithLifecycle()
    val calDay by viewModel.calendarSelectedDay.collectAsStateWithLifecycle()
    val calDaysWithFiles by viewModel.calendarDaysWithFiles.collectAsStateWithLifecycle()
    val calDayFiles by viewModel.calendarDayFiles.collectAsStateWithLifecycle()

    val renameTarget by viewModel.renameTarget.collectAsStateWithLifecycle()
    val detailsTarget by viewModel.detailsTarget.collectAsStateWithLifecycle()
    val folderPicker by viewModel.folderPickerTargets.collectAsStateWithLifecycle()
    val knownFolders by viewModel.knownFolders.collectAsStateWithLifecycle()
    val deleteConfirmFile by viewModel.deleteConfirmFile.collectAsStateWithLifecycle()
    val restoreConflict by viewModel.restoreConflict.collectAsStateWithLifecycle()
    val mediaPlayerState by viewModel.mediaPlayerState.collectAsStateWithLifecycle()
    val imageViewerState by viewModel.imageViewerState.collectAsStateWithLifecycle()
    val pdfViewerState by viewModel.pdfViewerState.collectAsStateWithLifecycle()
    val audioPlayerOpen by viewModel.audioPlayerOpen.collectAsStateWithLifecycle()
    val audioState by viewModel.audioState.collectAsStateWithLifecycle()
    val audioPlaylists by viewModel.audioPlaylists.collectAsStateWithLifecycle()
    val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsStateWithLifecycle()
    val audioQueueTracks by viewModel.audioQueueTracks.collectAsStateWithLifecycle()
    val availableAudioFiles by viewModel.availableAudioFiles.collectAsStateWithLifecycle()
    val hasFullscreenOverlay = radialOpen || audioPlayerOpen || imageViewerState != null || pdfViewerState != null

    val snackbarHostState = remember { SnackbarHostState() }

    // WhatsApp-style runtime media permissions launcher
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissions()
    }

    // RecoverableSecurityException consent launcher (Android 10+)
    val consentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.emitSnackbar("Consent granted — retry delete")
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { event ->
            val res = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) {
                event.undoTrashEntry?.let { viewModel.undoTrash(it) }
                event.undoAudioTrack?.let { viewModel.undoRemoveTrack(it) }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.recoverableConsentEvents.collect { sender ->
            consentLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    // Back handling for secondary / non-Home routes
    if (!hasFullscreenOverlay && currentRoute != KronoRoute.Home) {
        BackHandler {
            if (selectedFileIds.isNotEmpty() || selectedTrashIds.isNotEmpty()) {
                viewModel.clearSelections()
            } else {
                viewModel.navigateTo(KronoRoute.Home)
            }
        }
    }

    val localizedContext = remember(context, prefs.languageCode) {
        val locale = Locale(prefs.languageCode)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        context.createConfigurationContext(config)
    }

    val requestMediaPermissions: () -> Unit = {
        mediaPermissionLauncher.launch(PermissionHelper.requiredMediaPermissions())
    }
    val openAllFilesAccess: () -> Unit = {
        try {
            context.startActivity(PermissionHelper.createAllFilesAccessIntent(context))
        } catch (_: Throwable) {
            context.startActivity(PermissionHelper.createAppDetailsIntent(context))
        }
    }
    val openAppSettings: () -> Unit = {
        context.startActivity(PermissionHelper.createAppDetailsIntent(context))
    }

    CompositionLocalProvider(LocalContext provides localizedContext) {
        KronoFilesTheme(
            darkTheme = prefs.isDarkTheme,
            languageCode = prefs.languageCode
        ) {
            val tokens = kronoTokens
            val allowHeavy = prefs.allowHeavyAnimations && !executionMode.shouldThrottleThumbnails

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tokens.bg)
            ) {
                // 1. Content area ONLY glides directionally; Static PRISM Dock stays locked outside!
                AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = {
                        val ms = if (allowHeavy) 320 else 100
                        val initialIdx = dockRouteIndex(initialState)
                        val targetIdx = dockRouteIndex(targetState)
                        val direction = if (targetIdx >= initialIdx) 1 else -1
                        if (allowHeavy) {
                            (slideInHorizontally(
                                animationSpec = tween(ms, easing = FastOutSlowInEasing)
                            ) { fullWidth -> (fullWidth / 5) * direction } + fadeIn(tween(ms, easing = FastOutSlowInEasing)))
                                .togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = tween(ms, easing = FastOutSlowInEasing)
                                    ) { fullWidth -> -(fullWidth / 7) * direction } + fadeOut(tween((ms * 0.72f).toInt()))
                                )
                        } else {
                            fadeIn(tween(ms)).togetherWith(fadeOut(tween(ms)))
                        }
                    },
                    label = "kronoRouteContentSwap"
                ) { route ->
                    when (route) {
                        KronoRoute.Home -> HomeScreen(
                            stats = stats,
                            recentFiles = recentFiles,
                            permission = permission,
                            executionMode = executionMode,
                            isIndexing = isIndexing,
                            isDarkTheme = prefs.isDarkTheme,
                            pdfProgress = pdfProgress,
                            onToggleTheme = { viewModel.setDarkTheme(!prefs.isDarkTheme) },
                            onRequestMediaPermissions = requestMediaPermissions,
                            onOpenAllFilesAccess = openAllFilesAccess,
                            onOpenAppSettings = openAppSettings,
                            onScanNow = viewModel::triggerIndexStorage,
                            onNavigate = viewModel::navigateTo,
                            onOpenCategory = viewModel::openFilesCategory,
                            onCancelPdf = viewModel::cancelPdfRender,
                            onOpenFile = { viewModel.openItem(it, recentFiles) },
                            onShareFile = viewModel::shareItem,
                            onRenameFile = viewModel::requestRename,
                            onMoveFile = { viewModel.requestMoveOrCopy(listOf(it), isMove = true) },
                            onCopyFile = { viewModel.requestMoveOrCopy(listOf(it), isMove = false) },
                            onPdfRenderFile = { viewModel.queueForDocStudio(listOf(it)) },
                            onDriveFile = { viewModel.enqueueToDrive(listOf(it)) },
                            onTrashFile = viewModel::moveItemToTrash,
                            onDeletePermFile = viewModel::requestPermanentDelete,
                            onDetailsFile = viewModel::requestDetails
                        )

                        KronoRoute.Files -> FilesScreen(
                            files = filesList,
                            category = filesCategory,
                            sortMode = filesSort,
                            isGridView = filesGridView,
                            selectedIds = selectedFileIds,
                            permission = permission,
                            executionMode = executionMode,
                            pdfProgress = pdfProgress,
                            onCategorySelect = viewModel::setFilesCategory,
                            onSortSelect = viewModel::setFilesSort,
                            onToggleViewMode = viewModel::toggleFilesViewMode,
                            onLoadMore = { viewModel.loadFilesChunk(reset = false) },
                            onScanNow = viewModel::triggerIndexStorage,
                            onRequestMediaPermissions = requestMediaPermissions,
                            onOpenAllFilesAccess = openAllFilesAccess,
                            onOpenAppSettings = openAppSettings,
                            onToggleSelect = viewModel::toggleFileSelection,
                            onSelectAll = { viewModel.selectAllVisibleFiles(filesList) },
                            onClearSelection = viewModel::clearSelections,
                            onBatchPdfRender = {
                                viewModel.queueForDocStudio(filesList.filter { it.id in selectedFileIds })
                            },
                            onBatchMove = {
                                viewModel.requestMoveOrCopy(filesList.filter { it.id in selectedFileIds }, isMove = true)
                            },
                            onBatchCopy = {
                                viewModel.requestMoveOrCopy(filesList.filter { it.id in selectedFileIds }, isMove = false)
                            },
                            onBatchShare = {
                                viewModel.shareSelected(filesList.filter { it.id in selectedFileIds })
                            },
                            onBatchDrive = {
                                viewModel.enqueueToDrive(filesList.filter { it.id in selectedFileIds })
                            },
                            onBatchTrash = {
                                viewModel.moveSelectedToTrash(filesList.filter { it.id in selectedFileIds })
                            },
                            onCancelPdf = viewModel::cancelPdfRender,
                            onOpenFile = { viewModel.openItem(it, filesList) },
                            onShareFile = viewModel::shareItem,
                            onRenameFile = viewModel::requestRename,
                            onMoveFile = { viewModel.requestMoveOrCopy(listOf(it), isMove = true) },
                            onCopyFile = { viewModel.requestMoveOrCopy(listOf(it), isMove = false) },
                            onPdfRenderFile = { viewModel.queueForDocStudio(listOf(it)) },
                            onDriveFile = { viewModel.enqueueToDrive(listOf(it)) },
                            onTrashFile = viewModel::moveItemToTrash,
                            onDeletePermFile = viewModel::requestPermanentDelete,
                            onDetailsFile = viewModel::requestDetails
                        )

                        KronoRoute.Search -> SearchScreen(
                            query = searchQuery,
                            category = searchCategory,
                            sortMode = searchSort,
                            quickFilter = searchQuickFilter,
                            results = searchResults,
                            recentSearches = prefs.recentSearches,
                            latencyMs = searchLatencyMs,
                            selectedIds = selectedFileIds,
                            permission = permission,
                            executionMode = executionMode,
                            onQueryChange = viewModel::onSearchQueryChange,
                            onCategorySelect = viewModel::setSearchCategory,
                            onSortSelect = viewModel::setSearchSort,
                            onQuickFilterSelect = viewModel::setSearchQuickFilter,
                            onApplyRecent = viewModel::applyRecentSearch,
                            onRemoveRecent = viewModel::removeRecentSearch,
                            onClearAllRecent = viewModel::clearRecentSearches,
                            onRequestMediaPermissions = requestMediaPermissions,
                            onOpenAllFilesAccess = openAllFilesAccess,
                            onOpenAppSettings = openAppSettings,
                            onNavigateDiagnostics = { viewModel.navigateTo(KronoRoute.Diagnostics) },
                            onToggleSelect = viewModel::toggleFileSelection,
                            onSelectAll = { viewModel.selectAllVisibleFiles(searchResults) },
                            onClearSelection = viewModel::clearSelections,
                            onBatchPdfRender = {
                                viewModel.queueForDocStudio(searchResults.filter { it.id in selectedFileIds })
                            },
                            onBatchMove = {
                                viewModel.requestMoveOrCopy(searchResults.filter { it.id in selectedFileIds }, isMove = true)
                            },
                            onBatchCopy = {
                                viewModel.requestMoveOrCopy(searchResults.filter { it.id in selectedFileIds }, isMove = false)
                            },
                            onBatchShare = {
                                viewModel.shareSelected(searchResults.filter { it.id in selectedFileIds })
                            },
                            onBatchDrive = {
                                viewModel.enqueueToDrive(searchResults.filter { it.id in selectedFileIds })
                            },
                            onBatchTrash = {
                                viewModel.moveSelectedToTrash(searchResults.filter { it.id in selectedFileIds })
                            },
                            onOpenFile = { viewModel.openItem(it, searchResults) },
                            onShareFile = viewModel::shareItem,
                            onRenameFile = viewModel::requestRename,
                            onMoveFile = { viewModel.requestMoveOrCopy(listOf(it), isMove = true) },
                            onCopyFile = { viewModel.requestMoveOrCopy(listOf(it), isMove = false) },
                            onPdfRenderFile = { viewModel.queueForDocStudio(listOf(it)) },
                            onDriveFile = { viewModel.enqueueToDrive(listOf(it)) },
                            onTrashFile = viewModel::moveItemToTrash,
                            onDeletePermFile = viewModel::requestPermanentDelete,
                            onDetailsFile = viewModel::requestDetails
                        )

                        KronoRoute.Trash -> TrashScreen(
                            items = trashItems,
                            selectedIds = selectedTrashIds,
                            onToggleSelect = viewModel::toggleTrashSelection,
                            onSelectAll = viewModel::selectAllTrash,
                            onClearSelection = viewModel::clearSelections,
                            onRestoreSingle = { viewModel.restoreTrashItem(it) },
                            onDeleteSinglePermanently = viewModel::deleteTrashItemPermanently,
                            onRestoreSelected = viewModel::restoreSelectedTrash,
                            onDeleteSelectedPermanently = viewModel::deleteSelectedTrashPermanently,
                            onEmptyTrash = viewModel::emptyTrashAll
                        )

                        KronoRoute.DocStudio -> DocStudioScreen(
                            queue = docStudioQueue,
                            exportJobs = exportJobs,
                            progress = pdfProgress,
                            onAddFromFiles = { viewModel.navigateTo(KronoRoute.Files) },
                            onMoveQueueItem = viewModel::moveDocStudioQueueItem,
                            onRemoveQueueItem = viewModel::removeFromDocStudioQueue,
                            onClearQueue = viewModel::clearDocStudioQueue,
                            onStartPdfRender = viewModel::startStreamingPdfRender,
                            onCancelPdf = viewModel::cancelPdfRender,
                            onExportComposed = viewModel::exportComposedDocument
                        )

                        KronoRoute.Calendar -> CalendarScreen(
                            year = calYear,
                            month = calMonth,
                            selectedDay = calDay,
                            daysWithFiles = calDaysWithFiles,
                            dayFiles = calDayFiles,
                            selectedIds = selectedFileIds,
                            permission = permission,
                            executionMode = executionMode,
                            onShiftMonth = viewModel::shiftCalendarMonth,
                            onJumpToday = viewModel::jumpCalendarToday,
                            onSelectDay = viewModel::selectCalendarDay,
                            onRequestMediaPermissions = requestMediaPermissions,
                            onOpenAllFilesAccess = openAllFilesAccess,
                            onOpenAppSettings = openAppSettings,
                            onToggleSelect = viewModel::toggleFileSelection,
                            onSelectAll = { viewModel.selectAllVisibleFiles(calDayFiles) },
                            onClearSelection = viewModel::clearSelections,
                            onBatchPdfRender = {
                                viewModel.queueForDocStudio(calDayFiles.filter { it.id in selectedFileIds })
                            },
                            onBatchMove = {
                                viewModel.requestMoveOrCopy(calDayFiles.filter { it.id in selectedFileIds }, isMove = true)
                            },
                            onBatchCopy = {
                                viewModel.requestMoveOrCopy(calDayFiles.filter { it.id in selectedFileIds }, isMove = false)
                            },
                            onBatchShare = {
                                viewModel.shareSelected(calDayFiles.filter { it.id in selectedFileIds })
                            },
                            onBatchDrive = {
                                viewModel.enqueueToDrive(calDayFiles.filter { it.id in selectedFileIds })
                            },
                            onBatchTrash = {
                                viewModel.moveSelectedToTrash(calDayFiles.filter { it.id in selectedFileIds })
                            },
                            onOpenFile = { viewModel.openItem(it, calDayFiles) },
                            onShareFile = viewModel::shareItem,
                            onRenameFile = viewModel::requestRename,
                            onMoveFile = { viewModel.requestMoveOrCopy(listOf(it), isMove = true) },
                            onCopyFile = { viewModel.requestMoveOrCopy(listOf(it), isMove = false) },
                            onPdfRenderFile = { viewModel.queueForDocStudio(listOf(it)) },
                            onDriveFile = { viewModel.enqueueToDrive(listOf(it)) },
                            onTrashFile = viewModel::moveItemToTrash,
                            onDeletePermFile = viewModel::requestPermanentDelete,
                            onDetailsFile = viewModel::requestDetails
                        )

                        KronoRoute.Drive -> DriveScreen(
                            queue = syncQueue,
                            wifiOnly = prefs.wifiOnlyDrive,
                            onToggleWifiOnly = viewModel::setWifiOnlyDrive,
                            onPauseAll = viewModel::pauseDriveQueue,
                            onResumeAll = viewModel::resumeDriveQueue,
                            onRetryItem = viewModel::retryDriveItem,
                            onCancelItem = viewModel::cancelDriveItem,
                            onRemoveItem = viewModel::removeDriveItem,
                            onClearFinished = viewModel::clearFinishedDriveItems,
                            onOpenDiagnostics = { viewModel.navigateTo(KronoRoute.Diagnostics) }
                        )

                        KronoRoute.Diagnostics -> DiagnosticsScreen(
                            executionMode = executionMode,
                            prefs = prefs,
                            permission = permission,
                            stats = stats,
                            logs = logs,
                            onToggleDarkTheme = viewModel::setDarkTheme,
                            onToggleHeavyAnim = viewModel::setHeavyAnimations,
                            onLanguageChange = viewModel::setLanguageCode,
                            onReindex = viewModel::triggerIndexStorage,
                            onClearThumbCache = viewModel::clearThumbCache,
                            onClearIndexCache = viewModel::clearIndexCache,
                            onCopyLogs = viewModel::copyLogs,
                            onExportReport = viewModel::exportDiagnosticReport
                        )

                        KronoRoute.About -> AboutScreen(
                            onCopyContact = viewModel::copyText,
                            onShareContact = {
                                val card = buildString {
                                    appendLine("KronoFiles V 4.0")
                                    appendLine("Qubits (Software & Hardware Solutions)")
                                    appendLine("Founder / Developer: Mariyaseelan Ezhappiriyan")
                                    appendLine("Address: Barathipuram, Kilinochchi, Northern Province, Sri Lanka")
                                    appendLine("Website: https://qubit.gt.tc")
                                    appendLine("Email: qubit.lanka.it@gmail.com")
                                    appendLine("Phone: 0788711637")
                                }
                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_TEXT, card)
                                }
                                context.startActivity(
                                    android.content.Intent.createChooser(intent, "Share Qubits Contact")
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            },
                            onOpenDiagnostics = { viewModel.navigateTo(KronoRoute.Diagnostics) }
                        )
                    }
                }

                // 2. Static PRISM Bottom Dock (slides down ONLY when Radial or Audio sheet opens)
                KronoPrismDock(
                    currentRoute = currentRoute,
                    visible = !hasFullscreenOverlay,
                    allowHeavyAnimations = prefs.allowHeavyAnimations,
                    onNavigate = viewModel::navigateTo,
                    onOpenRadial = { viewModel.setRadialOpen(true) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                // 3. 6-Slot 360° Radial Overlay (excludes Home & Files)
                KronoRadialOverlay(
                    visible = radialOpen,
                    allowHeavyAnimations = prefs.allowHeavyAnimations,
                    onSelect = viewModel::navigateTo,
                    onDismiss = { viewModel.setRadialOpen(false) }
                )

                // 4. Native Offline Audio Player Overlay Sheet (never a separate route)
                AnimatedVisibility(
                    visible = audioPlayerOpen,
                    enter = slideInVertically(tween(if (allowHeavy) 280 else 100)) { it / 2 } + fadeIn(tween(180)),
                    exit = slideOutVertically(tween(if (allowHeavy) 240 else 80)) { it / 2 } + fadeOut(tween(150))
                ) {
                    AudioPlayerSheet(
                        state = audioState,
                        playlists = audioPlaylists,
                        selectedPlaylistId = selectedPlaylistId,
                        queueTracks = audioQueueTracks,
                        availableAudioFiles = availableAudioFiles,
                        allowHeavyAnimations = allowHeavy,
                        onClose = viewModel::closeAudioPlayer,
                        onPauseForBackground = viewModel::pauseAudioForBackground,
                        onTogglePlayPause = viewModel::toggleAudioPlayPause,
                        onSeek = viewModel::seekAudio,
                        onNext = { viewModel.playNextAudioTrack(fromAutoComplete = false) },
                        onPrev = viewModel::playPrevAudioTrack,
                        onRetryCurrent = viewModel::retryCurrentAudioTrack,
                        onToggleShuffle = viewModel::toggleAudioShuffle,
                        onCycleRepeat = viewModel::cycleAudioRepeat,
                        onOpenExternal = viewModel::openCurrentAudioExternal,
                        onOpenDiagnostics = {
                            viewModel.closeAudioPlayer()
                            viewModel.navigateTo(KronoRoute.Diagnostics)
                        },
                        onSelectPlaylist = viewModel::selectPlaylist,
                        onCreatePlaylist = viewModel::createPlaylist,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onMovePlaylist = viewModel::movePlaylist,
                        onPlayTrack = viewModel::playQueueTrack,
                        onAddAudioFile = viewModel::addAudioFileToCurrentPlaylist,
                        onRemoveTrack = viewModel::removeTrackFromQueue,
                        onMoveTrack = viewModel::moveQueueTrack
                    )
                }

                // 5. Built-in In-App Image Viewer (never launches external chooser by default)
                imageViewerState?.let { viewer ->
                    InAppImageViewer(
                        state = viewer,
                        onDismiss = viewModel::dismissImageViewer,
                        onShare = viewModel::shareItem,
                        onTrash = viewModel::moveItemToTrash,
                        onDetails = viewModel::requestDetails,
                        onOpenExternal = viewModel::openExternalExplicit
                    )
                }

                // 6. Built-in Native PdfRenderer Viewer (never launches external chooser by default)
                pdfViewerState?.let { viewer ->
                    InAppPdfViewer(
                        item = viewer.item,
                        onDismiss = viewModel::dismissPdfViewer,
                        onShare = viewModel::shareItem,
                        onTrash = viewModel::moveItemToTrash,
                        onOpenExternal = viewModel::openExternalExplicit
                    )
                }

                // Snackbar positioned cleanly above static dock (or sheet controls when an overlay is open)
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            bottom = if (audioPlayerOpen || imageViewerState != null || pdfViewerState != null) 76.dp else 96.dp,
                            start = 16.dp,
                            end = 16.dp
                        )
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = tokens.surface,
                        contentColor = tokens.textPrimary,
                        actionColor = tokens.accent
                    )
                }

                // Modal Dialogs
                renameTarget?.let { target ->
                    RenameDialog(
                        item = target,
                        onConfirm = viewModel::confirmRename,
                        onDismiss = viewModel::dismissRename
                    )
                }

                detailsTarget?.let { target ->
                    FileDetailsDialog(
                        item = target,
                        onDismiss = viewModel::dismissDetails
                    )
                }

                folderPicker?.let { (_, isMove) ->
                    FolderPickerDialog(
                        title = if (isMove) "Move to…" else "Copy to…",
                        folders = knownFolders,
                        onPick = viewModel::confirmMoveOrCopy,
                        onDismiss = viewModel::dismissFolderPicker
                    )
                }

                deleteConfirmFile?.let { target ->
                    DeleteConfirmDialog(
                        message = "Permanently delete \"${target.displayName}\" (${FileOperations.formatBytes(target.sizeBytes)})? This cannot be undone.",
                        onConfirm = viewModel::confirmPermanentDeleteFile,
                        onDismiss = viewModel::dismissDeleteConfirm
                    )
                }

                restoreConflict?.let { conflict ->
                    RestoreConflictDialog(
                        conflict = conflict,
                        onKeepBoth = { viewModel.resolveConflict(replace = false, keepBoth = true) },
                        onReplace = { viewModel.resolveConflict(replace = true, keepBoth = false) },
                        onDismiss = viewModel::dismissConflict
                    )
                }

                mediaPlayerState?.let { player ->
                    MediaPlayerDialog(
                        state = player,
                        onOpenExternal = {
                            FileOperations.openExternal(context, player.path, player.uriString, player.mimeType)
                        },
                        onDismiss = viewModel::dismissMediaPlayer
                    )
                }
            }
        }
    }
}

private fun dockRouteIndex(route: KronoRoute): Int = when (route) {
    KronoRoute.Home -> 0
    KronoRoute.Files -> 1
    KronoRoute.Search -> 2
    KronoRoute.Trash -> 3
    KronoRoute.DocStudio -> 4
    KronoRoute.Calendar -> 5
    KronoRoute.Drive -> 6
    KronoRoute.Diagnostics -> 7
    KronoRoute.About -> 8
}
