package com.example.process

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Memory-safe LRU thumbnail decoder with strict inSampleSize downsampling
 * and ExecutionMode throttling (pauses decodes during fast scroll or PDF render).
 */
object ThumbnailLoader {
    private val cacheSizeKb = (Runtime.getRuntime().maxMemory() / 1024L / 10L)
        .toInt()
        .coerceIn(4 * 1024, 24 * 1024)

    private val memoryCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, bitmap: Bitmap): Int = bitmap.byteCount / 1024
    }

    fun getCached(key: String): Bitmap? = memoryCache.get(key)

    fun clearCache() {
        memoryCache.evictAll()
        RuntimeGuard.log("ThumbCache", "Memory cache cleared")
    }

    suspend fun loadThumbnail(
        context: Context,
        path: String,
        uriString: String,
        category: String,
        targetSizePx: Int = 144
    ): Bitmap? {
        val cacheKey = "$path@$targetSizePx"
        memoryCache.get(cacheKey)?.let { return it }

        // Gate decoding via ExecutionMode
        if (RuntimeGuard.executionMode.value.shouldThrottleThumbnails) {
            return null
        }

        return withContext(Dispatchers.IO) {
            if (RuntimeGuard.executionMode.value.shouldThrottleThumbnails) return@withContext null
            try {
                val bitmap = when (category) {
                    "Images" -> decodeSampledImage(context, path, uriString, targetSizePx)
                    "Videos" -> decodeVideoFrame(context, path, uriString)
                    else -> null
                }
                if (bitmap != null) {
                    memoryCache.put(cacheKey, bitmap)
                }
                bitmap
            } catch (_: Throwable) {
                null
            }
        }
    }

    private fun decodeSampledImage(
        context: Context,
        path: String,
        uriString: String,
        reqSize: Int
    ): Bitmap? {
        val file = File(path)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }

        if (file.exists() && file.canRead()) {
            BitmapFactory.decodeFile(path, bounds)
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSize, reqSize)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            return BitmapFactory.decodeFile(path, opts)
        } else if (uriString.isNotBlank()) {
            val uri = Uri.parse(uriString)
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSize, reqSize)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            return context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }
        return null
    }

    private fun decodeVideoFrame(context: Context, path: String, uriString: String): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            val file = File(path)
            if (file.exists() && file.canRead()) {
                retriever.setDataSource(path)
            } else if (uriString.isNotBlank()) {
                retriever.setDataSource(context, Uri.parse(uriString))
            } else {
                return null
            }
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame != null && (frame.width > 200 || frame.height > 200)) {
                val scale = 160f / maxOf(frame.width, frame.height)
                val scaled = Bitmap.createScaledBitmap(
                    frame,
                    (frame.width * scale).toInt().coerceAtLeast(1),
                    (frame.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                if (scaled != frame) frame.recycle()
                scaled
            } else frame
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun calculateInSampleSize(outWidth: Int, outHeight: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (outHeight > reqHeight || outWidth > reqWidth) {
            val halfHeight = outHeight / 2
            val halfWidth = outWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
