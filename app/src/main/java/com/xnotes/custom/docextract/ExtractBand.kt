package com.xnotes.custom.docextract

/**
 * Une droite horizontale sur la pile de pages : [page] (0-based) et [y] fraction de sa hauteur
 * (0 en haut, 1 en bas). Les hauteurs de pages sont déjà ramenées à une largeur commune.
 */
data class ExtractEdge(val page: Int, val y: Double)

/** Morceau de [page] à capturer, en fractions de sa hauteur. */
data class PageSlice(val page: Int, val top: Double, val bottom: Double)

/**
 * Bande verticale délimitée par deux droites horizontales sur une pile de pages.
 * La bande ne peut pas s'étendre sur plus de deux pages consécutives.
 */
class ExtractBand private constructor(
    val heights: DoubleArray,
    val top: ExtractEdge,
    val bottom: ExtractEdge,
) {
    val pageCount: Int get() = heights.size

    val minGap: Double get() = (heights.minOrNull() ?: 1.0).coerceAtLeast(1e-6) * MIN_GAP_FRACTION

    fun total(): Double = heights.sum()

    fun start(page: Int): Double {
        var y = 0.0
        val last = page.coerceIn(0, heights.size)
        for (i in 0 until last) y += heights[i]
        return y
    }

    fun yOf(edge: ExtractEdge): Double {
        if (heights.isEmpty()) return 0.0
        val i = edge.page.coerceIn(0, heights.lastIndex)
        return start(i) + edge.y.coerceIn(0.0, 1.0) * heights[i]
    }

    fun edgeAt(stackY: Double): ExtractEdge {
        if (heights.isEmpty()) return ExtractEdge(0, 0.0)
        val total = total()
        val y = stackY.coerceIn(0.0, total)
        var acc = 0.0
        for (i in heights.indices) {
            val h = heights[i].coerceAtLeast(1e-9)
            val next = acc + h
            if (y <= next || i == heights.lastIndex) {
                return ExtractEdge(i, ((y - acc) / h).coerceIn(0.0, 1.0))
            }
            acc = next
        }
        return ExtractEdge(heights.lastIndex, 1.0)
    }

    fun moveTop(stackY: Double): ExtractBand = of(heights, edgeAt(stackY), bottom, movingTop = true)

    fun moveBottom(stackY: Double): ExtractBand = of(heights, top, edgeAt(stackY), movingTop = false)

    fun placeIn(viewTop: Double, viewBottom: Double): ExtractBand {
        val vis = (viewBottom - viewTop).coerceAtLeast(minGap)
        val h = (vis * 0.5).coerceIn(minGap, vis)
        val mid = (viewTop + viewBottom) / 2.0
        return of(heights, edgeAt(mid - h / 2.0), edgeAt(mid + h / 2.0), movingTop = false)
    }

    fun onScreen(viewTop: Double, viewBottom: Double): Boolean {
        val t = yOf(top)
        val b = yOf(bottom)
        return b > viewTop && t < viewBottom
    }

    fun slices(): List<PageSlice> {
        val t = top
        val b = bottom
        if (t.page == b.page) {
            val topY = t.y.coerceIn(0.0, 1.0)
            val botY = b.y.coerceIn(topY, 1.0)
            return if (botY - topY <= 1e-9) emptyList() else listOf(PageSlice(t.page, topY, botY))
        }
        val out = ArrayList<PageSlice>(2)
        if (1.0 - t.y > 1e-9) out.add(PageSlice(t.page, t.y.coerceIn(0.0, 1.0), 1.0))
        if (b.y > 1e-9) out.add(PageSlice(b.page, 0.0, b.y.coerceIn(0.0, 1.0)))
        return out
    }

    companion object {
        private const val MIN_GAP_FRACTION = 0.02

        fun of(heights: DoubleArray): ExtractBand {
            require(heights.isNotEmpty()) { "need pages" }
            val h = DoubleArray(heights.size) { i -> heights[i].coerceAtLeast(1e-6) }
            return of(h, ExtractEdge(0, 0.25), ExtractEdge(0, 0.75), movingTop = false)
        }

        internal fun of(
            heights: DoubleArray,
            top: ExtractEdge,
            bottom: ExtractEdge,
            movingTop: Boolean,
        ): ExtractBand {
            val (t, b) = tighten(heights, top, bottom, movingTop)
            return ExtractBand(heights, t, b)
        }

        private fun tighten(
            heights: DoubleArray,
            top: ExtractEdge,
            bottom: ExtractEdge,
            movingTop: Boolean,
        ): Pair<ExtractEdge, ExtractEdge> {
            val minGap = (heights.minOrNull() ?: 1.0).coerceAtLeast(1e-6) * MIN_GAP_FRACTION
            val total = heights.sum()
            var tY = yOf(heights, top)
            var bY = yOf(heights, bottom)
            if (bY - tY < minGap) {
                if (movingTop) tY = (bY - minGap).coerceAtLeast(0.0) else bY = (tY + minGap).coerceAtMost(total)
                if (bY - tY < minGap) {
                    tY = 0.0
                    bY = total
                }
            }
            var t = edgeAt(heights, tY)
            var b = edgeAt(heights, bY)
            if (b.page - t.page > 1) {
                if (movingTop) {
                    t = ExtractEdge((b.page - 1).coerceAtLeast(0), 0.0)
                    tY = yOf(heights, t)
                    if (bY - tY < minGap) t = edgeAt(heights, (bY - minGap).coerceAtLeast(0.0))
                } else {
                    b = ExtractEdge((t.page + 1).coerceAtMost(heights.lastIndex), 1.0)
                    bY = yOf(heights, b)
                    if (bY - tY < minGap) b = edgeAt(heights, (tY + minGap).coerceAtMost(total))
                }
            }
            t = edgeAt(heights, yOf(heights, t))
            b = edgeAt(heights, yOf(heights, b))
            if (b.page - t.page > 1) {
                if (movingTop) t = ExtractEdge((b.page - 1).coerceAtLeast(0), 0.0)
                else b = ExtractEdge((t.page + 1).coerceAtMost(heights.lastIndex), 1.0)
            }
            if (yOf(heights, b) - yOf(heights, t) < minGap && total >= minGap) {
                if (movingTop) t = edgeAt(heights, yOf(heights, b) - minGap)
                else b = edgeAt(heights, yOf(heights, t) + minGap)
            }
            if (b.page < t.page || (b.page == t.page && b.y < t.y)) {
                return b to t
            }
            return t to b
        }

        private fun yOf(heights: DoubleArray, edge: ExtractEdge): Double {
            if (heights.isEmpty()) return 0.0
            val i = edge.page.coerceIn(0, heights.lastIndex)
            var y = 0.0
            for (p in 0 until i) y += heights[p]
            return y + edge.y.coerceIn(0.0, 1.0) * heights[i]
        }

        private fun edgeAt(heights: DoubleArray, stackY: Double): ExtractEdge {
            if (heights.isEmpty()) return ExtractEdge(0, 0.0)
            val y = stackY.coerceIn(0.0, heights.sum())
            var acc = 0.0
            for (i in heights.indices) {
                val h = heights[i].coerceAtLeast(1e-9)
                val next = acc + h
                if (y <= next || i == heights.lastIndex) {
                    return ExtractEdge(i, ((y - acc) / h).coerceIn(0.0, 1.0))
                }
                acc = next
            }
            return ExtractEdge(heights.lastIndex, 1.0)
        }
    }
}
