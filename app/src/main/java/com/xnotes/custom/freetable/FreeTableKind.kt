package com.xnotes.custom.freetable

import com.xnotes.core.geometry.Flip
import com.xnotes.core.geometry.Pt
import com.xnotes.core.geometry.Rect
import com.xnotes.core.shapes.PathRole
import com.xnotes.core.shapes.ShapeGeometry
import com.xnotes.core.shapes.ShapeKind
import com.xnotes.core.shapes.ShapeParams
import com.xnotes.core.shapes.ShapePath

/** Grille à cases, dessinée dans le cadre d'une forme ordinaire. */
object FreeTableKind : ShapeKind("free_table") {
    override val isClosed: Boolean get() = true
    override val pointEditable: Boolean get() = false
    override val takesLabel: Boolean get() = false
    override val flips: Flip get() = Flip.XY
    override val defaultAdj: DoubleArray = FreeTableSpec.grid(FreeTableSpec.DEFAULT_ROWS, FreeTableSpec.DEFAULT_COLS).encode()

    override fun build(box: Rect, p: ShapeParams): ShapeGeometry {
        val spec = FreeTableSpec.decode(p.adj)
        val corners = listOf(Pt(box.left, box.top), Pt(box.right, box.top), Pt(box.right, box.bottom), Pt(box.left, box.bottom))
        val paths = ArrayList<ShapePath>(2)
        paths.add(ShapePath.rect(box, PathRole.OUTLINE))
        val inner = spec.innerSegments(box)
        if (inner.isNotEmpty()) {
            paths.add(ShapePath(inner.map { (a, b) -> ShapePath.lines(listOf(a, b), closed = false) }, PathRole.STROKE_ONLY))
        }
        return ShapeGeometry(paths, corners, ShapeKind.polygonConnections(corners), ShapeKind.inset(box))
    }
}
