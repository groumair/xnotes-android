package com.xnotes.custom.toolcolors

import com.xnotes.core.model.Rgba
import com.xnotes.core.tools.Tool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ToolColorMemoryTest {

    private val red = Rgba(255, 0, 0)
    private val green = Rgba(0, 255, 0)
    private val blue = Rgba(0, 0, 255)
    private val black = Rgba(0, 0, 0)
    private val swatches = listOf(red, green, blue)

    @Test fun theThreePensKeepSeparateKeys() {
        assertEquals("pen", ToolColorMemory.keyOf(Tool.PEN))
        assertEquals(ToolColorMemory.EPHEMERAL_PEN, ToolColorMemory.keyOf(Tool.PEN, ephemeral = true))
        assertEquals(ToolColorMemory.MASK_PEN, ToolColorMemory.keyOf(Tool.PEN, mask = true))
    }

    @Test fun aPenModeDoesNotLeakOntoOtherTools() {
        assertNull(ToolColorMemory.keyOf(Tool.ERASER, mask = true))
        assertEquals("text_box", ToolColorMemory.keyOf(Tool.TEXT_BOX, ephemeral = true))
    }

    @Test fun onlyToolsWithAColourHaveAKey() {
        val without = Tool.entries.filter { ToolColorMemory.keyOf(it) == null }.toSet()
        assertEquals(
            setOf(Tool.ERASER, Tool.PAN, Tool.SELECT, Tool.LASSO, Tool.SCREENSHOT, Tool.IMAGE, Tool.INSERT_SPACE),
            without,
        )
    }

    @Test fun aSwatchComesBackAsItself() {
        assertEquals(ToolInk(green, 1, true), ToolColorMemory.resolve(ToolInk(green, 1, true), swatches, 3, dark = true))
    }

    @Test fun aColourThatMovedIsFoundAgain() {
        assertEquals(ToolInk(blue, 2, true), ToolColorMemory.resolve(ToolInk(blue, 0, true), swatches, 3, dark = true))
    }

    @Test fun aColourNoSwatchHoldsKeepsItsExactValue() {
        assertEquals(ToolInk(black, -1, true), ToolColorMemory.resolve(ToolInk(black, 1, true), swatches, 3, dark = true))
    }

    @Test fun theOtherThemeGivesThePartnerSwatch() {
        assertEquals(ToolInk(green, 1, false), ToolColorMemory.resolve(ToolInk(black, 1, true), swatches, 3, dark = false))
    }

    @Test fun anExactColourIsTheSameInBothThemes() {
        assertEquals(ToolInk(black, -1, false), ToolColorMemory.resolve(ToolInk(black, -1, true), swatches, 3, dark = false))
    }

    @Test fun aHiddenSwatchIsNotMarkedActive() {
        assertEquals(ToolInk(blue, -1, true), ToolColorMemory.resolve(ToolInk(blue, 2, true), swatches, 2, dark = true))
    }

    @Test fun rememberingTheSameColourChangesNothing() {
        val memory = ToolColorMemory.EMPTY.withInk("pen", ToolInk(red, 0)).withFont("text", blue)
        assertSame(memory, memory.withInk("pen", ToolInk(red, 0)))
        assertSame(memory, memory.withFont("text", blue))
    }

    @Test fun anAutomaticFontColourIsForgotten() {
        assertEquals(ToolColorMemory.EMPTY, ToolColorMemory.EMPTY.withFont("text", blue).withFont("text", null))
    }
}
