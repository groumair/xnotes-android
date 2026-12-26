package com.xnotes.custom.doclink

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xnotes.R
import com.xnotes.core.geometry.Pt
import com.xnotes.core.history.AddItem
import com.xnotes.core.model.TextItem
import com.xnotes.core.pal.FontFace
import com.xnotes.core.text.CharStyle
import com.xnotes.core.text.Paragraph
import com.xnotes.core.text.Run
import com.xnotes.core.util.DocumentKind
import com.xnotes.platform.AndroidTextMeasurer
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.Editor
import com.xnotes.ui.Pane
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.WeakHashMap

/** Insertion, clic et navigation des liens entre documents. */
object DocLinks {

    private const val OPEN_TIMEOUT_MS = 30_000L
    private const val OPEN_POLL_MS = 50L

    class Session {
        var picking by mutableStateOf(false)
        var pending: Pending? = null
    }

    class Pending(val pageIndex: Int, val centre: Pt)

    private val sessions = WeakHashMap<Editor, Session>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val measurer = AndroidTextMeasurer()

    fun sessionOf(editor: Editor): Session = sessions.getOrPut(editor) { Session() }

    fun startPick(editor: Editor) {
        if (editor.readOnly || editor.canvasOpen) return
        val session = sessionOf(editor)
        val centre = editor.state.viewportToContent(
            Pt(editor.state.viewportW / 2.0, editor.state.viewportH / 2.0),
        )
        val index = (editor.state.pageIndexAtContent(centre) ?: editor.state.currentPageIndex())
            .coerceIn(0, editor.state.document.pages.lastIndex.coerceAtLeast(0))
        session.pending = Pending(index, centre)
        session.picking = true
    }

    fun cancelPick(editor: Editor) {
        val session = sessionOf(editor)
        session.picking = false
        session.pending = null
    }

    fun place(editor: Editor, entry: BrowseEntry, pageIndex: Int) {
        val session = sessionOf(editor)
        val pending = session.pending ?: return
        session.picking = false
        session.pending = null
        scope.launch {
            val path = withContext(Dispatchers.IO) { DocLinkResolver.relativePath(editor, entry) }
            if (path.isNullOrEmpty()) {
                editor.say(editor.string(R.string.doc_link_missing))
                return@launch
            }
            val created = createdOf(editor, entry)
            val target = DocLinkTarget(path, pageIndex.coerceAtLeast(0), created)
            val label = editor.string(
                R.string.doc_link_label,
                DocumentKind.stripSuffix(entry.name),
                pageIndex.coerceAtLeast(0) + 1,
            )
            insert(editor, pending, target.toUri(), label)
        }
    }

    fun open(editor: Editor, url: String): Boolean {
        val target = DocLinkTarget.parse(url) ?: return false
        scope.launch { follow(editor, target) }
        return true
    }

    fun paneShowing(editor: Editor, uri: String): Editor? {
        editor.tabs.tabFor(uri)?.let { tab -> editor.tabs.paneOf(tab.id)?.let { return it } }
        return listOfNotNull(editor, editor.secondary).firstOrNull { pane ->
            pane.noteOpen && !pane.canvasOpen && pane.shownUri?.let { editor.isSameDocument(it, uri) } == true
        }
    }

    fun pageCount(editor: Editor, entry: BrowseEntry): Int {
        val meta = editor.cachedMeta(entry) ?: editor.docMetaFor(entry)
        return (meta?.pages ?: 1).coerceAtLeast(1)
    }

    private suspend fun follow(editor: Editor, target: DocLinkTarget) {
        val found = withContext(Dispatchers.IO) { DocLinkResolver.resolve(editor, target) }
        if (found == null) {
            editor.say(editor.string(R.string.doc_link_missing))
            return
        }
        val already = paneShowing(editor, found.documentUri)
        if (already != null) {
            waitFit(already)
            goTo(already, target.page)
            focus(editor, already)
            return
        }
        val opener = editor.openInPane
        if (opener == null) {
            editor.say(editor.string(R.string.doc_link_missing))
            return
        }
        opener(found.documentUri)
        val opened = waitUntil(OPEN_TIMEOUT_MS) {
            paneShowing(editor, found.documentUri)?.takeIf { it.state.didInitialFit }
        }
        if (opened == null) {
            editor.say(editor.string(R.string.doc_link_missing))
            return
        }
        goTo(opened, target.page)
        focus(editor, opened)
    }

    private fun insert(editor: Editor, pending: Pending, uri: String, label: String) {
        val pages = editor.state.document.pages
        if (pages.isEmpty()) return
        val index = pending.pageIndex.coerceIn(0, pages.lastIndex)
        val page = pages[index]
        val flow = TextItem.boxFlow(null, TextItem.DEFAULT_POINT_SIZE, FontFace.SANS).also {
            it.paragraphs.add(Paragraph(mutableListOf(Run(label, CharStyle(link = uri)))))
        }
        val item = TextItem(Pt.ZERO, TextItem.DEFAULT_WIDTH, true, flow, measurer)
        val cover = editor.state.footprint(page)
        val local = editor.state.toPageSpace(index, pending.centre)
        val box = item.bounds()
        val x = (local.x - box.w / 2.0).coerceIn(cover.left, (cover.right - box.w).coerceAtLeast(cover.left))
        val y = (local.y - box.h / 2.0).coerceIn(cover.top, (cover.bottom - box.h).coerceAtLeast(cover.top))
        item.translate(x - box.left, y - box.top)
        page.items.add(item)
        editor.state.appendToCache(page, item)
        editor.history.push(AddItem(page, item))
        editor.state.document.dirty = true
        editor.refreshContent()
        editor.controller.selectPlaced(index, listOf(item))
        editor.view.requestRender()
    }

    private fun goTo(editor: Editor, page: Int) {
        val last = editor.state.document.pages.lastIndex
        if (last < 0) return
        editor.goToPage(page.coerceIn(0, last))
    }

    private fun focus(from: Editor, target: Editor) {
        val host = if (from.pane == Pane.PRIMARY) from else from.sibling ?: from
        host.focusPane(target.pane)
    }

    private fun createdOf(editor: Editor, entry: BrowseEntry): Long? =
        paneShowing(editor, entry.documentUri)?.state?.document?.created
            ?: editor.createdOf(entry).takeIf { it > 0L }

    private suspend fun waitFit(editor: Editor) {
        if (editor.state.didInitialFit) return
        waitUntil(OPEN_TIMEOUT_MS) { editor.takeIf { it.state.didInitialFit } }
    }

    private suspend fun <T : Any> waitUntil(timeoutMs: Long, pred: () -> T?): T? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            pred()?.let { return it }
            delay(OPEN_POLL_MS)
        }
        return pred()
    }
}
