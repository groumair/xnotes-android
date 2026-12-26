package com.xnotes.custom.toolcolors

import com.xnotes.core.FakeImageCodec
import com.xnotes.core.FakeTextMeasurer
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.Rgba
import com.xnotes.core.model.deepCopy
import com.xnotes.core.model.snapshot
import com.xnotes.format.DocumentCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ToolColorCodecTest {

    private val codec = DocumentCodec(FakeImageCodec(), FakeTextMeasurer())

    private val memory = ToolColorMemory(
        inks = mapOf(
            "pen" to ToolInk(Rgba(255, 107, 154), 0, true),
            ToolColorMemory.EPHEMERAL_PEN to ToolInk(Rgba(1, 2, 3, 4), -1, true),
            ToolColorMemory.MASK_PEN to ToolInk(Rgba(36, 87, 224), 7, false),
        ),
        fonts = mapOf("text" to Rgba(9, 8, 7)),
    )

    private fun note(): Document = Document(dpi = 150).also { it.pages.add(Page(1240.0, 1754.0)) }

    private fun bytesOf(doc: Document): ByteArray = ByteArrayOutputStream().also { codec.write(doc, it) }.toByteArray()

    private fun read(bundle: ByteArray): Document =
        codec.read(ByteArrayInputStream(bundle), imageDir = Files.createTempDirectory("xnotes-toolcolors").toFile())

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

    private fun readWith(toolColors: String): ToolColorMemory {
        val manifest = """
            {"format":"xnote","version":1,"dpi":150,"has_pdf":false,"bookmarks":[],
             "pages":[{"width":100,"height":100,"pdf_page":null,"items":[]}],
             "tool_colors":$toolColors}
        """.trimIndent()
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifest.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return read(out.toByteArray()).toolColors
    }

    @Test fun theMemoryRoundTripsTheCodec() {
        val doc = note().also { it.toolColors = memory }
        assertEquals(memory, read(bytesOf(doc)).toolColors)
    }

    @Test fun anEmptyMemoryIsNotWritten() {
        val bundle = bytesOf(note())
        assertFalse(manifestOf(bundle).contains("tool_colors"))
        assertEquals(ToolColorMemory.EMPTY, read(bundle).toolColors)
    }

    @Test fun malformedEntriesAreSkipped() {
        assertEquals(ToolColorMemory.EMPTY, readWith("\"nope\""))
        assertEquals(
            ToolColorMemory(inks = mapOf("pen" to ToolInk(Rgba(255, 0, 0), -1, true))),
            readWith(
                """{"inks":{"pen":{"color":"#ff0000","swatch":"x","later":[1]},"tape":{"swatch":2},"shape":3},
                    "fonts":{"text":null},"later":{}}""",
            ),
        )
    }

    @Test fun snapshotAndDeepCopyKeepTheMemory() {
        val doc = note().also { it.toolColors = memory }
        assertEquals(memory, doc.snapshot().toolColors)
        assertEquals(memory, doc.deepCopy(FakeTextMeasurer()).toolColors)
    }
}
