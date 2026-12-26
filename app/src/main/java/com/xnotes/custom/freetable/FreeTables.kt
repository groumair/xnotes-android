package com.xnotes.custom.freetable

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xnotes.R
import com.xnotes.core.geometry.Affine
import com.xnotes.core.geometry.Pt
import com.xnotes.core.geometry.Rect
import com.xnotes.core.history.AddItem
import com.xnotes.core.history.CompositeCommand
import com.xnotes.core.history.EraseItems
import com.xnotes.core.history.RestyleItems
import com.xnotes.core.history.TransformItems
import com.xnotes.core.model.CanvasItem
import com.xnotes.core.model.Document
import com.xnotes.core.model.DrawStyle
import com.xnotes.core.model.GlueFollow
import com.xnotes.core.model.Page
import com.xnotes.core.model.Rgba
import com.xnotes.core.model.ShapeItem
import com.xnotes.ui.Editor
import java.util.Collections
import java.util.IdentityHashMap
import java.util.WeakHashMap
import kotlin.math.min

/** Session d'édition, insertion et application des modifications d'un tableau. */
object FreeTables {

    class Session {
        var inserting by mutableStateOf(false)
        var editing by mutableStateOf(false)
        var table: ShapeItem? = null
        var pageIndex: Int = 0
        var document: Document? = null
        var selected by mutableStateOf(setOf<FreeTableSpan>())
        var guide by mutableStateOf<Guide?>(null)
    }

    data class Guide(val vertical: Boolean, val from: Int, val to: Int, val x: Float, val y: Float)

    private val sessions = WeakHashMap<Editor, Session>()

    fun sessionOf(editor: Editor): Session {
        val session = sessions.getOrPut(editor) { Session() }
        bind(session, editor)
        return session
    }

    fun isTable(item: CanvasItem): Boolean = FreeTableContent.isTable(item)

    fun startInsert(editor: Editor) {
        if (editor.readOnly || editor.canvasOpen) return
        sessionOf(editor).inserting = true
    }

    fun cancelInsert(editor: Editor) {
        sessionOf(editor).inserting = false
    }

    fun insert(editor: Editor, rows: Int, cols: Int) {
        val session = sessionOf(editor)
        session.inserting = false
        if (editor.readOnly || editor.canvasOpen) return
        val pages = editor.state.document.pages
        if (pages.isEmpty()) return
        val centre = editor.state.viewportToContent(Pt(editor.state.viewportW / 2.0, editor.state.viewportH / 2.0))
        val index = (editor.state.pageIndexAtContent(centre) ?: editor.state.currentPageIndex())
            .coerceIn(0, pages.lastIndex)
        val page = pages[index]
        val cover = editor.state.footprint(page)
        val seen = editor.state.seenOf(page) ?: cover
        val spec = FreeTableSpec.grid(rows, cols)
        val (w, h) = fittedSize(spec, cover, seen)
        val local = editor.state.toPageSpace(index, centre)
        val x = (local.x - w / 2.0).coerceIn(cover.left, (cover.right - w).coerceAtLeast(cover.left))
        val y = (local.y - h / 2.0).coerceIn(cover.top, (cover.bottom - h).coerceAtLeast(cover.top))
        val ink = editor.controller.inkColor
        val item = ShapeItem(
            FreeTableKind,
            Pt(x, y),
            Pt(x + w, y + h),
            ink,
            2.0,
            adj = spec.encode(),
        )
        page.items.add(item)
        editor.state.appendToCache(page, item)
        editor.history.push(AddItem(page, item))
        editor.state.document.dirty = true
        editor.refreshContent()
        editor.controller.selectPlaced(index, listOf(item))
        editor.view.requestRender()
    }

    fun beginEdit(editor: Editor) {
        if (editor.readOnly || editor.canvasOpen) return
        val session = sessionOf(editor)
        val table = selectedTable(editor) ?: return
        val pageIndex = pageIndexOf(editor, table) ?: return
        session.table = table
        session.pageIndex = pageIndex
        session.selected = emptySet()
        session.guide = null
        session.editing = true
        editor.controller.clearSelection()
    }

    fun endEdit(editor: Editor, reselect: Boolean = true) {
        val session = sessionOf(editor)
        val table = session.table
        val pageIndex = session.pageIndex
        session.editing = false
        session.table = null
        session.selected = emptySet()
        session.guide = null
        if (reselect && table != null && live(editor, table, pageIndex)) {
            editor.controller.selectPlaced(pageIndex, listOf(table))
        }
    }

