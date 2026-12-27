package com.xnotes.custom.notestyle

import com.xnotes.core.model.Rgba
import com.xnotes.core.tools.ToolbarItem
import com.xnotes.core.tools.ToolbarLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class QuickColorToolbarTest {

    private val global = QuickColors.filled(
        listOf(Rgba(1, 2, 3)),
        listOf(Rgba(4, 5, 6)),
    )

    @Test fun resolvedUsesTheStylePaletteWhenSet() {
        val style = NoteStyle(
            quickColors = QuickColors.filled(listOf(Rgba(9, 9, 9)), listOf(Rgba(8, 8, 8))),
        )
        assertEquals(style.quickColors, QuickColorToolbar.resolved(style, global))
    }

    @Test fun resolvedFallsBackToTheAppPalette() {
        assertEquals(global, QuickColorToolbar.resolved(NoteStyle(), global))
    }

    @Test fun missingQuickColorsSlotsInAfterColors() {
        val raw = ToolbarLayout.DEFAULT.sections.map { s ->
            s.entries.mapNotNull { e ->
                if (e.item == ToolbarItem.QUICK_COLORS) null else e.item.id to e.visible
            }
        }
        val back = ToolbarLayout.fromRaw(raw)
        val sec = back.sections.first { s -> s.entries.any { it.item == ToolbarItem.COLORS } }
        val items = sec.entries.map { it.item }
        assertEquals(items.indexOf(ToolbarItem.COLORS) + 1, items.indexOf(ToolbarItem.QUICK_COLORS))
        assertFalse(ToolbarItem.QUICK_COLORS in ToolbarLayout.CANVAS_ITEMS)
    }
}
