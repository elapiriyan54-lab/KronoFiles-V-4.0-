package com.example

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.model.ExecutionMode
import com.example.model.KronoRoute
import com.example.model.RadialSlot
import com.example.process.AudioRepeatMode
import com.example.process.FileOperations
import com.example.process.RuntimeGuard
import com.example.process.ThumbnailLoader
import com.example.ui.KronoViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KronoFilesV4Test {

    private lateinit var viewModelStore: ViewModelStore

    @Before
    fun setUp() {
        viewModelStore = ViewModelStore()
    }

    @After
    fun tearDown() {
        // Explicit ViewModelStore cleanup to prevent coroutine/memory leaks between tests
        viewModelStore.clear()
        RuntimeGuard.exitMode(ExecutionMode.ExportingPdf)
        RuntimeGuard.exitMode(ExecutionMode.PlayingMedia)
        RuntimeGuard.exitMode(ExecutionMode.Scrolling)
        RuntimeGuard.exitMode(ExecutionMode.Indexing)
        RuntimeGuard.exitMode(ExecutionMode.Syncing)
    }

    @Test
    fun `radial overlay has exactly 6 unique slots and excludes Home and Files`() {
        val slots = RadialSlot.entries
        assertEquals(6, slots.size)
        val routes = slots.map { it.route }.toSet()
        assertEquals(6, routes.size)
        assertFalse("Home must not appear in radial menu", KronoRoute.Home in routes)
        assertFalse("Files must not appear in radial menu", KronoRoute.Files in routes)
        assertTrue(KronoRoute.DocStudio in routes)
        assertTrue(KronoRoute.Calendar in routes)
        assertTrue(KronoRoute.Drive in routes)
        assertTrue(KronoRoute.Trash in routes)
        assertTrue(KronoRoute.Diagnostics in routes)
        assertTrue(KronoRoute.About in routes)
    }

    @Test
    fun `execution mode enforces strict throttling priority`() {
        assertEquals(ExecutionMode.Idle, RuntimeGuard.executionMode.value)
        RuntimeGuard.enterMode(ExecutionMode.Syncing)
        assertEquals(ExecutionMode.Syncing, RuntimeGuard.executionMode.value)
        assertFalse(RuntimeGuard.executionMode.value.shouldThrottleThumbnails)

        RuntimeGuard.enterMode(ExecutionMode.Scrolling)
        assertEquals(ExecutionMode.Scrolling, RuntimeGuard.executionMode.value)
        assertTrue(RuntimeGuard.executionMode.value.shouldThrottleThumbnails)

        RuntimeGuard.enterMode(ExecutionMode.ExportingPdf)
        assertEquals(ExecutionMode.ExportingPdf, RuntimeGuard.executionMode.value)

        RuntimeGuard.exitMode(ExecutionMode.ExportingPdf)
        assertEquals(ExecutionMode.Scrolling, RuntimeGuard.executionMode.value)
    }

    @Test
    fun `inSampleSize downsamples large images safely`() {
        assertEquals(1, ThumbnailLoader.calculateInSampleSize(120, 120, 144, 144))
        assertTrue(ThumbnailLoader.calculateInSampleSize(4000, 3000, 144, 144) >= 8)
    }

    @Test
    fun `formatBytes and duplicate-safe naming work offline`() {
        assertEquals("0 B", FileOperations.formatBytes(0L))
        assertEquals("512 B", FileOperations.formatBytes(512L))
        assertEquals("1.0 KB", FileOperations.formatBytes(1024L))

        val tempDir = Files.createTempDirectory("krono_dup_test").toFile()
        try {
            val first = File(tempDir, "report.pdf").apply { writeText("one") }
            val safe = FileOperations.resolveDuplicateSafeFile(tempDir, first.name)
            assertEquals("report_(1).pdf", safe.name)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `version identity is KronoFiles V 4_0 and cold launch has zero dummy data`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertEquals("V 4.0", app.getString(R.string.brand_version))
        assertEquals("KronoFiles", app.getString(R.string.app_name))

        val vm = ViewModelProvider(
            viewModelStore,
            ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        )[KronoViewModel::class.java]

        assertTrue("Expected empty recents on zero-data cold launch", vm.recentFiles.value.isEmpty())
        assertTrue("Expected empty trash on zero-data cold launch", vm.trashItems.value.isEmpty())
        assertEquals(0, vm.storageStats.value.totalIndexed)
        assertEquals(KronoRoute.Home, vm.currentRoute.value)
    }

    @Test
    fun `audio player starts with zero seed tracks and cycles shuffle and repeat modes`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ViewModelProvider(
            viewModelStore,
            ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        )[KronoViewModel::class.java]

        assertFalse(vm.audioPlayerOpen.value)
        assertTrue(vm.audioQueueTracks.value.isEmpty())
        assertTrue(vm.audioPlaylists.value.isEmpty())
        assertEquals(0L, vm.selectedPlaylistId.value)
        assertFalse(vm.audioState.value.shuffleEnabled)
        assertEquals(AudioRepeatMode.Off, vm.audioState.value.repeatMode)

        vm.toggleAudioShuffle()
        assertTrue(vm.audioState.value.shuffleEnabled)

        vm.cycleAudioRepeat()
        assertEquals(AudioRepeatMode.All, vm.audioState.value.repeatMode)
        vm.cycleAudioRepeat()
        assertEquals(AudioRepeatMode.One, vm.audioState.value.repeatMode)
        vm.cycleAudioRepeat()
        assertEquals(AudioRepeatMode.Off, vm.audioState.value.repeatMode)
    }

    @Test
    fun `deleteWithRecovery clears absent orphan entry safely`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val missing = File(app.cacheDir, "does_not_exist_${System.nanoTime()}.tmp")
        val res = FileOperations.deleteWithRecovery(app, missing.absolutePath, "")
        assertTrue(res is FileOperations.DeleteResult.Success)
    }
}
