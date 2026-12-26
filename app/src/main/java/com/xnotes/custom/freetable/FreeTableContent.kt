package com.xnotes.custom.freetable

import com.xnotes.canvas.Selected
import com.xnotes.core.geometry.Pt
import com.xnotes.core.geometry.Rect
import com.xnotes.core.model.AudioItem
import com.xnotes.core.model.CanvasItem
import com.xnotes.core.model.ConnectorItem
import com.xnotes.core.model.ShapeItem
import com.xnotes.custom.masklayer.MaskLayer
import java.util.Collections
import java.util.IdentityHashMap

/** Appartenance des éléments aux cases, et extension de la sélection. */
object FreeTableContent {

    class Occupant(val item: CanvasItem, val cell: FreeTableSpan, val rect: Rect)

    fun isTable(item: CanvasItem): Boolean = item is ShapeItem && item.shape === FreeTableKind

    fun specOf(table: ShapeItem): FreeTableSpec = FreeTableSpec.decode(table.adj)

    fun localOf(table: ShapeItem, page: Pt): Pt = table.flip.map(table.toLocal(page), table.box)

    fun pageOf(table: ShapeItem, local: Pt): Pt = table.toPage(table.flip.map(local, table.box))

    fun hit(table: ShapeItem, page: Pt): FreeTableSpan? = specOf(table).hit(table.box, localOf(table, page))

    fun cellRect(table: ShapeItem, cell: FreeTableSpan): Rect = specOf(table).cellRect(table.box, cell)

    fun belongsTo(table: ShapeItem, item: CanvasItem): Boolean {
        if (item === table || isTable(item) || item is ConnectorItem || item is AudioItem || item.locked) return false
        val box = table.bounds()
        val b = item.bounds()
        if (b.w > box.w + 1e-6 || b.h > box.h + 1e-6) return false
        return hit(table, item.centroid()) != null
    }

    fun occupants(table: ShapeItem, items: Iterable<CanvasItem>, includeHidden: Boolean): List<Occupant> {
        val out = ArrayList<Occupant>()
        for (item in items) {
            if (!includeHidden && MaskLayer.isHidden(item)) continue
            if (!belongsTo(table, item)) continue
            val cell = hit(table, item.centroid()) ?: continue
            out.add(Occupant(item, cell, cellRect(table, cell)))
        }
        return out
    }

    fun expand(picked: List<Selected>, all: Iterable<Selected>): List<Selected> {
        val have = identitySet(picked.map { it.item })
        val extra = ArrayList<Selected>()
        for (sel in picked) {
            val table = sel.item as? ShapeItem ?: continue
            if (!isTable(table)) continue
            for (other in all) {
                if (other.pageIndex != sel.pageIndex) continue
                if (other.item in have) continue
                if (!belongsTo(table, other.item)) continue
                have.add(other.item)
                extra.add(other)
            }
        }
        return if (extra.isEmpty()) picked else picked + extra
    }

    fun follow(
        table: ShapeItem,
        beforeBox: Rect,
        beforeSpec: FreeTableSpec,
        afterBox: Rect,
        afterSpec: FreeTableSpec,
        occupants: List<Occupant>,
        map: (FreeTableSpan) -> FreeTableSpan?,
    ): Pair<List<CanvasItem>, List<CanvasItem>> {
        val kept = ArrayList<CanvasItem>()
        val gone = ArrayList<CanvasItem>()
        for (o in occupants) {
            val next = map(o.cell)
            if (next == null) {
                gone.add(o.item)
                continue
            }
            val old = beforeSpec.cellRect(beforeBox, o.cell)
            val now = afterSpec.cellRect(afterBox, next)
            val dx = now.left - old.left
            val dy = now.top - old.top
            if (dx != 0.0 || dy != 0.0) o.item.translate(dx, dy)
            kept.add(o.item)
        }
        return kept to gone
    }

    private fun identitySet(items: Collection<CanvasItem>): MutableSet<CanvasItem> =
        Collections.newSetFromMap(IdentityHashMap<CanvasItem, Boolean>()).apply { addAll(items) }
}
