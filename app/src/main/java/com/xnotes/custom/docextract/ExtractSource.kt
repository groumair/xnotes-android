package com.xnotes.custom.docextract

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.insets
import com.xnotes.core.model.snapshot
import com.xnotes.custom.doclink.DocLinks
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.Editor
import com.xnotes.ui.ParkedNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.LinkedHashMap

/**
 * Ouvre un document (déjà affiché, en onglet, ou lu depuis le fichier) et en rend les pages.
 * Les lambdas viennent de [Editor.extractSource] : lecture, rendu, nettoyage des temporaires.
 */
class ExtractSource(
    private val readStored: (String, String?) -> Document?,
    private val renderPage: (Document, Int, Int) -> Bitmap?,
    private val dropTemps: (Document) -> Unit,
) {
    class Loaded(
        val document: Document,
        private val owned: Boolean,
        val widths: DoubleArray,
        val heights: DoubleArray,
        private val renderPage: (Document, Int, Int) -> Bitmap?,
        private val dropTemps: (Document) -> Unit,
    ) {
        val pageCount: Int get() = document.pages.size
        val aspects: DoubleArray = DoubleArray(widths.size) { i ->
            if (widths[i] <= 0.0) 1.0 else heights[i] / widths[i]
        }

        private val cache = object : LinkedHashMap<Long, ImageBitmap>(8, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ImageBitmap>?): Boolean = size > 6
        }

        suspend fun preview(index: Int, heightPx: Int): ImageBitmap? {
            if (index !in document.pages.indices || heightPx <= 0) return null
            val key = index.toLong() shl 32 or (heightPx.toLong() and 0xffffffffL)
            synchronized(cache) { cache[key] }?.let { return it }
            return withContext(Dispatchers.Default) {
                synchronized(cache) { cache[key] }?.let { return@withContext it }
                val bmp = renderBitmap(index, heightPx) ?: return@withContext null
                val img = bmp.asImageBitmap()
                synchronized(cache) { cache[key] = img }
                img
            }
        }

        fun renderBitmap(index: Int, heightPx: Int): Bitmap? {
            if (index !in document.pages.indices || heightPx <= 0) return null
            return runCatching { renderPage(document, index, heightPx) }.getOrNull()
        }

        fun close() {
            synchronized(cache) { cache.clear() }
            if (owned) dropTemps(document)
        }
    }

    fun open(editor: Editor, entry: BrowseEntry): Loaded? {
        val live = liveDocument(editor, entry.documentUri)
        val owned = live == null
        val doc = live ?: runCatching { readStored(entry.documentUri, entry.name) }.getOrNull() ?: return null
        if (doc.pages.isEmpty()) {
            if (owned) dropTemps(doc)
            return null
        }
        val n = doc.pages.size
        val widths = DoubleArray(n)
        val heights = DoubleArray(n)
        for (i in 0 until n) {
            val (w, h) = paperSize(doc, doc.pages[i])
            widths[i] = w
            heights[i] = h
        }
        return Loaded(doc, owned, widths, heights, renderPage, dropTemps)
    }

    private fun liveDocument(editor: Editor, uri: String): Document? {
        DocLinks.paneShowing(editor, uri)?.let { return it.state.document.snapshot() }
        val parked = editor.tabs.tabFor(uri)?.parked as? ParkedNote ?: return null
        return parked.document.snapshot()
    }

    companion object {
        fun paperSize(doc: Document, page: Page): Pair<Double, Double> {
            val i = page.insets(doc)
            return (i.left + page.width + i.right).coerceAtLeast(1.0) to
                (i.top + page.height + i.bottom).coerceAtLeast(1.0)
        }
    }
}
