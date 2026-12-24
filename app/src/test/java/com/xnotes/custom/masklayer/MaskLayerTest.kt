package com.xnotes.custom.masklayer

import com.xnotes.core.FakeImageCodec
import com.xnotes.core.FakeTextMeasurer
import com.xnotes.core.geometry.Pt
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.Stroke
import com.xnotes.core.stroke.Sample
import com.xnotes.core.tools.Tool
import com.xnotes.core.tools.ToolConfig
import com.xnotes.format.DocumentCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipInputStream

class MaskLayerTest {

    private val codec = DocumentCodec(FakeImageCodec(), FakeTextMeasurer())

    private fun stroke(mask: MaskState, vararg pts: Pair<Double, Double>): Stroke =
        Stroke(Tool.PEN, ToolConfig(mask = mask), pts.map { Sample(it.first, it.second, 1.0) }.toMutableList())

    private fun roundTrip(doc: Document): Document {
        val out = ByteArrayOutputStream()
        codec.write(doc, out)
        val imageDir = Files.createTempDirectory("xnotes-mask").toFile()
        return codec.read(ByteArrayInputStream(out.toByteArray()), imageDir = imageDir)
    }

    private fun manifestOf(bundle: ByteArray): String {
        ZipInputStream(ByteArrayInputStream(bundle)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                if (e.name == "manifest.json") return zis.readBytes().decodeToString()
                zis.closeEntry()
                e = zis.nextEntry
            }
        }
        return ""
    }

    @Test fun fromIdFallsBackToNone() {
        assertEquals(MaskState.NONE, MaskState.fromId(null))
        assertEquals(MaskState.NONE, MaskState.fromId("bogus"))
        assertEquals(MaskState.SHOWN, MaskState.fromId("shown"))
        assertEquals(MaskState.HIDDEN, MaskState.fromId("hidden"))
        assertTrue(MaskState.HIDDEN.hidden)
        assertFalse(MaskState.SHOWN.hidden)
        assertFalse(MaskState.NONE.hidden)
    }

    @Test fun shownAndHiddenRoundTripTheCodec() {
        val doc = Document(dpi = 150)
        val page = Page(1240.0, 1754.0)
        page.items.add(stroke(MaskState.SHOWN, 1.0 to 2.0, 8.0 to 9.0))
        page.items.add(stroke(MaskState.HIDDEN, 3.0 to 4.0, 10.0 to 11.0))
        doc.pages.add(page)

        val items = roundTrip(doc).pages[0].items
        assertEquals(MaskState.SHOWN, (items[0] as Stroke).config.mask)
        assertEquals(MaskState.HIDDEN, (items[1] as Stroke).config.mask)
    }

    @Test fun aNoteWithoutTheMarkerWritesNone() {
        val doc = Document(dpi = 150)
        val page = Page(1240.0, 1754.0)
        page.items.add(stroke(MaskState.NONE, 1.0 to 1.0, 9.0 to 1.0))
        doc.pages.add(page)

        val out = ByteArrayOutputStream()
        codec.write(doc, out)
        assertFalse(manifestOf(out.toByteArray()).contains("\"mask\""))
        assertEquals(MaskState.NONE, (roundTrip(doc).pages[0].items[0] as Stroke).config.mask)
    }

    @Test fun aCopyKeepsTheMarker() {
        val orig = stroke(MaskState.SHOWN, 0.0 to 0.0, 10.0 to 0.0)
        val copy = Stroke(orig)
        assertEquals(MaskState.SHOWN, copy.config.mask)
        assertEquals(orig.samples.map { it.x }, copy.samples.map { it.x })
    }

    @Test fun aPartialEraseKeepsTheMarkerOnFragments() {
        val s = stroke(
            MaskState.SHOWN,
            0.0 to 0.0, 10.0 to 0.0, 20.0 to 0.0, 30.0 to 0.0, 40.0 to 0.0, 50.0 to 0.0,
        )
        val frags = s.erasedBy(25.0, 0.0, 8.0)
        assertNotNull(frags)
        assertEquals(2, frags!!.size)
        assertTrue(frags.all { it.config.mask == MaskState.SHOWN })
    }

    @Test fun aHiddenStrokeIgnoresTheEraser() {
        val s = stroke(
            MaskState.HIDDEN,
            0.0 to 0.0, 10.0 to 0.0, 20.0 to 0.0, 30.0 to 0.0, 40.0 to 0.0, 50.0 to 0.0,
        )
        assertNull(s.erasedBy(25.0, 0.0, 8.0))
        assertFalse(s.intersectsCircle(25.0, 0.0, 8.0))
        assertFalse(s.contains(Pt(0.0, 0.0)))
        val shown = stroke(MaskState.SHOWN, 0.0 to 0.0, 10.0 to 0.0)
        assertTrue(shown.contains(Pt(0.0, 0.0)))
    }
}