    fun selectedTable(editor: Editor): ShapeItem? =
        editor.controller.selectedItems().firstOrNull { isTable(it) } as? ShapeItem

    fun live(editor: Editor, table: ShapeItem? = sessionOf(editor).table, pageIndex: Int = sessionOf(editor).pageIndex): Boolean {
        if (table == null || editor.readOnly || editor.canvasOpen) return false
        val page = editor.state.document.pages.getOrNull(pageIndex) ?: return false
        return page.items.any { it === table }
    }

    fun insertCol(editor: Editor, at: Int) = mutate(editor, { it.insertCol(at) }) { s ->
        FreeTableSpec.mapSpanInsert(s, at, col = true)
    }

    fun insertRow(editor: Editor, at: Int) = mutate(editor, { it.insertRow(at) }) { s ->
        FreeTableSpec.mapSpanInsert(s, at, col = false)
    }

    fun deleteCol(editor: Editor, col: Int) = mutate(editor, { it.deleteCol(col) }) { s ->
        FreeTableSpec.mapSpanDelete(s, col, col = true)
    }

    fun deleteRow(editor: Editor, row: Int) = mutate(editor, { it.deleteRow(row) }) { s ->
        FreeTableSpec.mapSpanDelete(s, row, col = false)
    }

    fun moveCol(editor: Editor, from: Int, to: Int) {
        val table = sessionOf(editor).table ?: return
        if (FreeTableContent.specOf(table).moveCol(from, to) == null) {
            editor.say(editor.string(R.string.free_table_cannot_move))
            return
        }
        mutate(editor, { it.moveCol(from, to) }) { s -> FreeTableSpec.mapSpanMove(s, from, to, col = true) }
    }

    fun moveRow(editor: Editor, from: Int, to: Int) {
        val table = sessionOf(editor).table ?: return
        if (FreeTableContent.specOf(table).moveRow(from, to) == null) {
            editor.say(editor.string(R.string.free_table_cannot_move))
            return
        }
        mutate(editor, { it.moveRow(from, to) }) { s -> FreeTableSpec.mapSpanMove(s, from, to, col = false) }
    }

    fun resizeColBoundary(editor: Editor, boundary: Int, deltaFrac: Double) {
        mutate(editor, { it.resizeColBoundary(boundary, deltaFrac) })
    }

    fun resizeRowBoundary(editor: Editor, boundary: Int, deltaFrac: Double) {
        mutate(editor, { it.resizeRowBoundary(boundary, deltaFrac) })
    }

    fun resizeLastCol(editor: Editor, lastPx: Double) {
        mutate(
            editor,
            nextSpec = { it },
            nextBox = { table, spec ->
                val box = table.box
                val others = spec.cols.dropLast(1).sum() * box.w
                val last = lastPx.coerceAtLeast(minCellPx(editor, box.w))
                Rect(box.x, box.y, others + last, box.h)
            },
        )
    }

    fun resizeLastRow(editor: Editor, lastPx: Double) {
        mutate(
            editor,
            nextSpec = { it },
            nextBox = { table, spec ->
                val box = table.box
                val others = spec.rows.dropLast(1).sum() * box.h
                val last = lastPx.coerceAtLeast(minCellPx(editor, box.h))
                Rect(box.x, box.y, box.w, others + last)
            },
        )
    }

    fun merge(editor: Editor) {
        val session = sessionOf(editor)
        mutate(editor, { it.merge(session.selected) })
        session.selected = emptySet()
    }

    fun unmerge(editor: Editor) {
        val session = sessionOf(editor)
        mutate(editor, { it.unmerge(session.selected) })
        session.selected = emptySet()
    }

    fun splitCols(editor: Editor) {
        val session = sessionOf(editor)
        mutate(editor, { it.splitCols(session.selected) })
        session.selected = emptySet()
    }

    fun splitRows(editor: Editor) {
        val session = sessionOf(editor)
        mutate(editor, { it.splitRows(session.selected) })
        session.selected = emptySet()
    }

    fun recolor(editor: Editor, color: Rgba) {
        val table = sessionOf(editor).table ?: return
        if (!live(editor, table)) {
            endEdit(editor, reselect = false)
            return
        }
        val before = DrawStyle.of(table) ?: return
        if (before.color == color) return
        DrawStyle(color, before.width).applyTo(table)
        editor.history.push(RestyleItems(listOf(RestyleItems.Entry(table, before, DrawStyle(color, before.width)))))
        finish(editor, pageOf(editor, table) ?: return)
    }

