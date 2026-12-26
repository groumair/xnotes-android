package com.xnotes.custom.freetable

import com.xnotes.core.geometry.Pt
import com.xnotes.core.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FreeTableSpecTest {

    private val box = Rect(0.0, 0.0, 120.0, 90.0)

    private fun near(want: Double, got: Double) = assertEquals(want, got, 1e-9)

    private fun same(a: List<Double>, b: List<Double>) {
        assertEquals(a.size, b.size)
        for (i in a.indices) near(a[i], b[i])
    }

    @Test fun aDefaultGridHasEvenFractionsAndNoMerges() {
        val g = FreeTableSpec.grid(3, 4)
        assertEquals(3, g.rowCount)
        assertEquals(4, g.colCount)
        same(List(4) { 0.25 }, g.cols)
        same(List(3) { 1.0 / 3.0 }, g.rows)
        assertTrue(g.spans.isEmpty())
        assertEquals(12, g.visualCells().size)
    }

    @Test fun encodeThenDecodeRoundTripsMergesAndFractions() {
        val merged = FreeTableSpec.grid(3, 3).merge(
            listOf(FreeTableSpan(0, 0), FreeTableSpan(0, 1), FreeTableSpan(1, 0), FreeTableSpan(1, 1)),
        )!!
        val back = FreeTableSpec.decode(merged.encode())
        same(merged.cols, back.cols)
        same(merged.rows, back.rows)
        assertEquals(merged.spans, back.spans)
    }

    @Test fun decodeFallsBackToAThreeByThreeOnJunk() {
        val fallback = FreeTableSpec.grid(3, 3)
        assertEquals(fallback, FreeTableSpec.decode(null))
        assertEquals(fallback, FreeTableSpec.decode(doubleArrayOf()))
        assertEquals(fallback, FreeTableSpec.decode(doubleArrayOf(2.0, 3.0, 3.0)))
        assertEquals(fallback, FreeTableSpec.decode(doubleArrayOf(1.0, 99.0, 3.0)))
        assertEquals(fallback, FreeTableSpec.decode(doubleArrayOf(1.0, 2.0, 2.0, 0.5)))
        assertEquals(fallback, FreeTableSpec.decode(doubleArrayOf(1.0, 2.0, 2.0, 0.5, 0.5, 0.5, Double.NaN)))
    }

    @Test fun decodeDropsOverlappingAndOutOfRangeMerges() {
        val adj = FreeTableSpec.grid(2, 2).encode() + doubleArrayOf(
            0.0, 0.0, 2.0, 2.0,
            0.0, 0.0, 1.0, 2.0,
            5.0, 0.0, 1.0, 1.0,
        )
        val spec = FreeTableSpec.decode(adj)
        assertEquals(listOf(FreeTableSpan(0, 0, 2, 2)), spec.spans)
    }

    @Test fun insertColSplitsTheNeighbourAndShiftsLaterCells() {
        val g = FreeTableSpec.grid(2, 2).insertCol(1)!!
        assertEquals(3, g.colCount)
        near(0.5, g.cols[0])
        near(0.25, g.cols[1])
        near(0.25, g.cols[2])
        val merged = FreeTableSpec.grid(1, 2).merge(listOf(FreeTableSpan(0, 0), FreeTableSpan(0, 1)))!!.insertCol(1)!!
        assertEquals(FreeTableSpan(0, 0, 1, 3), merged.spans.single())
    }

    @Test fun insertIsRefusedAtTheCap() {
        assertNull(FreeTableSpec.grid(1, FreeTableSpec.MAX_COLS).insertCol(0))
        assertNull(FreeTableSpec.grid(FreeTableSpec.MAX_ROWS, 1).insertRow(0))
    }

    @Test fun deleteColGivesItsWidthToANeighbourAndDropsItsMerge() {
        val g = FreeTableSpec.grid(1, 3).deleteCol(1)!!
        assertEquals(2, g.colCount)
        near(2.0 / 3.0, g.cols[0])
        near(1.0 / 3.0, g.cols[1])
        assertNull(FreeTableSpec.grid(1, 1).deleteCol(0))
    }

    @Test fun moveColReordersWidthsAndOrigins() {
        val g = FreeTableSpec.grid(1, 3).moveCol(0, 2)!!
        same(listOf(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0), g.cols)
        assertEquals(2, FreeTableSpec.moveIndex(0, 0, 2))
        assertEquals(0, FreeTableSpec.moveIndex(1, 0, 2))
        assertEquals(1, FreeTableSpec.moveIndex(2, 0, 2))
    }

    @Test fun moveIsRefusedWhenItWouldCutAMerge() {
        val merged = FreeTableSpec.grid(1, 3).merge(listOf(FreeTableSpan(0, 0), FreeTableSpan(0, 1)))!!
        assertNull(merged.moveCol(0, 2))
        assertNull(merged.moveCol(2, 0))
    }

    @Test fun resizeTradesSpaceBetweenNeighboursAndKeepsTheFloor() {
        val g = FreeTableSpec.grid(1, 2).resizeColBoundary(1, 0.1)!!
        near(0.6, g.cols[0])
        near(0.4, g.cols[1])
        val tight = FreeTableSpec.grid(1, 2).resizeColBoundary(1, -1.0)!!
        assertTrue(tight.cols[0] >= FreeTableSpec.MIN_FRACTION - 1e-9)
        assertTrue(tight.cols[1] >= FreeTableSpec.MIN_FRACTION - 1e-9)
        near(1.0, tight.cols.sum())
    }

    @Test fun lastColPixelResizeLeavesTheOthersInPlace() {
        val g = FreeTableSpec.grid(1, 2).withLastColPixels(100.0, 75.0)
        near(0.4, g.cols[0])
        near(0.6, g.cols[1])
    }

    @Test fun mergeNeedsAFilledRectangle() {
        val g = FreeTableSpec.grid(2, 2)
        val full = g.merge(listOf(FreeTableSpan(0, 0), FreeTableSpan(0, 1), FreeTableSpan(1, 0), FreeTableSpan(1, 1)))!!
        assertEquals(FreeTableSpan(0, 0, 2, 2), full.spans.single())
        assertNull(g.merge(listOf(FreeTableSpan(0, 0), FreeTableSpan(1, 1))))
        assertNull(g.merge(listOf(FreeTableSpan(0, 0))))
    }

    @Test fun unmergeDropsTheOverlappingSpans() {
        val merged = FreeTableSpec.grid(2, 2).merge(
            listOf(FreeTableSpan(0, 0), FreeTableSpan(0, 1), FreeTableSpan(1, 0), FreeTableSpan(1, 1)),
        )!!
        val back = merged.unmerge(listOf(FreeTableSpan(0, 0, 2, 2)))!!
        assertTrue(back.spans.isEmpty())
        assertEquals(4, back.visualCells().size)
    }

    @Test fun splitColsBreaksAWideCellThenInsertsOtherwise() {
        val merged = FreeTableSpec.grid(1, 2).merge(listOf(FreeTableSpan(0, 0), FreeTableSpan(0, 1)))!!
        val split = merged.splitCols(listOf(FreeTableSpan(0, 0, 1, 2)))!!
        assertTrue(split.spans.isEmpty())
        val inserted = FreeTableSpec.grid(1, 2).splitCols(listOf(FreeTableSpan(0, 0)))!!
        assertEquals(3, inserted.colCount)
    }

    @Test fun innerSegmentsSkipBridgesAcrossAMerge() {
        val merged = FreeTableSpec.grid(2, 2).merge(listOf(FreeTableSpan(0, 0), FreeTableSpan(0, 1)))!!
        val segs = merged.innerSegments(box)
        val vertical = segs.filter { abs(it.first.x - it.second.x) < 1e-9 }
        assertTrue(vertical.none { it.first.y < 45.0 && it.second.y <= 45.0 + 1e-9 })
        assertTrue(merged.hit(box, Pt(10.0, 10.0)) == FreeTableSpan(0, 0, 1, 2))
    }

    @Test fun cellRectUsesTheFractions() {
        val g = FreeTableSpec(listOf(0.25, 0.75), listOf(1.0))
        val r = g.cellRect(box, FreeTableSpan(0, 1))
        near(30.0, r.left)
        near(90.0, r.w)
        near(90.0, r.h)
    }

    @Test fun mapSpanInsertAndDeleteKeepOccupantsWithTheirCell() {
        val cell = FreeTableSpan(0, 1, 1, 1)
        assertEquals(FreeTableSpan(0, 2), FreeTableSpec.mapSpanInsert(cell, 1, col = true))
        assertEquals(FreeTableSpan(0, 0), FreeTableSpec.mapSpanDelete(cell, 1, col = true))
        assertNull(FreeTableSpec.mapSpanDelete(FreeTableSpan(0, 1), 1, col = true))
        assertEquals(FreeTableSpan(0, 2), FreeTableSpec.mapSpanMove(cell, 1, 2, col = true))
    }
}
