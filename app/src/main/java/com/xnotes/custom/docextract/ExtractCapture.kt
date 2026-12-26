package com.xnotes.custom.docextract

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import java.io.File
import kotlin.math.roundToInt

/** Rend la bande à haute résolution et l'écrit dans [dir] (PNG, ou JPEG si plus léger). */
object ExtractCapture {

    const val MAX_DIM = 4096
    private const val SCALE = 2.0
    private const val JPEG_QUALITY = 92
    private const val PNG_SOFT_MAX = 2L * 1024L * 1024L

    class Result(val file: File, val width: Int, val height: Int)

    fun capture(loaded: ExtractSource.Loaded, band: ExtractBand, dir: File): Result? {
        val slices = band.slices().filter { it.bottom - it.top > 1e-6 }
        if (slices.isEmpty()) return null
        var scale = SCALE
        repeat(3) {
            val result = runCatching { captureAt(loaded, slices, dir, scale) }.getOrNull()
            if (result != null) return result
            scale /= 2.0
        }
        return null
    }

    private fun captureAt(
        loaded: ExtractSource.Loaded,
        slices: List<PageSlice>,
        dir: File,
        scale: Double,
    ): Result? {
        val strips = ArrayList<Bitmap>(slices.size)
        try {
            for (slice in slices) {
                val pageH = loaded.heights.getOrNull(slice.page) ?: return null
                val pageW = loaded.widths.getOrNull(slice.page) ?: return null
                var heightPx = (pageH * scale).roundToInt().coerceAtLeast(1)
                var widthPx = (pageW * scale).roundToInt().coerceAtLeast(1)
                val cap = minOf(1.0, MAX_DIM.toDouble() / widthPx, MAX_DIM.toDouble() / heightPx)
                heightPx = (heightPx * cap).roundToInt().coerceAtLeast(1)
                val page = loaded.renderBitmap(slice.page, heightPx) ?: return null
                val cropped = crop(page, slice)
                if (cropped == null) {
                    if (!page.isRecycled) page.recycle()
                    return null
                }
                if (cropped !== page && !page.isRecycled) page.recycle()
                strips.add(cropped)
            }
            val assembled = assemble(strips) ?: return null
            return write(assembled, dir)
        } finally {
            for (b in strips) if (!b.isRecycled) b.recycle()
        }
    }

    private fun crop(page: Bitmap, slice: PageSlice): Bitmap? {
        val top = (slice.top * page.height).roundToInt().coerceIn(0, (page.height - 1).coerceAtLeast(0))
        val bottom = (slice.bottom * page.height).roundToInt().coerceIn(top + 1, page.height.coerceAtLeast(top + 1))
        val h = (bottom - top).coerceAtLeast(1)
        if (top == 0 && h == page.height) return page
        return runCatching { Bitmap.createBitmap(page, 0, top, page.width.coerceAtLeast(1), h) }.getOrNull()
    }

    private fun assemble(strips: List<Bitmap>): Bitmap? {
        if (strips.isEmpty()) return null
        val width = strips.maxOf { it.width }.coerceAtLeast(1)
        val heights = strips.map { s ->
            if (s.width == width) s.height else (s.height * (width.toDouble() / s.width.coerceAtLeast(1))).roundToInt().coerceAtLeast(1)
        }
        val totalH = heights.sum().coerceAtLeast(1)
        val fit = minOf(1.0, MAX_DIM.toDouble() / width, MAX_DIM.toDouble() / totalH)
        val outW = (width * fit).roundToInt().coerceAtLeast(1)
        val outH = (totalH * fit).roundToInt().coerceAtLeast(1)
        val out = runCatching { Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888) }.getOrNull() ?: return null
        val canvas = Canvas(out)
        var y = 0
        for (i in strips.indices) {
            val src = strips[i]
            val h = (heights[i] * fit).roundToInt().coerceAtLeast(1)
            val dest = Rect(0, y, outW, (y + h).coerceAtMost(outH))
            canvas.drawBitmap(src, null, dest, null)
            y += h
        }
        return out
    }

    private fun write(bmp: Bitmap, dir: File): Result? {
        try {
            dir.mkdirs()
            val png = runCatching { File.createTempFile("img", ".png", dir) }.getOrNull() ?: return null
            val pngOk = runCatching {
                png.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }.getOrDefault(false)
            if (!pngOk) {
                png.delete()
                return null
            }
            if (png.length() <= PNG_SOFT_MAX) return Result(png, bmp.width, bmp.height)
            val jpg = runCatching { File.createTempFile("img", ".jpg", dir) }.getOrNull()
            val jpgOk = jpg != null && runCatching {
                jpg.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            }.getOrDefault(false)
            if (jpgOk && jpg != null && jpg.length() * 2L <= png.length()) {
                png.delete()
                return Result(jpg, bmp.width, bmp.height)
            }
            jpg?.delete()
            return Result(png, bmp.width, bmp.height)
        } finally {
            if (!bmp.isRecycled) bmp.recycle()
        }
    }
}
