package com.breno2840.velmora

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import com.breno2840.velmora.data.MangaItem
import com.breno2840.velmora.data.MangaLibraryStore
import com.irurueta.android.gl.curl.CurlPage
import com.irurueta.android.gl.curl.CurlTextureView
import java.util.concurrent.Executors

/**
 * Supplies on-demand page textures to the OpenGL curl renderer.
 *
 * Source pages stay in the app's normal disk cache. Only a small number of
 * decoded pages are retained in memory, while each GL texture receives its
 * own bitmap because CurlPage takes ownership and recycles supplied bitmaps.
 */
class VelmoraPageProvider(
    context: Context,
    private val item: MangaItem,
    rtlInitially: Boolean,
    private val originalSize: () -> Boolean
) : CurlTextureView.PageProvider {

    private val appContext = context.applicationContext
    @Volatile private var rtl = rtlInitially
    private val cache = object : LruCache<Int, Bitmap>(40 * 1024 * 1024) {
        override fun sizeOf(key: Int, value: Bitmap): Int = value.byteCount
    }
    private val loader = Executors.newSingleThreadExecutor()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    override val pageCount: Int
        get() = item.pageFiles.size

    fun setDirectionRightToLeft(value: Boolean) {
        rtl = value
    }

    fun sourceIndexForDisplay(displayIndex: Int): Int =
        if (rtl) item.pageFiles.lastIndex - displayIndex else displayIndex

    fun displayIndexForSource(sourceIndex: Int): Int =
        if (rtl) item.pageFiles.lastIndex - sourceIndex else sourceIndex

    /** Pre-decodes nearby pages before the reader asks OpenGL to draw them. */
    fun preloadAround(displayIndex: Int, onComplete: (() -> Unit)? = null) {
        loader.execute {
            // Prioritize the visible page and the page most likely to be
            // turned next; distant pages can be decoded on demand later.
            listOf(displayIndex, displayIndex + 1, displayIndex - 1, displayIndex + 2, displayIndex - 2)
                .filter { it in 0 until pageCount }
                .distinct()
                .forEach { index -> sourceBitmap(sourceIndexForDisplay(index)) }
            onComplete?.invoke()
        }
    }

    private fun sourceBitmap(sourceIndex: Int): Bitmap? {
        if (sourceIndex !in item.pageFiles.indices) return null
        cache.get(sourceIndex)?.let { if (!it.isRecycled) return it }
        val decoded = runCatching {
            MangaLibraryStore.loadPageBitmap(appContext, item, sourceIndex, 1400)
        }.getOrNull() ?: return null
        if (!decoded.isRecycled) cache.put(sourceIndex, decoded)
        return decoded
    }

    override fun updatePage(
        page: CurlPage,
        width: Int,
        height: Int,
        index: Int,
        backIndex: Int?
    ) {
        // Keep both paper faces color-neutral; the renderer applies its own
        // grayscale lighting and shadows around the fold.
        page.setColor(Color.WHITE, CurlPage.SIDE_BOTH)

        // Comic/manga files are single-sided page images. Give the reverse
        // side a paper surface so the following page remains visible beneath it.
        page.setTexture(renderPage(index, width, height), CurlPage.SIDE_FRONT)
        val back = if (backIndex != null) {
            renderPage(backIndex, width, height)
        } else {
            Bitmap.createBitmap(
                width.coerceAtLeast(1),
                height.coerceAtLeast(1),
                Bitmap.Config.RGB_565
            ).apply { eraseColor(Color.WHITE) }
        }
        page.setTexture(back, CurlPage.SIDE_BACK)
    }

    private fun renderPage(displayIndex: Int, width: Int, height: Int): Bitmap {
        val pageWidth = width.coerceAtLeast(1)
        val pageHeight = height.coerceAtLeast(1)
        val output = Bitmap.createBitmap(pageWidth, pageHeight, Bitmap.Config.RGB_565)
        val canvas = Canvas(output)
        canvas.drawColor(0xFFF4F1EB.toInt())

        val source = sourceBitmap(sourceIndexForDisplay(displayIndex)) ?: return output
        val destination = if (originalSize()) {
            val left = (pageWidth - source.width) / 2f
            val top = (pageHeight - source.height) / 2f
            RectF(left, top, left + source.width, top + source.height)
        } else {
            val scale = minOf(
                pageWidth.toFloat() / source.width,
                pageHeight.toFloat() / source.height
            )
            val drawnWidth = source.width * scale
            val drawnHeight = source.height * scale
            val left = (pageWidth - drawnWidth) / 2f
            val top = (pageHeight - drawnHeight) / 2f
            RectF(left, top, left + drawnWidth, top + drawnHeight)
        }
        canvas.drawBitmap(source, null, destination, paint)
        return output
    }

    fun close() {
        loader.shutdown()
        cache.evictAll()
    }
}
