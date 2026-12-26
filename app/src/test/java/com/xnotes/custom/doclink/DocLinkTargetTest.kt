package com.xnotes.custom.doclink

import com.xnotes.core.text.CharStyle
import com.xnotes.core.text.Paragraph
import com.xnotes.core.text.Run
import com.xnotes.core.text.TextFlow
import com.xnotes.format.FlowXml
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocLinkTargetTest {

    @Test
    fun aPlainPathRoundTrips() {
        val target = DocLinkTarget("Cours.xnote", 0, 1_704_067_200_000L)
        val uri = target.toUri()
        assertTrue(DocLinkTarget.isDocLink(uri))
        assertEquals(target, DocLinkTarget.parse(uri))
    }

    @Test
    fun accentsSpacesAndAmpersandsSurvive() {
        val target = DocLinkTarget("Maths/Analyse & algèbre.xnote", 2, 42L)
        val parsed = DocLinkTarget.parse(target.toUri())
        assertEquals(target, parsed)
        assertTrue(target.toUri().contains("%26"))
        assertTrue(target.toUri().contains("%20") || target.toUri().contains("Analyse"))
    }

    @Test
    fun aMissingCreatedIsOmitted() {
        val uri = DocLinkTarget("a.xnote", 3).toUri()
        assertFalse(uri.contains("created"))
        assertEquals(DocLinkTarget("a.xnote", 3, null), DocLinkTarget.parse(uri))
    }

    @Test
    fun invalidAddressesAreRejected() {
        assertNull(DocLinkTarget.parse(""))
        assertNull(DocLinkTarget.parse("https://example.com"))
        assertNull(DocLinkTarget.parse("xnotes-doc:?page=1"))
        assertFalse(DocLinkTarget.isDocLink("mailto:a@b.c"))
    }

    @Test
    fun aNegativePageIsClamped() {
        assertEquals(0, DocLinkTarget("a.xnote", -4).toUri().let { DocLinkTarget.parse(it) }?.page)
    }

    @Test
    fun flowXmlRoundTripsTheAddress() {
        val uri = DocLinkTarget("Cahier d'été/Note & 1.xnote", 4, 99L).toUri()
        val flow = TextFlow().apply {
            paragraphs.add(Paragraph(mutableListOf(Run("Cahier, p. 5", CharStyle(link = uri)))))
        }
        val back = TextFlow().also { FlowXml.readInto(it, FlowXml.write(flow)) }
        val link = back.paragraphs.single().runs.single().style.link
        assertEquals(uri, link)
        assertEquals(DocLinkTarget.parse(uri), DocLinkTarget.parse(link!!))
    }
}
