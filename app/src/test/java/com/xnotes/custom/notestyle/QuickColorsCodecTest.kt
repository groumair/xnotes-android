package com.xnotes.custom.notestyle

import com.xnotes.core.FakeImageCodec
import com.xnotes.core.FakeTextMeasurer
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.Rgba
import com.xnotes.core.model.deepCopy
import com.xnotes.core.model.snapshot
import com.xnotes.core.tools.InkPalette
import com.xnotes.format.DocumentCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class QuickColorsCodecTest {

    private val codec = DocumentCodec(FakeImageCodec(), FakeTextMeasurer())

    private val colors = QuickColors.filled(
        listOf(Rgba(255, 107, 154), Rgba(36, 87, 224)),
        listOf(Rgba(214, 51, 108), Rgba(9, 8, 7, 128)),
    )

    private fun note(): Document = Document(dpi = 150).also { it.pages.add(Page(1240.0, 1754.0)) }

    private fun bytesOf(doc: Document): ByteArray = ByteArrayOutputStream().also { codec.write(doc, it) }.toByteArray()

    private fun read(bundle: ByteArray): Document =
        codec.read(ByteArrayInputStream(bundle), imageDir = Files.createTempDirectory("xnotes-quickcolors").toFile())

    private fun manifestOf(bundle: ByteArray): String {
        ZipInputStream(ByteArrayInputStream(bundle)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                if (e.name == "manifest.json") return zis.readBytes().decodeToString()
                e = zis.nextEntry
            }
        }
        return ""
    }

    private fun readWith(quickColors: String): QuickColors? {
        val manifest = """
            {"format":"xnote","version":1,"dpi":150,"has_pdf":false,"bookmarks":[],
             "pages":[{"width":100,"height":100,"pdf_page":null,"items":[]}],
             "quick_colors":$quickColors}
        """.trimIndent()
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifest.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return read(out.toByteArray()).quickColors
    }

    @Test fun thePaletteRoundTripsTheCodec() {
        val doc = note().also { it.quickColors = colors }
        assertEquals(colors, read(bytesOf(doc)).quickColors)
    }

    @Test fun anAbsentPaletteIsNotWritten() {
        val bundle = bytesOf(note())
        assertFalse(manifestOf(bundle).contains("quick_colors"))
        assertNull(read(bundle).quickColors)
    }

    @Test fun aShortListIsPaddedFromTheInkPalette() {
        val read = readWith("""{"dark":["#ffff6b9a"],"light":["#ffd6336c"]}""")
        val expected = QuickColors.filled(listOf(Rgba(255, 107, 154)), listOf(Rgba(214, 51, 108)))
        assertEquals(expected, read)
        assertEquals(InkPalette.MAX_SWATCHES, read!!.dark.size)
        assertEquals(InkPalette.dark[1], read.dark[1])
    }

    @Test fun malformedEntriesAreSkipped() {
        assertNull(readWith("\"nope\""))
        assertNull(readWith("{}"))
        assertEquals(
            QuickColors.filled(listOf(Rgba(1, 2, 3)), emptyList()),
            readWith("""{"dark":["#ff010203","bogus",12],"light":[]}"""),
        )
    }

    @Test fun aCopyKeepsThePalette() {
        val doc = note().also { it.quickColors = colors }
        assertEquals(colors, doc.deepCopy(FakeTextMeasurer()).quickColors)
        assertEquals(colors, doc.snapshot().quickColors)
    }
}
