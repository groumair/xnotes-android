package com.xnotes.custom.pagefooter

import com.xnotes.core.geometry.Rect
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.PageSize
import com.xnotes.core.model.Rgba
import com.xnotes.core.pal.FontFace
import com.xnotes.core.pal.FontSpec
import com.xnotes.core.pal.Renderer
import com.xnotes.core.pal.TextFlags
import com.xnotes.platform.AndroidText

/** Draws the footer texts in the reserved band. The band itself stays the page's paper colour. */
object PageFooterPainter {

    private val INK = Rgba(120, 120, 120, 255)
    private val FONT = FontSpec(PageFooters.TEXT_PT, FontFace.SANS)
    private val FLAGS = TextFlags(wordWrap = false, alignLeft = true, alignTop = true)

    fun paint(r: Renderer, doc: Document, page: Page, cover: Rect, region: Rect) {
        val band = PageFooters.band(doc, page, cover) ?: return
        if (!band.intersects(region)) return
        r.withSave {
            r.clipRect(region)
            val pad = PageSize.mmToPx(3.0, doc.dpi)
            val lineH = AndroidText.lineHeight(FONT)
            val textTop = band.top + ((band.h - lineH) / 2.0).coerceAtLeast(0.0)
            val maxW = (band.w / 2.0 - pad).coerceAtLeast(0.0)
            drawZone(r, PageFooters.textOf(doc.footer.left, doc, page), band.left + pad, textTop, maxW, lineH, left = true)
            drawZone(r, PageFooters.textOf(doc.footer.right, doc, page), band.right - pad, textTop, maxW, lineH, left = false)
        }
    }

    private fun drawZone(r: Renderer, text: String, edge: Double, top: Double, maxW: Double, lineH: Double, left: Boolean) {
        if (text.isEmpty() || maxW <= 0.0) return
        val shown = ellipsize(text, maxW)
        if (shown.isEmpty()) return
        val tw = AndroidText.textPaint(FONT).measureText(shown).toDouble().coerceIn(1.0, maxW)
        val boxW = kotlin.math.ceil(tw).coerceAtLeast(1.0)
        val x = if (left) edge else edge - tw
        r.drawText(shown, Rect(x, top, boxW, lineH), FONT, INK, FLAGS)
    }

    private fun ellipsize(text: String, maxW: Double): String {
        val paint = AndroidText.textPaint(FONT)
        if (paint.measureText(text) <= maxW) return text
        val ellipsis = "…"
        val ellipsisW = paint.measureText(ellipsis)
        if (ellipsisW > maxW) return ""
        var lo = 0
        var hi = text.length
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (paint.measureText(text, 0, mid) + ellipsisW <= maxW) lo = mid else hi = mid - 1
        }
        return if (lo <= 0) ellipsis else text.take(lo).trimEnd() + ellipsis
    }
}
