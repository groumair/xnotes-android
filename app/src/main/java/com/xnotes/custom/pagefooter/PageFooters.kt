package com.xnotes.custom.pagefooter

import com.xnotes.core.geometry.Pt
import com.xnotes.core.geometry.Rect
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.PageSize
import com.xnotes.core.pal.Renderer
import com.xnotes.core.util.DocumentKind
import com.xnotes.core.util.Paths
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.min

/**
 * Footer rules with no Android types, so they can be unit-tested: whether a page shows one,
 * the writing area left above the band, the words of a zone, and the band's geometry.
 */
object PageFooters {

    const val BAND_MM = 12.0
    const val MAX_BAND_FRACTION = 0.15
    const val MAX_TEXT = 80
    const val TEXT_PT = 12.0

    /** Copy the footer, the title and the creation date onto a page-subset export. */
    fun carry(from: Document, to: Document) {
        to.footer = from.footer
        to.displayName = from.displayName
        to.created = from.created
        to.path = from.path
    }

    fun shownOn(doc: Document, page: Page): Boolean {
        if (!doc.footer.enabled) return false
        if (page.cover) return false
        if (page.pdfPage != null) return false
        if (isPdfDocument(doc) || isCanvasDocument(doc)) return false
        return true
    }

    /**
     * [cover] with the footer band taken off the bottom, or [cover] itself when the page has none.
     * Used as the footer's geometry, never as the template's paper: that paper must stay [cover] so
     * a template's own inner margins keep their size. Host-added page margins are clipped separately
     * by [rulingBounds] / [withRulingClip].
     */
    fun writingArea(doc: Document, page: Page, cover: Rect): Rect {
        if (!shownOn(doc, page)) return cover
        val h = bandHeight(doc, cover)
        if (h <= 0.0 || h >= cover.h) return cover
        return Rect(cover.x, cover.y, cover.w, cover.h - h)
    }

    /**
     * Where a template may draw, in page-local content px. Blank notes keep the pattern inside the
     * page's content box so host-added margins stay the paper colour; an imported PDF page returns
     * null so its extra paper can still be ruled. When a footer is shown the band is taken off too.
     */
    fun rulingBounds(doc: Document, page: Page, cover: Rect): Rect? {
        val footer = if (shownOn(doc, page)) writingArea(doc, page, cover) else null
        if (page.pdfPage != null) return footer
        val content = Rect(0.0, 0.0, page.width, page.height)
        return if (footer != null) intersect(content, footer) ?: content else content
    }

    /**
     * Clip [block] to [rulingBounds]. Both [Renderer.clipRect] and [Renderer.clipPolygon] are applied:
     * the screen honours the rectangle, PDF export honours the polygon.
     */
    fun withRulingClip(r: Renderer, doc: Document, page: Page, cover: Rect, block: () -> Unit) {
        val bounds = rulingBounds(doc, page, cover)
        if (bounds == null) {
            block()
            return
        }
        r.withSave {
            r.clipRect(bounds)
            r.clipPolygon(
                listOf(
                    Pt(bounds.left, bounds.top),
                    Pt(bounds.right, bounds.top),
                    Pt(bounds.right, bounds.bottom),
                    Pt(bounds.left, bounds.bottom),
                ),
            )
            block()
        }
    }

    private fun intersect(a: Rect, b: Rect): Rect? {
        val l = maxOf(a.left, b.left)
        val t = maxOf(a.top, b.top)
        val r = minOf(a.right, b.right)
        val btm = minOf(a.bottom, b.bottom)
        return if (r > l && btm > t) Rect(l, t, r - l, btm - t) else null
    }

    fun band(doc: Document, page: Page, cover: Rect): Rect? {
        if (!shownOn(doc, page)) return null
        val h = bandHeight(doc, cover)
        if (h <= 0.0) return null
        return Rect(cover.x, cover.bottom - h, cover.w, h)
    }

    fun bandHeight(doc: Document, cover: Rect): Double {
        val mm = PageSize.mmToPx(BAND_MM, doc.dpi)
        return min(mm, cover.h * MAX_BAND_FRACTION).coerceAtLeast(0.0)
    }

    fun textOf(zone: FooterZone, doc: Document, page: Page): String = when (zone.content) {
        FooterContent.NONE -> ""
        FooterContent.TITLE -> doc.title
        FooterContent.DATE -> dateOf(doc)
        FooterContent.CUSTOM -> zone.text
        FooterContent.PAGE_NUMBER -> pageNumberOf(doc, page)
    }

    private fun pageNumberOf(doc: Document, page: Page): String {
        val index = doc.pages.indexOfFirst { it === page }
        return if (index >= 0) (index + 1).toString() else ""
    }

    fun clampText(text: String): String = if (text.length <= MAX_TEXT) text else text.take(MAX_TEXT)

    private fun dateOf(doc: Document): String {
        val created = doc.created ?: return ""
        val date = Instant.ofEpochMilli(created).atZone(ZoneId.systemDefault()).toLocalDate()
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.getDefault()).format(date)
    }

    private fun isPdfDocument(doc: Document): Boolean = kindOf(doc) == DocumentKind.PDF

    private fun isCanvasDocument(doc: Document): Boolean = kindOf(doc) == DocumentKind.CANVAS

    private fun kindOf(doc: Document): DocumentKind? {
        val name = doc.displayName ?: doc.path?.let { Paths.baseName(it) } ?: return null
        return DocumentKind.ofName(name)
    }
}
