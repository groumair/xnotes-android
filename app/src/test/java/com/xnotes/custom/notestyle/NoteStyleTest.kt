package com.xnotes.custom.notestyle

import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.PageMargins
import com.xnotes.core.model.Rgba
import com.xnotes.custom.pagefooter.FooterContent
import com.xnotes.custom.pagefooter.FooterZone
import com.xnotes.custom.pagefooter.PageFooter
import com.xnotes.settings.Preferences
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class NoteStyleTest {

    private val style = NoteStyle(
        margins = PageMargins(left = 0.1, top = 0.05, color = Rgba(255, 255, 255)),
        footer = PageFooter(
            enabled = true,
            left = FooterZone(FooterContent.TITLE),
            right = FooterZone(FooterContent.CUSTOM, "Week 3"),
        ),
        quickColors = QuickColors.filled(
            listOf(Rgba(255, 107, 154)),
            listOf(Rgba(214, 51, 108)),
        ),
    )

    private fun note(): Document = Document(dpi = 150).also { it.pages.add(Page(1240.0, 1754.0)) }

    @Test fun aStyleRoundTripsJson() {
        assertEquals(style, NoteStyle.fromJson(style.toJson()))
    }

    @Test fun anEmptyStyleWritesNothingInside() {
        val json = NoteStyle().toJson()
        assertEquals(0, json.length())
        assertEquals(NoteStyle(), NoteStyle.fromJson(json))
        assertEquals(NoteStyle(), NoteStyle.fromJson(null))
    }

    @Test fun preferencesKeepTheStyle() {
        val prefs = Preferences(noteStyle = style)
        assertEquals(style, Preferences.fromJson(prefs.toJson()).noteStyle)
        assertEquals(NoteStyle(), Preferences.fromJson(JSONObject()).noteStyle)
    }

    @Test fun stampAppliesToABlankNote() {
        val doc = note()
        NoteStyles.stamp(doc, style)
        assertEquals(style.margins, doc.margins)
        assertEquals(style.footer, doc.footer)
        assertEquals(style.quickColors, doc.quickColors)
    }

    @Test fun stampSkipsAPdf() {
        val pdf = Files.createTempFile("xnotes", ".pdf").toFile()
        val doc = note().also { it.pdfFile = pdf }
        NoteStyles.stamp(doc, style)
        assertTrue(doc.margins.isEmpty)
        assertEquals(PageFooter(), doc.footer)
        assertNull(doc.quickColors)
        pdf.delete()
    }

    @Test fun aCopyOfTheStyleDoesNotChangeExistingNotes() {
        val doc = note()
        NoteStyles.stamp(doc, style)
        val later = style.copy(margins = PageMargins(left = 0.4))
        assertEquals(0.1, doc.margins.left)
        assertEquals(0.4, later.margins.left)
        assertFalse(doc.margins == later.margins)
    }
}
