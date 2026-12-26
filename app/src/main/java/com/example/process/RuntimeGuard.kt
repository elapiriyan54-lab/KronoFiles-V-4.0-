package com.example.process

import android.content.Context
import android.os.Build
import com.example.model.ExecutionMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * Offline-first runtime priority guard and local ring-buffer logger.
 * Never transmits telemetry or analytics externally.
 */
object RuntimeGuard {
    private const val MAX_LOG_LINES = 250
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    private val _executionMode = MutableStateFlow(ExecutionMode.Idle)
    val executionMode: StateFlow<ExecutionMode> = _executionMode.asStateFlow()

    private val logBuffer = ConcurrentLinkedDeque<String>()
    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val activeModes = linkedSetOf<ExecutionMode>()

    @Synchronized
    fun enterMode(mode: ExecutionMode) {
        if (mode == ExecutionMode.Idle) return
        activeModes.add(mode)
        _executionMode.value = pickHighestPriority()
    }

    @Synchronized
    fun exitMode(mode: ExecutionMode) {
        activeModes.remove(mode)
        _executionMode.value = pickHighestPriority()
    }

    private fun pickHighestPriority(): ExecutionMode = when {
        activeModes.contains(ExecutionMode.ExportingPdf) -> ExecutionMode.ExportingPdf
        activeModes.contains(ExecutionMode.PlayingMedia) -> ExecutionMode.PlayingMedia
        activeModes.contains(ExecutionMode.Scrolling) -> ExecutionMode.Scrolling
        activeModes.contains(ExecutionMode.Indexing) -> ExecutionMode.Indexing
        activeModes.contains(ExecutionMode.Syncing) -> ExecutionMode.Syncing
        else -> ExecutionMode.Idle
    }

    fun log(tag: String, message: String) {
        val stamp = synchronized(dateFmt) { dateFmt.format(Date()) }
        val line = "[$stamp] [$tag] $message"
        logBuffer.addLast(line)
        while (logBuffer.size > MAX_LOG_LINES) {
            logBuffer.pollFirst()
        }
        _logs.value = logBuffer.toList()
    }

    fun buildReportText(context: Context, dbSummary: String): String {
        val runtime = Runtime.getRuntime()
        val usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)
        val maxMb = runtime.maxMemory() / (1024L * 1024L)
        return buildString {
            appendLine("=== KronoFiles V 4.0 Offline Diagnostic Report ===")
            appendLine("Owner: Qubits (Mariyaseelan Ezhappiriyan)")
            appendLine("Timestamp: ${synchronized(dateFmt) { dateFmt.format(Date()) }}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("ExecutionMode: ${_executionMode.value.label}")
            appendLine("Heap Used / Max: ${usedMb} MB / ${maxMb} MB")
            appendLine("Package: ${context.packageName}")
            appendLine("Database Summary: $dbSummary")
            appendLine("--- Local Log Tail (${logBuffer.size} lines) ---")
            logBuffer.forEach { appendLine(it) }
        }
    }

    fun exportReportFile(context: Context, dbSummary: String): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "diagnostics")
        if (!dir.exists()) dir.mkdirs()
        val fileName = "kronofiles_v4_diag_${System.currentTimeMillis()}.txt"
        val outFile = File(dir, fileName)
        outFile.writeText(buildReportText(context, dbSummary))
        log("Diagnostics", "Exported offline report: ${outFile.name}")
        return outFile
    }
}
