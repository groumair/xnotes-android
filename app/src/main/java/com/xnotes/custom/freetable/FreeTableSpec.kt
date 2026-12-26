package com.xnotes.custom.freetable

import com.xnotes.core.geometry.Pt
import com.xnotes.core.geometry.Rect
import kotlin.math.abs
import kotlin.math.roundToInt

/** Une case visuelle : origine (ligne, colonne) et emprise en cases de la grille. */
data class FreeTableSpan(
    val row: Int,
    val col: Int,
    val rowSpan: Int = 1,
    val colSpan: Int = 1,
) {
    fun contains(r: Int, c: Int): Boolean =
        r in row until (row + rowSpan) && c in col until (col + colSpan)

    fun overlaps(o: FreeTableSpan): Boolean =
        row < o.row + o.rowSpan && o.row < row + rowSpan &&
            col < o.col + o.colSpan && o.col < col + colSpan
}

/**
 * Grille d'un tableau : fractions de largeur/hauteur (somme 1) et fusions.
 * Immuable ; les opérations renvoient une copie ou null si elles sont refusées.
 */
data class FreeTableSpec(
    val cols: List<Double>,
    val rows: List<Double>,
    val spans: List<FreeTableSpan> = emptyList(),
) {
    val colCount: Int get() = cols.size
    val rowCount: Int get() = rows.size

    fun cellAt(row: Int, col: Int): FreeTableSpan {
        for (s in spans) if (s.contains(row, col)) return s
        return FreeTableSpan(row, col)
    }

    fun visualCells(): List<FreeTableSpan> {
        val covered = Array(rowCount) { BooleanArray(colCount) }
        val out = ArrayList<FreeTableSpan>(rowCount * colCount)
        for (s in spans) {
            if (!inGrid(s)) continue
            out.add(s)
            for (r in s.row until s.row + s.rowSpan) {
                for (c in s.col until s.col + s.colSpan) covered[r][c] = true
            }
        }
        for (r in 0 until rowCount) {
            for (c in 0 until colCount) {
                if (!covered[r][c]) out.add(FreeTableSpan(r, c))
            }
        }
        return out
    }

    fun cellRect(box: Rect, cell: FreeTableSpan): Rect {
        var x = box.left
        for (i in 0 until cell.col) x += cols.getOrElse(i) { 0.0 } * box.w
        var y = box.top
        for (i in 0 until cell.row) y += rows.getOrElse(i) { 0.0 } * box.h
        var w = 0.0
        for (i in cell.col until cell.col + cell.colSpan) w += cols.getOrElse(i) { 0.0 } * box.w
        var h = 0.0
        for (i in cell.row until cell.row + cell.rowSpan) h += rows.getOrElse(i) { 0.0 } * box.h
        return Rect(x, y, w, h)
    }

    fun hit(box: Rect, local: Pt): FreeTableSpan? {
        val c = colAt(box, local.x) ?: return null
        val r = rowAt(box, local.y) ?: return null
        return cellAt(r, c)
    }

    fun colBoundaryX(box: Rect, index: Int): Double {
        var x = box.left
        for (i in 0 until index) x += cols.getOrElse(i) { 0.0 } * box.w
        return x
    }

    fun rowBoundaryY(box: Rect, index: Int): Double {
        var y = box.top
        for (i in 0 until index) y += rows.getOrElse(i) { 0.0 } * box.h
        return y
    }

    /** Traits intérieurs à tracer : chaque segment évite les fusions. */
    fun innerSegments(box: Rect): List<Pair<Pt, Pt>> {
        val out = ArrayList<Pair<Pt, Pt>>()
        for (c in 1 until colCount) {
            val x = colBoundaryX(box, c)
            var y0 = box.top
            for (r in 0 until rowCount) {
                val y1 = rowBoundaryY(box, r + 1)
                val bridged = spans.any { it.row <= r && r < it.row + it.rowSpan && it.col < c && c < it.col + it.colSpan }
                if (!bridged) out.add(Pt(x, y0) to Pt(x, y1))
                y0 = y1
            }
        }
        for (r in 1 until rowCount) {
            val y = rowBoundaryY(box, r)
            var x0 = box.left
            for (c in 0 until colCount) {
                val x1 = colBoundaryX(box, c + 1)
                val bridged = spans.any { it.col <= c && c < it.col + it.colSpan && it.row < r && r < it.row + it.rowSpan }
                if (!bridged) out.add(Pt(x0, y) to Pt(x1, y))
                x0 = x1
            }
        }
        return out
    }

    fun insertCol(at: Int): FreeTableSpec? {
        if (colCount >= MAX_COLS) return null
        val i = at.coerceIn(0, colCount)
        val widths = cols.toMutableList()
        val steal = if (i >= widths.size) widths.lastIndex else i
        val half = widths[steal] / 2.0
        widths[steal] = widths[steal] - half
        widths.add(i, half)
        val next = spans.map { s ->
            when {
                s.col >= i -> s.copy(col = s.col + 1)
                s.col + s.colSpan > i -> s.copy(colSpan = s.colSpan + 1)
                else -> s
            }
        }
        return copy(cols = normalized(widths), spans = next)
    }

    fun insertRow(at: Int): FreeTableSpec? {
        if (rowCount >= MAX_ROWS) return null
        val i = at.coerceIn(0, rowCount)
        val heights = rows.toMutableList()
        val steal = if (i >= heights.size) heights.lastIndex else i
        val half = heights[steal] / 2.0
        heights[steal] = heights[steal] - half
        heights.add(i, half)
        val next = spans.map { s ->
            when {
                s.row >= i -> s.copy(row = s.row + 1)
                s.row + s.rowSpan > i -> s.copy(rowSpan = s.rowSpan + 1)
                else -> s
            }
        }
        return copy(rows = normalized(heights), spans = next)
    }

    fun deleteCol(col: Int): FreeTableSpec? {
        if (colCount <= 1 || col !in cols.indices) return null
        val gone = cols[col]
        val widths = cols.toMutableList()
        if (col > 0) widths[col - 1] += gone else widths[1] += gone
        widths.removeAt(col)
        return copy(cols = normalized(widths), spans = shiftSpans(spans, deleteCol = col))
    }

    fun deleteRow(row: Int): FreeTableSpec? {
        if (rowCount <= 1 || row !in rows.indices) return null
        val gone = rows[row]
        val heights = rows.toMutableList()
        if (row > 0) heights[row - 1] += gone else heights[1] += gone
        heights.removeAt(row)
        return copy(rows = normalized(heights), spans = shiftSpans(spans, deleteRow = row))
    }

    fun moveCol(from: Int, to: Int): FreeTableSpec? {
        if (from !in cols.indices || to !in cols.indices || from == to) return null
        if (spans.any { it.colSpan > 1 && from in it.col until it.col + it.colSpan }) return null
        if (spans.any { it.colSpan > 1 && to in it.col until it.col + it.colSpan && to != from }) return null
        val widths = cols.toMutableList()
        widths.add(to, widths.removeAt(from))
        val next = spans.map { s -> s.copy(col = moveIndex(s.col, from, to)) }
        return copy(cols = widths, spans = next)
    }

    fun moveRow(from: Int, to: Int): FreeTableSpec? {
        if (from !in rows.indices || to !in rows.indices || from == to) return null
        if (spans.any { it.rowSpan > 1 && from in it.row until it.row + it.rowSpan }) return null
        if (spans.any { it.rowSpan > 1 && to in it.row until it.row + it.rowSpan && to != from }) return null
        val heights = rows.toMutableList()
        heights.add(to, heights.removeAt(from))
        val next = spans.map { s -> s.copy(row = moveIndex(s.row, from, to)) }
        return copy(rows = heights, spans = next)
    }

    /** Les deux colonnes de part et d'autre de la frontière [boundary] (1 until colCount) échangent [delta]. */
    fun resizeColBoundary(boundary: Int, delta: Double): FreeTableSpec? {
        if (boundary !in 1 until colCount) return null
        val w = cols.toMutableList()
        val d = delta.coerceIn(MIN_FRACTION - w[boundary - 1], w[boundary] - MIN_FRACTION)
        if (abs(d) < 1e-12) return this
        w[boundary - 1] += d
        w[boundary] -= d
        return copy(cols = normalized(w))
    }

    fun resizeRowBoundary(boundary: Int, delta: Double): FreeTableSpec? {
        if (boundary !in 1 until rowCount) return null
        val h = rows.toMutableList()
        val d = delta.coerceIn(MIN_FRACTION - h[boundary - 1], h[boundary] - MIN_FRACTION)
        if (abs(d) < 1e-12) return this
        h[boundary - 1] += d
        h[boundary] -= d
        return copy(rows = normalized(h))
    }

    /** Recalcule les fractions pour que seule la dernière colonne change de largeur en pixels. */
    fun withLastColPixels(boxW: Double, lastPx: Double): FreeTableSpec {
        if (boxW <= 0.0 || cols.isEmpty()) return this
        val others = cols.dropLast(1).sum() * boxW
        val last = lastPx.coerceAtLeast(MIN_FRACTION * boxW)
        val total = others + last
        if (total <= 0.0) return this
        val next = cols.dropLast(1).map { it * boxW / total } + (last / total)
        return copy(cols = normalized(next))
    }

    fun withLastRowPixels(boxH: Double, lastPx: Double): FreeTableSpec {
        if (boxH <= 0.0 || rows.isEmpty()) return this
        val others = rows.dropLast(1).sum() * boxH
        val last = lastPx.coerceAtLeast(MIN_FRACTION * boxH)
        val total = others + last
        if (total <= 0.0) return this
        val next = rows.dropLast(1).map { it * boxH / total } + (last / total)
        return copy(rows = normalized(next))
    }

    fun merge(cells: Collection<FreeTableSpan>): FreeTableSpec? {
        if (cells.size < 2) return null
        val r0 = cells.minOf { it.row }
        val r1 = cells.maxOf { it.row + it.rowSpan }
        val c0 = cells.minOf { it.col }
        val c1 = cells.maxOf { it.col + it.colSpan }
        if (r1 <= r0 || c1 <= c0) return null
        val covered = cells.sumOf { it.rowSpan * it.colSpan }
        if (covered != (r1 - r0) * (c1 - c0)) return null
        val merged = FreeTableSpan(r0, c0, r1 - r0, c1 - c0)
        if (merged.rowSpan == 1 && merged.colSpan == 1) return null
        val kept = spans.filterNot { it.overlaps(merged) }
        return copy(spans = kept + merged)
    }

    fun unmerge(cells: Collection<FreeTableSpan>): FreeTableSpec? {
        val drop = spans.filter { s -> cells.any { it.overlaps(s) || it == s } }
        if (drop.isEmpty()) return null
        return copy(spans = spans.filterNot { it in drop })
    }

    fun splitCols(cells: Collection<FreeTableSpan>): FreeTableSpec? {
        val wide = cells.filter { it.colSpan > 1 }
        if (wide.isNotEmpty()) {
            val origins = wide.map { it.row to it.col }.toSet()
            val next = spans.flatMap { s ->
                if (s.row to s.col !in origins) listOf(s)
                else if (s.rowSpan > 1) List(s.colSpan) { i -> FreeTableSpan(s.row, s.col + i, s.rowSpan, 1) }
                else emptyList()
            }
            return copy(spans = next)
        }
        val one = cells.singleOrNull() ?: return null
        return insertCol(one.col + 1)
    }

    fun splitRows(cells: Collection<FreeTableSpan>): FreeTableSpec? {
        val tall = cells.filter { it.rowSpan > 1 }
        if (tall.isNotEmpty()) {
            val origins = tall.map { it.row to it.col }.toSet()
            val next = spans.flatMap { s ->
                if (s.row to s.col !in origins) listOf(s)
                else if (s.colSpan > 1) List(s.rowSpan) { i -> FreeTableSpan(s.row + i, s.col, 1, s.colSpan) }
                else emptyList()
            }
            return copy(spans = next)
        }
        val one = cells.singleOrNull() ?: return null
        return insertRow(one.row + 1)
    }

    fun encode(): DoubleArray {
        val out = ArrayList<Double>(3 + cols.size + rows.size + spans.size * 4)
        out.add(VERSION.toDouble())
        out.add(colCount.toDouble())
        out.add(rowCount.toDouble())
        out.addAll(cols)
        out.addAll(rows)
        for (s in spans) {
            out.add(s.row.toDouble())
            out.add(s.col.toDouble())
            out.add(s.rowSpan.toDouble())
            out.add(s.colSpan.toDouble())
        }
        return out.toDoubleArray()
    }

    private fun inGrid(s: FreeTableSpan): Boolean =
        s.row >= 0 && s.col >= 0 && s.rowSpan >= 1 && s.colSpan >= 1 &&
            s.row + s.rowSpan <= rowCount && s.col + s.colSpan <= colCount

    private fun colAt(box: Rect, x: Double): Int? {
        if (x < box.left - 1e-9 || x > box.right + 1e-9) return null
        var edge = box.left
        for (i in cols.indices) {
            edge += cols[i] * box.w
            if (x <= edge + 1e-9) return i
        }
        return cols.lastIndex
    }

    private fun rowAt(box: Rect, y: Double): Int? {
        if (y < box.top - 1e-9 || y > box.bottom + 1e-9) return null
        var edge = box.top
        for (i in rows.indices) {
            edge += rows[i] * box.h
            if (y <= edge + 1e-9) return i
        }
        return rows.lastIndex
    }

    companion object {
        const val VERSION = 1
        const val MAX_ROWS = 20
        const val MAX_COLS = 12
        const val MIN_FRACTION = 0.04
        const val DEFAULT_ROWS = 3
        const val DEFAULT_COLS = 3

        fun grid(rows: Int, cols: Int): FreeTableSpec {
            val r = rows.coerceIn(1, MAX_ROWS)
            val c = cols.coerceIn(1, MAX_COLS)
            return FreeTableSpec(even(c), even(r))
        }

        fun even(n: Int): List<Double> = List(n) { 1.0 / n }

        fun decode(adj: DoubleArray?): FreeTableSpec {
            val a = adj ?: return grid(DEFAULT_ROWS, DEFAULT_COLS)
            if (a.size < 3) return grid(DEFAULT_ROWS, DEFAULT_COLS)
            val version = asInt(a[0]) ?: return grid(DEFAULT_ROWS, DEFAULT_COLS)
            if (version != VERSION) return grid(DEFAULT_ROWS, DEFAULT_COLS)
            val nCols = asInt(a[1]) ?: return grid(DEFAULT_ROWS, DEFAULT_COLS)
            val nRows = asInt(a[2]) ?: return grid(DEFAULT_ROWS, DEFAULT_COLS)
            if (nCols !in 1..MAX_COLS || nRows !in 1..MAX_ROWS) return grid(DEFAULT_ROWS, DEFAULT_COLS)
            val need = 3 + nCols + nRows
            if (a.size < need) return grid(DEFAULT_ROWS, DEFAULT_COLS)
            val cols = (0 until nCols).map { a[3 + it] }
            val rows = (0 until nRows).map { a[3 + nCols + it] }
            if (cols.any { !it.isFinite() || it <= 0.0 } || rows.any { !it.isFinite() || it <= 0.0 }) {
                return grid(DEFAULT_ROWS, DEFAULT_COLS)
            }
            val rest = a.size - need
            if (rest % 4 != 0) return grid(DEFAULT_ROWS, DEFAULT_COLS)
            val spans = ArrayList<FreeTableSpan>(rest / 4)
            val occupied = Array(nRows) { BooleanArray(nCols) }
            var i = need
            while (i < a.size) {
                val r = asInt(a[i]) ?: return grid(DEFAULT_ROWS, DEFAULT_COLS)
                val c = asInt(a[i + 1]) ?: return grid(DEFAULT_ROWS, DEFAULT_COLS)
                val rs = asInt(a[i + 2]) ?: return grid(DEFAULT_ROWS, DEFAULT_COLS)
                val cs = asInt(a[i + 3]) ?: return grid(DEFAULT_ROWS, DEFAULT_COLS)
                val span = FreeTableSpan(r, c, rs, cs)
                if (span.rowSpan == 1 && span.colSpan == 1) {
                    i += 4
                    continue
                }
                if (r < 0 || c < 0 || rs < 1 || cs < 1 || r + rs > nRows || c + cs > nCols) {
                    i += 4
                    continue
                }
                var clash = false
                for (rr in r until r + rs) {
                    for (cc in c until c + cs) if (occupied[rr][cc]) clash = true
                }
                if (!clash) {
                    spans.add(span)
                    for (rr in r until r + rs) for (cc in c until c + cs) occupied[rr][cc] = true
                }
                i += 4
            }
            return FreeTableSpec(normalized(cols), normalized(rows), spans)
        }

        fun normalized(values: List<Double>): List<Double> {
            if (values.isEmpty()) return values
            val floor = minOf(MIN_FRACTION, 1.0 / values.size)
            if (values.all { it.isFinite() && it >= floor - EPS } && abs(values.sum() - 1.0) < EPS) return values
            var w = values.map { if (it.isFinite() && it > 0.0) it else 0.0 }
            val total = w.sum()
            w = if (total <= 0.0) even(values.size) else w.map { it / total }
            repeat(values.size) {
                val low = w.map { it < floor }
                if (low.none { it }) return w
                val spare = 1.0 - floor * low.count { it }
                val rest = w.filterIndexed { i, _ -> !low[i] }.sum()
                w = w.mapIndexed { i, v -> if (low[i]) floor else if (rest > 0.0) v * spare / rest else v }
            }
            return w
        }

        fun moveIndex(i: Int, from: Int, to: Int): Int {
            if (i == from) return to
            return if (from < to) {
                if (i > from && i <= to) i - 1 else i
            } else {
                if (i >= to && i < from) i + 1 else i
            }
        }

        fun mapSpanInsert(s: FreeTableSpan, at: Int, col: Boolean): FreeTableSpan {
            val origin = if (col) s.col else s.row
            val span = if (col) s.colSpan else s.rowSpan
            val nextOrigin: Int
            val nextSpan: Int
            when {
                origin >= at -> {
                    nextOrigin = origin + 1
                    nextSpan = span
                }
                origin + span > at -> {
                    nextOrigin = origin
                    nextSpan = span + 1
                }
                else -> {
                    nextOrigin = origin
                    nextSpan = span
                }
            }
            return if (col) s.copy(col = nextOrigin, colSpan = nextSpan) else s.copy(row = nextOrigin, rowSpan = nextSpan)
        }

        fun mapSpanDelete(s: FreeTableSpan, at: Int, col: Boolean): FreeTableSpan? {
            val origin = if (col) s.col else s.row
            val span = if (col) s.colSpan else s.rowSpan
            if (origin == at && span == 1) return null
            if (origin > at) {
                return if (col) s.copy(col = origin - 1) else s.copy(row = origin - 1)
            }
            if (origin + span > at) {
                val next = span - 1
                if (next < 1) return null
                return if (col) s.copy(colSpan = next) else s.copy(rowSpan = next)
            }
            return s
        }

        fun mapSpanMove(s: FreeTableSpan, from: Int, to: Int, col: Boolean): FreeTableSpan {
            return if (col) s.copy(col = moveIndex(s.col, from, to)) else s.copy(row = moveIndex(s.row, from, to))
        }

        private fun shiftSpans(
            spans: List<FreeTableSpan>,
            deleteCol: Int = -1,
            deleteRow: Int = -1,
        ): List<FreeTableSpan> = spans.mapNotNull { s ->
            val cols = (s.col until s.col + s.colSpan)
                .filter { it != deleteCol }
                .map { if (deleteCol >= 0 && it > deleteCol) it - 1 else it }
            val rows = (s.row until s.row + s.rowSpan)
                .filter { it != deleteRow }
                .map { if (deleteRow >= 0 && it > deleteRow) it - 1 else it }
            if (cols.isEmpty() || rows.isEmpty()) return@mapNotNull null
            val next = FreeTableSpan(rows.min(), cols.min(), rows.max() - rows.min() + 1, cols.max() - cols.min() + 1)
            if (next.rowSpan == 1 && next.colSpan == 1) null else next
        }

        private fun asInt(v: Double): Int? {
            if (!v.isFinite()) return null
            val i = v.roundToInt()
            return if (abs(v - i) < 1e-6) i else null
        }

        private const val EPS = 1e-9
    }
}
