package com.xnotes.custom.freetable

import com.xnotes.core.FakeImageCodec
import com.xnotes.core.FakeTextMeasurer
import com.xnotes.core.geometry.Pt
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.Rgba
import com.xnotes.core.model.ShapeItem
import com.xnotes.core.shapes.ShapeKind
import com.xnotes.format.DocumentCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files

class FreeTableCodecTest {

    private val codec = DocumentCodec(FakeImageCodec(), FakeTextMeasurer())

    private fun roundTrip(doc: Document): Document {
        val out = ByteArrayOutputStream()
        codec.write(doc, out)
        val imageDir = Files.createTempDirectory("xnotes-freetable").toFile()
        return codec.read(ByteArrayInputStream(out.toByteArray()), imageDir = imageDir)
    }

    @Test fun aMergedTableRoundTripsThroughTheDocumentCodec() {
        val doc = Document(dpi = 150)
        doc.pages.add(Page(1240.0, 1754.0))
        val spec = FreeTableSpec.grid(3, 4).merge(
            listOf(FreeTableSpan(0, 0), FreeTableSpan(0, 1), FreeTableSpan(1, 0), FreeTableSpan(1, 1)),
        )!!
        val item = ShapeItem(FreeTableKind, Pt(40.0, 60.0), Pt(400.0, 280.0), Rgba(10, 20, 30), 2.5, adj = spec.encode())
        doc.pages[0].items.add(item)
        val back = roundTrip(doc).pages[0].items.single() as ShapeItem
        assertSame(FreeTableKind, back.shape)
        assertSame(FreeTableKind, ShapeKind.fromId("free_table"))
        assertEquals(spec, FreeTableSpec.decode(back.adj))
        assertEquals(40.0, back.start.x, 1e-6)
        assertEquals(2.5, back.strokeWidth, 1e-9)
    }

    @Test fun theKindIsAmongEveryKnownKind() {
        assertTrue(FreeTableKind in ShapeKind.all)
        assertEquals("free_table", FreeTableKind.id)
        assertTrue(!FreeTableKind.pointEditable && !FreeTableKind.takesLabel)
    }
}
