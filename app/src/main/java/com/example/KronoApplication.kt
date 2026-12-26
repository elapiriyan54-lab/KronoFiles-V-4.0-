package com.example

import android.app.Application
import com.example.data.db.KronoDatabase
import com.example.data.prefs.KronoPreferences
import com.example.data.repo.KronoRepository
import com.example.output.DriveQueueEngine
import com.example.output.PdfRenderEngine
import com.example.process.AudioPlaybackEngine
import com.example.process.RuntimeGuard

class AppContainer(app: Application) {
    val database = KronoDatabase.getInstance(app)
    val preferences = KronoPreferences(app)
    val repository = KronoRepository(
        context = app,
        fileDao = database.fileIndexDao(),
        trashDao = database.trashDao(),
        exportDao = database.exportJobDao()
    )
    val pdfEngine = PdfRenderEngine(
        context = app,
        exportJobDao = database.exportJobDao()
    )
    val driveQueueEngine = DriveQueueEngine(
        context = app,
        syncQueueDao = database.syncQueueDao()
    )
    val audioDao = database.audioDao()
    val audioEngine = AudioPlaybackEngine(app)
}

class KronoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        RuntimeGuard.log("App", "KronoFiles V 4.0 initialized (Offline-First, Zero-Seed)")
    }
}
