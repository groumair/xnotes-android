package com.xnotes.custom.pagefooter

import com.xnotes.core.FakeImageCodec
import com.xnotes.core.FakeTextMeasurer
import com.xnotes.core.geometry.Rect
import com.xnotes.core.model.Document
import com.xnotes.core.model.Page
import com.xnotes.core.model.deepCopy
import com.xnotes.core.model.snapshot
import com.xnotes.format.DocumentCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class PageFooterTest {

    private val codec = DocumentCodec(FakeImageCodec(), FakeTextMeasurer())

    private fun note(): Document {
        val doc = Document(dpi = 150)
        doc.pages.add(Page(1240.0, 1754.0))
        doc.displayName = "Cours.xnote"
        doc.created = 1_704_067_200_000L
        return doc
    }

    private fun roundTrip(doc: Document): Document {
        val out = ByteArrayOutputStream()
        codec.write(doc, out)
        val imageDir = Files.createTempDirectory("xnotes-footer").toFile()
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

    private fun bundleOf(manifest: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifest.toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }
        return out.toByteArray()
    }

    @Test fun aFooterRoundTripsTheCodec() {
        val doc = note()
        doc.footer = PageFooter(
            enabled = true,
            left = FooterZone(FooterContent.TITLE),
            right = FooterZone(FooterContent.CUSTOM, "Physique"),
        )
        val read = roundTrip(doc)
        assertEquals(doc.footer, read.footer)
    }

    @Test fun aDisabledFooterKeepsItsChoices() {
        val doc = note()
        doc.footer = PageFooter(
            enabled = false,
            left = FooterZone(FooterContent.DATE),
            right = FooterZone(FooterContent.CUSTOM, "Physique"),
        )
        assertEquals(doc.footer, roundTrip(doc).footer)
    }

    @Test fun theDefaultFooterIsNotWritten() {
        val doc = note()
        val out = ByteArrayOutputStream()
        codec.write(doc, out)
        assertFalse(manifestOf(out.toByteArray()).contains("\"footer\""))
        assertEquals(PageFooter(), roundTrip(doc).footer)
    }

    @Test fun anUnknownContentReadsAsNone() {
        val manifest = """
            {"format":"xnote","version":1,"dpi":150,"has_pdf":false,"bookmarks":[],
             "pages":[{"width":100,"height":100,"pdf_page":null,"items":[]}],
             "footer":{"enabled":true,"left":{"content":"sparkles"},"right":{"content":"title"}}}
        """.trimIndent()
        val imageDir = Files.createTempDirectory("xnotes-footer").toFile()
        val doc = codec.read(ByteArrayInputStream(bundleOf(manifest)), imageDir = imageDir)
        assertTrue(doc.footer.enabled)
        assertEquals(FooterContent.NONE, doc.footer.left.content)
        assertEquals(FooterContent.TITLE, doc.footer.right.content)
    }

    @Test fun anInvalidFooterReadsAsDisabled() {
        val manifest = """
            {"format":"xnote","version":1,"dpi":150,"has_pdf":false,"bookmarks":[],
             "pages":[{"width":100,"height":100,"pdf_page":null,"items":[]}],
             "footer":"nope"}
        """.trimIndent()
        val imageDir = Files.createTempDirectory("xnotes-footer").toFile()
        val doc = codec.read(ByteArrayInputStream(bundleOf(manifest)), imageDir = imageDir)
        assertEquals(PageFooter(), doc.footer)
    }

    @Test fun snapshotAndDeepCopyKeepTheFooter() {
        val doc = note()
        doc.footer = PageFooter(enabled = true, left = FooterZone(FooterContent.TITLE))
        assertEquals(doc.footer, doc.snapshot().footer)
        assertEquals(doc.footer, doc.deepCopy(FakeTextMeasurer()).footer)
    }

    @Test fun shownOnSkipsPdfDocumentsCoversAndPdfPages() {
        val doc = note()
        doc.footer = PageFooter(enabled = true, left = FooterZone(FooterContent.TITLE))
        val page = doc.pages[0]
        assertTrue(PageFooters.shownOn(doc, page))

        page.cover = true
        assertFalse(PageFooters.shownOn(doc, page))
        page.cover = false

        page.pdfPage = 0
        assertFalse(PageFooters.shownOn(doc, page))
        page.pdfPage = null

        doc.displayName = "Scan.pdf"
        assertFalse(PageFooters.shownOn(doc, page))
    }

    @Test fun writingAreaStopsAboveTheBand() {
        val doc = note()
        doc.footer = PageFooter(enabled = true)
        val page = doc.pages[0]
        val cover = Rect(0.0, 0.0, page.width, page.height)
        val area = PageFooters.writingArea(doc, page, cover)
        val band = PageFooters.band(doc, page, cover)!!
        assertEquals(cover.h - band.h, area.h, 1e-6)
        assertEquals(band.top, area.bottom, 1e-6)
        assertTrue(band.h <= cover.h * PageFooters.MAX_BAND_FRACTION + 1e-6)
        val margined = Rect(-40.0, -20.0, page.width + 80.0, page.height + 50.0)
        val clipped = PageFooters.writingArea(doc, page, margined)
        assertEquals(margined.x, clipped.x, 0.0)
        assertEquals(margined.y, clipped.y, 0.0)
        assertEquals(margined.w, clipped.w, 0.0)
        assertTrue(clipped.h < margined.h)
    }

    @Test fun textOfReadsTitleDateAndCustom() {
        val doc = note()
        assertEquals("Cours", PageFooters.textOf(FooterZone(FooterContent.TITLE), doc))
        assertEquals("Physique", PageFooters.textOf(FooterZone(FooterContent.CUSTOM, "Physique"), doc))
        assertEquals("", PageFooters.textOf(FooterZone(FooterContent.NONE), doc))
        assertTrue(PageFooters.textOf(FooterZone(FooterContent.DATE), doc).isNotEmpty())
    }

    @Test fun carryCopiesFooterTitleAndCreated() {
        val from = note()
        from.footer = PageFooter(enabled = true, right = FooterZone(FooterContent.DATE))
        val to = Document(dpi = 150)
        PageFooters.carry(from, to)
        assertEquals(from.footer, to.footer)
        assertEquals(from.displayName, to.displayName)
        assertEquals(from.created, to.created)
    }
}
