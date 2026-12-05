package com.slatepdf.reader.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

interface PdfDocumentEngine {
    suspend fun openDocument(context: Context, uri: Uri): Int
    suspend fun getPageAspectRatio(uri: Uri, pageIndex: Int): Float
    suspend fun renderPage(uri: Uri, pageIndex: Int, targetWidthPx: Int, isThumbnail: Boolean = false): Bitmap?
    suspend fun releaseDocument(uri: Uri)
    suspend fun releaseAll()
}

/**
 * High-performance thread-safe native PdfRenderer engine with:
 * - Reference-counted document sessions (so split-screen tabs viewing the same PDF share one renderer)
 * - Dynamic LRU Bitmap cache sized to ~20% of available VM heap
 * - Coroutine-friendly background IO decoding
 */
class NativePdfEngine : PdfDocumentEngine {

    private class OpenSession(
        val pfd: ParcelFileDescriptor,
        val renderer: PdfRenderer,
        val mutex: Mutex = Mutex(),
        var refCount: Int = 1,
        val aspectRatios: MutableMap<Int, Float> = mutableMapOf()
    )

    private val sessionsLock = Mutex()
    private val sessions = mutableMapOf<String, OpenSession>()

    private val maxCacheKb: Int = ((Runtime.getRuntime().maxMemory() / 1024L) / 5L).toInt().coerceIn(32_768, 262_144)

    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    override suspend fun openDocument(context: Context, uri: Uri): Int = withContext(Dispatchers.IO) {
        val key = uri.toString()
        sessionsLock.withLock {
            sessions[key]?.let { existing ->
                existing.refCount += 1
                return@withContext existing.renderer.pageCount
            }

            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IOException("Unable to open PDF file descriptor for $uri")
            try {
                val renderer = PdfRenderer(pfd)
                val session = OpenSession(pfd = pfd, renderer = renderer)
                sessions[key] = session
                renderer.pageCount
            } catch (e: Exception) {
                pfd.close()
                throw e
            }
        }
    }

    override suspend fun getPageAspectRatio(uri: Uri, pageIndex: Int): Float = withContext(Dispatchers.IO) {
        val session = sessionsLock.withLock { sessions[uri.toString()] } ?: return@withContext 0.707f
        session.mutex.withLock {
            session.aspectRatios[pageIndex]?.let { return@withContext it }
            if (pageIndex !in 0 until session.renderer.pageCount) return@withContext 0.707f
            session.renderer.openPage(pageIndex).use { page ->
                val ratio = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.707f
                session.aspectRatios[pageIndex] = ratio
                ratio
            }
        }
    }

    override suspend fun renderPage(
        uri: Uri,
        pageIndex: Int,
        targetWidthPx: Int,
        isThumbnail: Boolean
    ): Bitmap? = withContext(Dispatchers.IO) {
        val safeWidth = targetWidthPx.coerceIn(120, 2800)
        // Quantize width to 128px buckets to maximize LRU cache hits across small zoom adjustments
        val bucketWidth = if (isThumbnail) safeWidth else ((safeWidth + 127) / 128) * 128
        val cacheKey = "${uri}|p=$pageIndex|w=$bucketWidth|t=$isThumbnail"

        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return@withContext cached
        }

        val session = sessionsLock.withLock { sessions[uri.toString()] } ?: return@withContext null

        session.mutex.withLock {
            // Double-check cache after acquiring lock
            bitmapCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) return@withContext cached
            }

            if (pageIndex !in 0 until session.renderer.pageCount) return@withContext null

            session.renderer.openPage(pageIndex).use { page ->
                val aspectRatio = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.707f
                session.aspectRatios[pageIndex] = aspectRatio

                val outWidth = bucketWidth
                val outHeight = (outWidth / aspectRatio).toInt().coerceIn(120, 4096)

                val config = if (isThumbnail) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                val bitmap = Bitmap.createBitmap(outWidth, outHeight, config)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)

                page.render(
                    bitmap,
                    null,
                    null,
                    PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                )

                bitmapCache.put(cacheKey, bitmap)
                bitmap
            }
        }
    }

    override suspend fun releaseDocument(uri: Uri) = withContext(Dispatchers.IO) {
        val key = uri.toString()
        sessionsLock.withLock {
            val session = sessions[key] ?: return@withContext
            session.refCount -= 1
            if (session.refCount <= 0) {
                session.mutex.withLock {
                    runCatching { session.renderer.close() }
                    runCatching { session.pfd.close() }
                }
                sessions.remove(key)
            }
        }
    }

    override suspend fun releaseAll() = withContext(Dispatchers.IO) {
        sessionsLock.withLock {
            sessions.values.forEach { session ->
                session.mutex.withLock {
                    runCatching { session.renderer.close() }
                    runCatching { session.pfd.close() }
                }
            }
            sessions.clear()
            bitmapCache.evictAll()
        }
    }
}
