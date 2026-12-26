package com.xnotes.custom.freetable

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xnotes.R
import com.xnotes.core.geometry.Pt
import com.xnotes.core.model.ShapeItem
import com.xnotes.ui.ColorPickerPopup
import com.xnotes.ui.Editor
import com.xnotes.ui.LocalToolbarCover
import com.xnotes.ui.Tooltip
import com.xnotes.ui.barPill
import com.xnotes.ui.keepsTouches
import com.xnotes.ui.theme.LocalPalette
import com.xnotes.ui.theme.toComposeColor
import kotlin.math.abs
import kotlin.math.roundToInt

/** Bouton « Modifier le tableau » et chrome d'édition (poignées, cases, barre d'actions). */
@Composable
fun FreeTableOverlay(editor: Editor) {
    val session = FreeTables.sessionOf(editor)
    editor.contentVersion
    editor.hasSelection
    if (editor.readOnly || editor.canvasOpen) {
        if (session.editing) FreeTables.endEdit(editor, reselect = false)
        return
    }
    if (session.editing && !FreeTables.live(editor)) {
        FreeTables.endEdit(editor, reselect = false)
        return
    }
    if (session.editing) {
        BackHandler { FreeTables.endEdit(editor) }
        EditChrome(editor, session)
    } else if (FreeTables.selectedTable(editor) != null) {
        EditButton(editor)
    }
}