    private fun mutate(
        editor: Editor,
        nextSpec: (FreeTableSpec) -> FreeTableSpec?,
        nextBox: (ShapeItem, FreeTableSpec) -> Rect? = { _, _ -> null },
        map: (FreeTableSpan) -> FreeTableSpan? = { it },
    ) {
        val session = sessionOf(editor)
        val table = session.table ?: return
        if (!live(editor, table, session.pageIndex)) {
            endEdit(editor, reselect = false)
            return
        }
        val page = editor.state.document.pages[session.pageIndex]
        val beforeSpec = FreeTableContent.specOf(table)
        val afterSpec = nextSpec(beforeSpec) ?: return
        val beforeBox = table.box
        val afterBox = nextBox(table, afterSpec) ?: beforeBox
        val spec = when {
            kotlin.math.abs(afterBox.w - beforeBox.w) > 1e-9 ->
                afterSpec.withLastColPixels(afterBox.w, afterBox.w - afterSpec.cols.dropLast(1).sum() * beforeBox.w)
            kotlin.math.abs(afterBox.h - beforeBox.h) > 1e-9 ->
                afterSpec.withLastRowPixels(afterBox.h, afterBox.h - afterSpec.rows.dropLast(1).sum() * beforeBox.h)
            else -> afterSpec
        }
        val occupants = FreeTableContent.occupants(table, page.items, includeHidden = true)
        val gone = occupants.filter { map(it.cell) == null }.map { it.item }
        val kept = occupants.filter { map(it.cell) != null }.map { it.item }
        val moving = identitySet(listOf(table) + kept)
        val glue = GlueFollow.of(moving, page.items, { item -> page.items.any { it === item } }, rigid = false)
        val transformed = ArrayList<CanvasItem>(moving.size + glue.items.size)
        transformed.addAll(moving)
        for (item in glue.items) if (item !in moving) transformed.add(item)
        val before = transformed.map { it.snapshotGeometry() }
        table.adj = spec.encode()
        table.start = afterBox.topLeft
        table.end = Pt(afterBox.right, afterBox.bottom)
        FreeTableContent.follow(table, beforeBox, beforeSpec, afterBox, spec, occupants, map)
        glue.follow(Affine.IDENTITY)
        val after = transformed.map { it.snapshotGeometry() }
        val cmds = ArrayList<com.xnotes.core.history.Command>(2)
        cmds.add(TransformItems(transformed, before, after))
        if (gone.isNotEmpty()) {
            page.items.removeAll { item -> gone.any { it === item } }
            cmds.add(EraseItems(gone.map { page to it }))
        }
        editor.history.push(if (cmds.size == 1) cmds[0] else CompositeCommand(cmds))
        session.selected = session.selected.mapNotNull(map).toSet()
        finish(editor, page)
    }

    private fun finish(editor: Editor, page: Page) {
        editor.state.document.dirty = true
        editor.state.invalidatePage(page)
        editor.refreshContent()
        editor.view.requestRender()
    }

    private fun bind(session: Session, editor: Editor) {
        val doc = editor.state.document
        if (session.document === doc) return
        session.document = doc
        session.inserting = false
        session.editing = false
        session.table = null
        session.selected = emptySet()
        session.guide = null
    }

    private fun pageIndexOf(editor: Editor, table: ShapeItem): Int? {
        val pages = editor.state.document.pages
        for (i in pages.indices) if (pages[i].items.any { it === table }) return i
        return null
    }

    private fun pageOf(editor: Editor, table: ShapeItem): Page? {
        val i = pageIndexOf(editor, table) ?: return null
        return editor.state.document.pages[i]
    }

    private fun fittedSize(spec: FreeTableSpec, cover: Rect, seen: Rect): Pair<Double, Double> {
        val aspect = spec.colCount.toDouble() / spec.rowCount.toDouble()
        val maxW = min(seen.w, cover.w) * 0.85
        val maxH = min(seen.h, cover.h) * 0.85
        var w = maxW
        var h = w / aspect
        if (h > maxH) {
            h = maxH
            w = h * aspect
        }
        return w.coerceAtLeast(48.0) to h.coerceAtLeast(48.0)
    }

    private fun minCellPx(editor: Editor, span: Double): Double {
        val mm = editor.state.document.dpi / 25.4 * 4.0
        return maxOf(mm, FreeTableSpec.MIN_FRACTION * span)
    }

    private fun identitySet(items: Collection<CanvasItem>): MutableSet<CanvasItem> =
        Collections.newSetFromMap(IdentityHashMap<CanvasItem, Boolean>()).apply { addAll(items) }
}
