package com.xnotes.custom.freetable

import com.xnotes.canvas.Selected
import com.xnotes.core.geometry.Pt
import com.xnotes.core.model.Rgba
import com.xnotes.core.model.ShapeItem
import com.xnotes.core.model.Stroke
import com.xnotes.core.shapes.ShapeKind
import com.xnotes.core.stroke.Sample
import com.xnotes.core.tools.Tool
import com.xnotes.core.tools.ToolDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeTableContentTest {

    private val ink = Rgba(1, 2, 3)

    private fun table() = ShapeItem(FreeTableKind, Pt(0.0, 0.0), Pt(120.0, 90.0), ink, 2.0)

    private fun stroke(x: Double, y: Double, x2: Double = x + 4.0, y2: Double = y + 4.0) = Stroke(
        Tool.PEN,
        ToolDefaults.configFor(Tool.PEN).copy(rgba = ink, baseWidth = 2.0),
        listOf(Sample(x, y, 1.0), Sample(x2, y2, 1.0)),
    )

    @Test fun aStrokeWhoseCentreSitsInACellBelongs() {
        val t = table()
        val inside = stroke(10.0, 10.0)
        val outside = stroke(200.0, 200.0)
        val huge = stroke(0.0, 0.0, 400.0, 400.0)
        val locked = stroke(10.0, 10.0).also { it.locked = true }
        assertTrue(FreeTableContent.belongsTo(t, inside))
        assertFalse(FreeTableContent.belongsTo(t, outside))
        assertFalse(FreeTableContent.belongsTo(t, huge))
        assertFalse(FreeTableContent.belongsTo(t, locked))
        assertFalse(FreeTableContent.belongsTo(t, t))
        assertTrue(FreeTableContent.belongsTo(t, ShapeItem(ShapeKind.RECTANGLE, Pt(10.0, 10.0), Pt(20.0, 20.0), ink)))
        assertFalse(FreeTableContent.belongsTo(t, ShapeItem(FreeTableKind, Pt(10.0, 10.0), Pt(50.0, 40.0), ink)))
    }

    @Test fun expandAddsTheCellContentsOfAPickedTable() {
        val t = table()
        val a = stroke(10.0, 10.0)
        val b = stroke(70.0, 50.0)
        val loose = stroke(400.0, 10.0)
        val picked = listOf(Selected(0, t))
        val all = listOf(Selected(0, t), Selected(0, a), Selected(0, b), Selected(0, loose))
        val expanded = FreeTableContent.expand(picked, all)
        assertEquals(listOf(t, a, b), expanded.map { it.item })
    }

    @Test fun pickingInkAloneDoesNotPullTheTable() {
        val t = table()
        val a = stroke(10.0, 10.0)
        val expanded = FreeTableContent.expand(listOf(Selected(0, a)), listOf(Selected(0, t), Selected(0, a)))
        assertEquals(listOf(a), expanded.map { it.item })
    }

    @Test fun followTranslatesOccupantsWithTheirCellAndDropsDeletedOnes() {
        val t = table()
        val stay = stroke(10.0, 10.0)
        val gone = stroke(50.0, 10.0)
        val before = FreeTableContent.specOf(t)
        val occupants = FreeTableContent.occupants(t, listOf(stay, gone), includeHidden = true)
        val after = before.deleteCol(1)!!
        val (kept, drop) = FreeTableContent.follow(
            t, t.box, before, t.box, after, occupants,
        ) { FreeTableSpec.mapSpanDelete(it, 1, col = true) }
        assertEquals(listOf(stay), kept)
        assertEquals(listOf(gone), drop)
    }
}
