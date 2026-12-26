package com.example.output

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.db.ExportJobDao
import com.example.data.db.ExportJobEntity
import com.example.data.db.FileIndexEntity
import com.example.model.ExecutionMode
import com.example.model.ExportFormat
import com.example.model.PdfPageSize
import com.example.model.PdfQuality
import com.example.process.FileOperations
import com.example.process.RuntimeGuard
import com.example.process.ThumbnailLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Streaming native Android PdfDocument render engine & text/data exporter.
 * Processes ONE image at a time (inSampleSize -> draw -> recycle -> next) on Dispatchers.IO
 * so heap memory stays flat and the UI never freezes or hits OOM.
 */
class PdfRenderEngine(
    private val context: Context,
    private val exportJobDao: ExportJobDao
) {

    suspend fun renderBatchToPdf(
        sources: List<FileIndexEntity>,
        desiredBaseName: String,
        pageSize: PdfPageSize,
        landscape: Boolean,
        quality: PdfQuality,
        onProgress: (index: Int, total: Int, fileName: String) -> Unit
    ): Result<ExportJobEntity> = withContext(Dispatchers.IO) {
        if (sources.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No source files selected"))
        }
        if (FileOperations.hasLowStorageGuard(12L * 1024L * 1024L)) {
            return@withContext Result.failure(IllegalStateException("Low storage space (< 12 MB free)"))
        }

        RuntimeGuard.enterMode(ExecutionMode.ExportingPdf)
        val outDir = FileOperations.getExportDirectory()
        val rawName = desiredBaseName.trim().ifEmpty { "KronoFiles_${System.currentTimeMillis()}" }
        val fileName = if (rawName.lowercase().endsWith(".pdf")) rawName else "$rawName.pdf"
        val outFile = FileOperations.resolveDuplicateSafeFile(outDir, fileName)
        val pdf = PdfDocument()

        try {
            val total = sources.size
            val bgPaint = Paint().apply { color = Color.WHITE }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 12f
            }

            sources.forEachIndexed { idx, source ->
                currentCoroutineContext().ensureActive()
                onProgress(idx + 1, total, source.displayName)

                if (source.category == "Images") {
                    val bitmap = decodeSingleImage(source.path, source.uriString, quality.maxDimPx)
                    if (bitmap != null) {
                        val (pw, ph) = computePageDimensions(pageSize, landscape, bitmap.width, bitmap.height)
                        val pageInfo = PdfDocument.PageInfo.Builder(pw, ph, idx + 1).create()
                        val page = pdf.startPage(pageInfo)
                        drawBitmapOnPage(page.canvas, bitmap, pw, ph, bgPaint)
                        pdf.finishPage(page)
                        bitmap.recycle()
                    } else {
                        writeFallbackTextPage(pdf, idx + 1, pageSize, landscape, source, "Image could not be decoded.", textPaint, bgPaint)
                    }
                } else {
                    val previewText = readSafeTextSnippet(source.path, source.uriString)
                    writeFallbackTextPage(pdf, idx + 1, pageSize, landscape, source, previewText, textPaint, bgPaint)
                }
            }

            currentCoroutineContext().ensureActive()
            FileOutputStream(outFile).use { fos ->
                pdf.writeTo(fos)
                fos.flush()
            }
            pdf.close()

            FileOperations.scanFile(context, outFile)
            val entity = ExportJobEntity(
                outputName = outFile.name,
                outputPath = outFile.absolutePath,
                format = ExportFormat.Pdf.label,
                sourceCount = total,
                outputBytes = outFile.length(),
                status = "COMPLETED"
            )
            val id = exportJobDao.insert(entity)
            RuntimeGuard.log("PdfRender", "Completed ${outFile.name} ($total pages, ${FileOperations.formatBytes(outFile.length())})")
            Result.success(entity.copy(id = id))
        } catch (ce: kotlinx.coroutines.CancellationException) {
            try { pdf.close() } catch (_: Throwable) {}
            if (outFile.exists()) outFile.delete()
            exportJobDao.insert(
                ExportJobEntity(
                    outputName = outFile.name,
                    outputPath = "",
                    format = ExportFormat.Pdf.label,
                    sourceCount = sources.size,
                    outputBytes = 0L,
                    status = "CANCELLED",
                    errorMessage = "Cancelled by user"
                )
            )
            RuntimeGuard.log("PdfRender", "Cancelled export ${outFile.name}")
            throw ce
        } catch (t: Throwable) {
            try { pdf.close() } catch (_: Throwable) {}
            if (outFile.exists()) outFile.delete()
            exportJobDao.insert(
                ExportJobEntity(
                    outputName = outFile.name,
                    outputPath = "",
                    format = ExportFormat.Pdf.label,
                    sourceCount = sources.size,
                    outputBytes = 0L,
                    status = "FAILED",
                    errorMessage = t.message
                )
            )
            RuntimeGuard.log("PdfRender", "Failed: ${t.message}")
            Result.failure(t)
        } finally {
            RuntimeGuard.exitMode(ExecutionMode.ExportingPdf)
        }
    }

    suspend fun exportComposedDocument(
        baseName: String,
        content: String,
        format: ExportFormat
    ): Result<ExportJobEntity> = withContext(Dispatchers.IO) {
        if (FileOperations.hasLowStorageGuard(4L * 1024L * 1024L)) {
            return@withContext Result.failure(IllegalStateException("Low storage space (< 4 MB free)"))
        }
        val outDir = FileOperations.getExportDirectory()
        val cleanBase = baseName.trim().ifEmpty { "krono_doc_${System.currentTimeMillis()}" }
        val fileName = if (cleanBase.lowercase().endsWith(".${format.ext}")) cleanBase else "$cleanBase.${format.ext}"
        val outFile = FileOperations.resolveDuplicateSafeFile(outDir, fileName)

        RuntimeGuard.enterMode(ExecutionMode.ExportingPdf)
        try {
            if (format == ExportFormat.Pdf) {
                val pdf = PdfDocument()
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(PdfPageSize.A4.widthPt, PdfPageSize.A4.heightPt, 1).create()
                    val lines = content.ifBlank { " " }.lines()
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#0F172A")
                        textSize = 11f
                    }
                    val bg = Paint().apply { color = Color.WHITE }
                    var page = pdf.startPage(pageInfo)
                    page.canvas.drawRect(0f, 0f, pageInfo.pageWidth.toFloat(), pageInfo.pageHeight.toFloat(), bg)
                    var y = 48f
                    val maxLineChars = 76
                    var pageNum = 1
                    lines.forEach { rawLine ->
                        val chunks = if (rawLine.isEmpty()) listOf("") else rawLine.chunked(maxLineChars)
                        chunks.forEach { chunk ->
                            if (y > pageInfo.pageHeight - 48f) {
                                pdf.finishPage(page)
                                pageNum++
                                val nextInfo = PdfDocument.PageInfo.Builder(PdfPageSize.A4.widthPt, PdfPageSize.A4.heightPt, pageNum).create()
                                page = pdf.startPage(nextInfo)
                                page.canvas.drawRect(0f, 0f, nextInfo.pageWidth.toFloat(), nextInfo.pageHeight.toFloat(), bg)
                                y = 48f
                            }
                            page.canvas.drawText(chunk, 36f, y, paint)
                            y += 16f
                        }
                    }
                    pdf.finishPage(page)
                    FileOutputStream(outFile).use { pdf.writeTo(it) }
                } finally {
                    try { pdf.close() } catch (_: Throwable) {}
                }
            } else {
                outFile.writeText(content)
            }

            FileOperations.scanFile(context, outFile)
            val entity = ExportJobEntity(
                outputName = outFile.name,
                outputPath = outFile.absolutePath,
                format = format.label,
                sourceCount = 1,
                outputBytes = outFile.length(),
                status = "COMPLETED"
            )
            val id = exportJobDao.insert(entity)
            RuntimeGuard.log("DocExport", "Saved ${outFile.name} (${FileOperations.formatBytes(outFile.length())})")
            Result.success(entity.copy(id = id))
        } catch (t: Throwable) {
            if (outFile.exists()) outFile.delete()
            RuntimeGuard.log("DocExport", "Failed: ${t.message}")
            Result.failure(t)
        } finally {
            RuntimeGuard.exitMode(ExecutionMode.ExportingPdf)
        }
    }

    private fun decodeSingleImage(path: String, uriString: String, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val file = File(path)
            if (file.exists() && file.canRead()) {
                BitmapFactory.decodeFile(path, bounds)
                val sample = ThumbnailLoader.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim, maxDim)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(path, opts)
            } else if (uriString.isNotBlank()) {
                val uri = Uri.parse(uriString)
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val sample = ThumbnailLoader.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDim, maxDim)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else null
        } catch (_: Throwable) {
            null
        }
    }

    private fun computePageDimensions(
        pageSize: PdfPageSize,
        landscape: Boolean,
        bmpW: Int,
        bmpH: Int
    ): Pair<Int, Int> {
        if (pageSize == PdfPageSize.FitImage) {
            val maxSide = 842f
            val scale = min(maxSide / bmpW.coerceAtLeast(1), maxSide / bmpH.coerceAtLeast(1))
            val w = (bmpW * scale).toInt().coerceIn(200, 1400)
            val h = (bmpH * scale).toInt().coerceIn(200, 1400)
            return w to h
        }
        return if (landscape) pageSize.heightPt to pageSize.widthPt
        else pageSize.widthPt to pageSize.heightPt
    }

    private fun drawBitmapOnPage(
        canvas: Canvas,
        bitmap: Bitmap,
        pageW: Int,
        pageH: Int,
        bgPaint: Paint
    ) {
        canvas.drawRect(0f, 0f, pageW.toFloat(), pageH.toFloat(), bgPaint)
        val margin = 18f
        val availW = (pageW - margin * 2).coerceAtLeast(1f)
        val availH = (pageH - margin * 2).coerceAtLeast(1f)
        val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = (pageW - drawW) / 2f
        val top = (pageH - drawH) / 2f
        canvas.drawBitmap(bitmap, null, RectF(left, top, left + drawW, top + drawH), null)
    }

    private fun writeFallbackTextPage(
        pdf: PdfDocument,
        pageNumber: Int,
        pageSize: PdfPageSize,
        landscape: Boolean,
        source: FileIndexEntity,
        body: String,
        textPaint: Paint,
        bgPaint: Paint
    ) {
        val (pw, ph) = computePageDimensions(
            if (pageSize == PdfPageSize.FitImage) PdfPageSize.A4 else pageSize,
            landscape,
            595,
            842
        )
        val pageInfo = PdfDocument.PageInfo.Builder(pw, ph, pageNumber).create()
        val page = pdf.startPage(pageInfo)
        val c = page.canvas
        c.drawRect(0f, 0f, pw.toFloat(), ph.toFloat(), bgPaint)
        val titlePaint = Paint(textPaint).apply {
            textSize = 15f
            isFakeBoldText = true
        }
        c.drawText(source.displayName, 36f, 52f, titlePaint)
        c.drawText("${source.category} • ${FileOperations.formatBytes(source.sizeBytes)}", 36f, 74f, textPaint)
        var y = 108f
        body.lines().take(36).forEach { line ->
            if (y < ph - 40f) {
                c.drawText(line.take(78), 36f, y, textPaint)
                y += 17f
            }
        }
        pdf.finishPage(page)
    }

    private fun readSafeTextSnippet(path: String, uriString: String): String {
        return try {
            val file = File(path)
            if (file.exists() && file.canRead() && file.length() < 512 * 1024) {
                file.bufferedReader().use { it.readLines().take(34).joinToString("\n") }
            } else if (uriString.isNotBlank()) {
                context.contentResolver.openInputStream(Uri.parse(uriString))?.bufferedReader()
                    ?.use { it.readLines().take(34).joinToString("\n") } ?: "Binary or non-text document reference."
            } else "Document reference."
        } catch (_: Throwable) {
            "Binary or protected file (${File(path).name})."
        }
    }
}
