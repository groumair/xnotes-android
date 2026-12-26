package com.xnotes.custom.docextract

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xnotes.R
import com.xnotes.core.geometry.Pt
import com.xnotes.core.geometry.Rect
import com.xnotes.core.history.AddItem
import com.xnotes.core.model.Document
import com.xnotes.core.model.ImageData
import com.xnotes.core.model.ImageItem
import com.xnotes.ui.BrowseEntry
import com.xnotes.ui.Editor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.WeakHashMap
import kotlin.math.min

/** Choix d'un document, recadrage d'une bande, insertion comme image. */
object DocExtract {

    class Session {
        var picking by mutableStateOf(false)
        var preview by mutableStateOf<Preview?>(null)
        var capturing by mutableStateOf(false)
        var pending: Pending? = null
    }

    class Pending(val pageIndex: Int, val centre: Pt, val document: Document)

    class Preview(val entry: BrowseEntry, val loaded: ExtractSource.Loaded, initial: ExtractBand) {
        var band by mutableStateOf(initial)
    }

    private val sessions = WeakHashMap<Editor, Session>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun sessionOf(editor: Editor): Session = sessions.getOrPut(editor) { Session() }

    fun startPick(editor: Editor) {
        if (editor.readOnly || editor.canvasOpen) return
        val session = sessionOf(editor)
        if (session.preview != null || session.capturing) return
        val centre = editor.state.viewportToContent(
            Pt(editor.state.viewportW / 2.0, editor.state.viewportH / 2.0),
        )
        val index = (editor.state.pageIndexAtContent(centre) ?: editor.state.currentPageIndex())
            .coerceIn(0, editor.state.document.pages.lastIndex.coerceAtLeast(0))
        session.pending = Pending(index, centre, editor.state.document)
        session.picking = true
    }

    fun cancelPick(editor: Editor) {
        val session = sessionOf(editor)
        val loaded = session.preview?.loaded
        session.preview = null
        session.picking = false
        session.capturing = false
        session.pending = null
        loaded?.close()
    }

    fun backToPicker(editor: Editor) {
        val session = sessionOf(editor)
        if (session.capturing) return
        val loaded = session.preview?.loaded
        session.preview = null
        session.picking = true
        loaded?.close()
    }

    fun onPicked(editor: Editor, entry: BrowseEntry) {
        val session = sessionOf(editor)
        session.picking = false
        val loaded = editor.extractSource.open(editor, entry)
        if (loaded == null) {
            editor.say(editor.string(R.string.doc_extract_unreadable))
            session.picking = true
            return
        }
        session.preview = Preview(entry, loaded, ExtractBand.of(loaded.aspects))
    }

    fun confirm(editor: Editor) {
        val session = sessionOf(editor)
        val preview = session.preview ?: return
        if (session.capturing) return
        session.capturing = true
        scope.launch {
            val pending = session.pending
            val result = withContext(Dispatchers.Default) {
                ExtractCapture.capture(preview.loaded, preview.band, editor.recordingDir)
            }
            session.capturing = false
            if (result == null) {
                editor.say(editor.string(R.string.doc_extract_failed))
                return@launch
            }
            session.preview = null
            session.pending = null
            preview.loaded.close()
            if (pending == null || editor.state.document !== pending.document || editor.readOnly || editor.canvasOpen) {
                result.file.delete()
                return@launch
            }
            insert(editor, pending, result)
        }
    }

    private fun insert(editor: Editor, pending: Pending, result: ExtractCapture.Result) {
        val pages = editor.state.document.pages
        if (pages.isEmpty()) {
            result.file.delete()
            return
        }
        val index = pending.pageIndex.coerceIn(0, pages.lastIndex)
        val page = pages[index]
        val cover = editor.state.footprint(page)
        val iw = result.width.toDouble().coerceAtLeast(1.0)
        val ih = result.height.toDouble().coerceAtLeast(1.0)
        val scale = min(1.0, min(cover.w * 0.9 / iw, cover.h * 0.9 / ih))
        val w = iw * scale
        val h = ih * scale
        val local = editor.state.toPageSpace(index, pending.centre)
        val x = (local.x - w / 2.0).coerceIn(cover.left, (cover.right - w).coerceAtLeast(cover.left))
        val y = (local.y - h / 2.0).coerceIn(cover.top, (cover.bottom - h).coerceAtLeast(cover.top))
        val item = ImageItem(ImageData(result.file, result.width, result.height), Rect(x, y, w, h))
        page.items.add(item)
        editor.state.appendToCache(page, item)
        editor.history.push(AddItem(page, item))
        editor.state.document.dirty = true
        editor.refreshContent()
        editor.controller.selectPlaced(index, listOf(item))
        editor.view.requestRender()
    }
}