@Composable
private fun EditButton(editor: Editor) {
    val label = stringResource(R.string.free_table_edit)
    val palette = LocalPalette.current
    Box(Modifier.fillMaxSize()) {
        Tooltip(
            label,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(LocalToolbarCover.current)
                .padding(bottom = 12.dp),
        ) {
            Row(
                Modifier
                    .height(44.dp)
                    .barPill()
                    .keepsTouches()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { FreeTables.beginEdit(editor) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(com.xnotes.ui.icons.XnotesIcons.tableEdit, label, tint = palette.textDim.toComposeColor(), modifier = Modifier.size(20.dp))
                Text(label, color = palette.text.toComposeColor(), fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun EditChrome(editor: Editor, session: FreeTables.Session) {
    val table = session.table ?: return
    val pageIndex = session.pageIndex
    var viewTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(table, pageIndex) {
        var sx = editor.state.scrollX
        var sy = editor.state.scrollY
        var z = editor.state.zoom
        var rot = editor.state.rotationDeg
        while (true) {
            withFrameNanos { }
            if (sx != editor.state.scrollX || sy != editor.state.scrollY || z != editor.state.zoom || rot != editor.state.rotationDeg) {
                sx = editor.state.scrollX
                sy = editor.state.scrollY
                z = editor.state.zoom
                rot = editor.state.rotationDeg
                viewTick++
            }
        }
    }
    viewTick
    editor.contentVersion
    val spec = FreeTableContent.specOf(table)
    val palette = LocalPalette.current
    val density = LocalDensity.current
    val accent = palette.accent.toComposeColor()
    val pad = with(density) { 18.dp.toPx() } / editor.state.zoom.toFloat()
    val corners = listOf(
        Pt(table.box.left, table.box.top),
        Pt(table.box.right, table.box.top),
        Pt(table.box.right, table.box.bottom),
        Pt(table.box.left, table.box.bottom),
    ).map { pageToView(editor, pageIndex, FreeTableContent.pageOf(table, it)) }
    val selected = session.selected
    val guide = session.guide

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val path = Path()
            if (corners.size == 4) {
                path.moveTo(corners[0].x, corners[0].y)
                for (i in 1 until 4) path.lineTo(corners[i].x, corners[i].y)
                path.close()
                drawPath(path, accent, style = Stroke(2.dp.toPx()))
            }
            for (cell in selected) {
                val r = FreeTableContent.cellRect(table, cell)
                val quad = listOf(
                    Pt(r.left, r.top), Pt(r.right, r.top), Pt(r.right, r.bottom), Pt(r.left, r.bottom),
                ).map { pageToView(editor, pageIndex, FreeTableContent.pageOf(table, it)) }
                val p = Path()
                p.moveTo(quad[0].x, quad[0].y)
                for (i in 1 until 4) p.lineTo(quad[i].x, quad[i].y)
                p.close()
                drawPath(p, accent.copy(alpha = 0.22f))
            }
            if (guide != null) {
                val bar = 3.dp.toPx()
                if (guide.vertical) {
                    drawLine(accent, Offset(guide.x, corners.minOf { it.y }), Offset(guide.x, corners.maxOf { it.y }), bar)
                } else {
                    drawLine(accent, Offset(corners.minOf { it.x }, guide.y), Offset(corners.maxOf { it.x }, guide.y), bar)
                }
            }
        }

        if (corners.size == 4) {
            val minX = corners.minOf { it.x }
            val minY = corners.minOf { it.y }
            val maxX = corners.maxOf { it.x }
            val maxY = corners.maxOf { it.y }
            val wPx = (maxX - minX).coerceAtLeast(1f)
            val hPx = (maxY - minY).coerceAtLeast(1f)
            Box(
                Modifier
                    .offset { IntOffset(minX.roundToInt(), minY.roundToInt()) }
                    .size(with(density) { wPx.toDp() }, with(density) { hPx.toDp() })
                    .pointerInput(table, pageIndex, viewTick) {
                        var origin: FreeTableSpan? = null
                        detectDragGestures(
                            onDragStart = { off ->
                                origin = hitCell(editor, table, pageIndex, Offset(minX + off.x, minY + off.y))
                                origin?.let { session.selected = setOf(it) }
                            },
                            onDragEnd = { origin = null },
                            onDragCancel = { origin = null },
                        ) { change, _ ->
                            change.consume()
                            val cell = hitCell(editor, table, pageIndex, Offset(minX + change.position.x, minY + change.position.y)) ?: return@detectDragGestures
                            val a = origin ?: cell
                            session.selected = cellsInRect(spec, a, cell)
                        }
                    },
            )
        }

        val plusOut = pad * 2.2f
        for (c in 0..spec.colCount) {
            key("cp", c) {
                val p = viewOf(editor, table, pageIndex, spec.colBoundaryX(table.box, c), table.box.top - plusOut)
                PlusButton(p.x, p.y) { FreeTables.insertCol(editor, c) }
            }
        }
        for (r in 0..spec.rowCount) {
            key("rp", r) {
                val p = viewOf(editor, table, pageIndex, table.box.left - plusOut, spec.rowBoundaryY(table.box, r))
                PlusButton(p.x, p.y) { FreeTables.insertRow(editor, r) }
            }
        }
        for (c in 0 until spec.colCount) {
            val x = (spec.colBoundaryX(table.box, c) + spec.colBoundaryX(table.box, c + 1)) / 2.0
            val p = viewOf(editor, table, pageIndex, x, table.box.top - pad)
            key("cg", c) {
            Grip(
                p.x, p.y, vertical = false,
                onDelete = { FreeTables.deleteCol(editor, c) },
                onDragStart = { session.guide = FreeTables.Guide(true, c, c, p.x, p.y) },
                onDrag = { d -> session.guide = session.guide?.let { it.copy(x = it.x + d.x, y = it.y + d.y) } },
                onDragEnd = {
                    val g = session.guide
                    session.guide = null
                    if (g != null) finishMoveCol(editor, table, spec, g)
                },
                onDragCancel = { session.guide = null },
            )
            }
        }
        for (r in 0 until spec.rowCount) {
            val y = (spec.rowBoundaryY(table.box, r) + spec.rowBoundaryY(table.box, r + 1)) / 2.0
            val p = viewOf(editor, table, pageIndex, table.box.left - pad * 1.6f, y)
            key("rg", r) {
            Grip(
                p.x, p.y, vertical = true,
                onDelete = { FreeTables.deleteRow(editor, r) },
                onDragStart = { session.guide = FreeTables.Guide(false, r, r, p.x, p.y) },
                onDrag = { d -> session.guide = session.guide?.let { it.copy(x = it.x + d.x, y = it.y + d.y) } },
                onDragEnd = {
                    val g = session.guide
                    session.guide = null
                    if (g != null) finishMoveRow(editor, table, spec, g)
                },
                onDragCancel = { session.guide = null },
            )
            }
        }
        val edgePad = pad
        for (c in 1 until spec.colCount) {
            val p = viewOf(editor, table, pageIndex, spec.colBoundaryX(table.box, c), table.box.bottom + edgePad)
            key("cw", c) {
            ResizeHandle(p.x, p.y, vertical = true) { start, now, done ->
                session.guide = if (done != null) null else FreeTables.Guide(true, c, c, now.x, now.y)
                if (done == true) {
                    val a = FreeTableContent.localOf(table, viewToPage(editor, pageIndex, start))
                    val b = FreeTableContent.localOf(table, viewToPage(editor, pageIndex, now))
                    FreeTables.resizeColBoundary(editor, c, (b.x - a.x) / table.box.w)
                }
            }
            }
        }
        for (r in 1 until spec.rowCount) {
            val p = viewOf(editor, table, pageIndex, table.box.right + edgePad, spec.rowBoundaryY(table.box, r))
            key("rh", r) {
            ResizeHandle(p.x, p.y, vertical = false) { start, now, done ->
                session.guide = if (done != null) null else FreeTables.Guide(false, r, r, now.x, now.y)
                if (done == true) {
                    val a = FreeTableContent.localOf(table, viewToPage(editor, pageIndex, start))
                    val b = FreeTableContent.localOf(table, viewToPage(editor, pageIndex, now))
                    FreeTables.resizeRowBoundary(editor, r, (b.y - a.y) / table.box.h)
                }
            }
            }
        }
        val lastCol = viewOf(editor, table, pageIndex, table.box.right, table.box.bottom + edgePad)
        ResizeHandle(lastCol.x, lastCol.y, vertical = true) { _, now, done ->
            session.guide = if (done != null) null else FreeTables.Guide(true, spec.colCount, spec.colCount, now.x, now.y)
            if (done == true) {
                val b = FreeTableContent.localOf(table, viewToPage(editor, pageIndex, now))
                val last = b.x - spec.colBoundaryX(table.box, spec.colCount - 1)
                FreeTables.resizeLastCol(editor, last)
            }
        }
        val lastRow = viewOf(editor, table, pageIndex, table.box.right + edgePad, table.box.bottom)
        ResizeHandle(lastRow.x, lastRow.y, vertical = false) { _, now, done ->
            session.guide = if (done != null) null else FreeTables.Guide(false, spec.rowCount, spec.rowCount, now.x, now.y)
            if (done == true) {
                val b = FreeTableContent.localOf(table, viewToPage(editor, pageIndex, now))
                val last = b.y - spec.rowBoundaryY(table.box, spec.rowCount - 1)
                FreeTables.resizeLastRow(editor, last)
            }
        }

        ActionBar(editor, session, spec)
    }
}

@Composable
private fun BoxScope.ActionBar(editor: Editor, session: FreeTables.Session, spec: FreeTableSpec) {
    val selected = session.selected
    val canMerge = spec.merge(selected) != null
    val canUnmerge = spec.unmerge(selected) != null
    val canSplitCols = spec.splitCols(selected) != null
    val canSplitRows = spec.splitRows(selected) != null
    var colorOpen by remember { mutableStateOf(false) }
    Row(
        Modifier
            .align(Alignment.BottomCenter)
            .padding(LocalToolbarCover.current)
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .barPill()
            .keepsTouches()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Chip(stringResource(R.string.merge), canMerge) { FreeTables.merge(editor) }
        Chip(stringResource(R.string.free_table_unmerge), canUnmerge) { FreeTables.unmerge(editor) }
        Chip(stringResource(R.string.free_table_split_cols), canSplitCols) { FreeTables.splitCols(editor) }
        Chip(stringResource(R.string.free_table_split_rows), canSplitRows) { FreeTables.splitRows(editor) }
        Box {
            Chip(stringResource(R.string.table_line_colour), true) { colorOpen = true }
            if (colorOpen) {
                val table = session.table
                ColorPickerPopup(table?.strokeRgba, editor.recentColors, { colorOpen = false }) { c ->
                    FreeTables.recolor(editor, c)
                    colorOpen = false
                }
            }
        }
        Chip(stringResource(R.string.done), true) { FreeTables.endEdit(editor) }
    }
}

@Composable
private fun Chip(label: String, enabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Box(
        Modifier
            .height(36.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (enabled) palette.bg.toComposeColor() else palette.bg.toComposeColor().copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = (if (enabled) palette.text else palette.disabled).toComposeColor(), fontSize = 13.sp, maxLines = 1)
    }
}

@Composable
private fun PlusButton(x: Float, y: Float, onClick: () -> Unit) {
    val palette = LocalPalette.current
    Centered(x, y, 22.dp, 22.dp, Modifier.clip(CircleShape).background(palette.accent.toComposeColor()).clickable(onClick = onClick), tip = stringResource(R.string.insert)) {
        Icon(Icons.Filled.Add, stringResource(R.string.insert), tint = palette.bg.toComposeColor(), modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun Grip(
    x: Float,
    y: Float,
    vertical: Boolean,
    onDelete: () -> Unit,
    onDragStart: () -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    val palette = LocalPalette.current
    val shape = MaterialTheme.shapes.medium
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    val cancel by rememberUpdatedState(onDragCancel)
    Centered(
        x, y, 52.dp, 22.dp,
        Modifier
            .clip(shape)
            .background(palette.menuBg.toComposeColor())
            .border(1.dp, palette.border.toComposeColor(), shape)
            .keepsTouches(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tooltip(stringResource(R.string.move)) {
                Box(
                    Modifier
                        .size(28.dp, 22.dp)
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { start() },
                                onDragEnd = { end() },
                                onDragCancel = { cancel() },
                            ) { change, amount ->
                                change.consume()
                                move(amount)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.DragIndicator,
                        stringResource(R.string.move),
                        tint = palette.textDim.toComposeColor(),
                        modifier = Modifier.size(16.dp).rotate(if (vertical) 0f else 90f),
                    )
                }
            }
            Tooltip(stringResource(R.string.delete)) {
                Box(Modifier.size(24.dp, 22.dp).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Close, stringResource(R.string.delete), tint = palette.text.toComposeColor(), modifier = Modifier.size(14.dp))
                }
            }
        }
    }
}

@Composable
private fun ResizeHandle(x: Float, y: Float, vertical: Boolean, onChange: (start: Offset, now: Offset, done: Boolean?) -> Unit) {
    val palette = LocalPalette.current
    val change by rememberUpdatedState(onChange)
    var start by remember { mutableStateOf<Offset?>(null) }
    var now by remember { mutableStateOf(Offset.Zero) }
    fun emit(done: Boolean?) {
        val s = start ?: return
        change(s, now, done)
        if (done != null) start = null
    }
    DisposableEffect(Unit) { onDispose { emit(true) } }
    Centered(
        x, y, if (vertical) 22.dp else 34.dp, if (vertical) 34.dp else 22.dp,
        Modifier
            .keepsTouches()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {
                        start = Offset(x, y)
                        now = Offset(x, y)
                    },
                    onDragEnd = { emit(true) },
                    onDragCancel = { emit(false) },
                ) { c, amount ->
                    c.consume()
                    now = Offset(now.x + amount.x, now.y + amount.y)
                    emit(null)
                }
            },
    ) {
        Box(
            Modifier
                .size(if (vertical) 8.dp else 24.dp, if (vertical) 24.dp else 8.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(palette.accent.toComposeColor()),
        )
    }
}

@Composable
private fun Centered(
    x: Float,
    y: Float,
    w: Dp,
    h: Dp,
    modifier: Modifier = Modifier,
    tip: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val density = LocalDensity.current
    val wp = with(density) { w.toPx() }
    val hp = with(density) { h.toPx() }
    val place = Modifier.offset { IntOffset((x - wp / 2f).roundToInt(), (y - hp / 2f).roundToInt()) }
    if (tip == null) {
        Box(place.size(w, h).then(modifier), contentAlignment = Alignment.Center, content = content)
    } else {
        Tooltip(tip, place) { Box(Modifier.size(w, h).then(modifier), contentAlignment = Alignment.Center, content = content) }
    }
}

private fun pageToView(editor: Editor, pageIndex: Int, p: Pt): Offset {
    val c = editor.state.fromPageSpace(pageIndex, p)
    val v = editor.state.contentToViewport(c)
    return Offset(v.x.toFloat(), v.y.toFloat())
}

private fun viewToPage(editor: Editor, pageIndex: Int, o: Offset): Pt {
    val c = editor.state.viewportToContent(Pt(o.x.toDouble(), o.y.toDouble()))
    return editor.state.toPageSpace(pageIndex, c)
}

private fun viewOf(editor: Editor, table: ShapeItem, pageIndex: Int, x: Double, y: Double): Offset =
    pageToView(editor, pageIndex, FreeTableContent.pageOf(table, Pt(x, y)))

private fun hitCell(editor: Editor, table: ShapeItem, pageIndex: Int, pos: Offset): FreeTableSpan? =
    FreeTableContent.hit(table, viewToPage(editor, pageIndex, pos))

private fun cellsInRect(spec: FreeTableSpec, a: FreeTableSpan, b: FreeTableSpan): Set<FreeTableSpan> {
    val r0 = minOf(a.row, b.row)
    val r1 = maxOf(a.row + a.rowSpan, b.row + b.rowSpan)
    val c0 = minOf(a.col, b.col)
    val c1 = maxOf(a.col + a.colSpan, b.col + b.colSpan)
    return spec.visualCells().filter { it.row < r1 && it.row + it.rowSpan > r0 && it.col < c1 && it.col + it.colSpan > c0 }.toSet()
}

private fun finishMoveCol(editor: Editor, table: ShapeItem, spec: FreeTableSpec, guide: FreeTables.Guide) {
    val local = FreeTableContent.localOf(table, viewToPage(editor, sessionPage(editor), Offset(guide.x, guide.y)))
    val xs = (0..spec.colCount).map { spec.colBoundaryX(table.box, it) }
    val b = xs.indices.minByOrNull { abs(xs[it] - local.x) } ?: return
    val to = if (b > guide.from) b - 1 else b
    if (to != guide.from) FreeTables.moveCol(editor, guide.from, to)
}

private fun finishMoveRow(editor: Editor, table: ShapeItem, spec: FreeTableSpec, guide: FreeTables.Guide) {
    val local = FreeTableContent.localOf(table, viewToPage(editor, sessionPage(editor), Offset(guide.x, guide.y)))
    val ys = (0..spec.rowCount).map { spec.rowBoundaryY(table.box, it) }
    val b = ys.indices.minByOrNull { abs(ys[it] - local.y) } ?: return
    val to = if (b > guide.from) b - 1 else b
    if (to != guide.from) FreeTables.moveRow(editor, guide.from, to)
}

private fun sessionPage(editor: Editor): Int = FreeTables.sessionOf(editor).pageIndex
