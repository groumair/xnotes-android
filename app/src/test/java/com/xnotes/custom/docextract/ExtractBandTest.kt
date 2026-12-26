package com.xnotes.custom.docextract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtractBandTest {

    private val eps = 1e-9

    @Test
    fun aSinglePageOpensOnAMiddleBand() {
        val band = ExtractBand.of(doubleArrayOf(1.0))
        assertEquals(0, band.top.page)
        assertEquals(0, band.bottom.page)
        assertEquals(0.25, band.top.y, eps)
        assertEquals(0.75, band.bottom.y, eps)
        assertEquals(listOf(PageSlice(0, 0.25, 0.75)), band.slices())
    }

    @Test
    fun aTopDraggedPastTheBottomStopsShortOfIt() {
        val band = ExtractBand.of(doubleArrayOf(1.0)).moveTop(0.9)
        assertTrue(band.yOf(band.bottom) - band.yOf(band.top) >= band.minGap - eps)
        assertTrue(band.top.y < band.bottom.y)
    }

    @Test
    fun aBottomDraggedPastTheTopStopsShortOfIt() {
        val band = ExtractBand.of(doubleArrayOf(1.0)).moveBottom(0.1)
        assertTrue(band.yOf(band.bottom) - band.yOf(band.top) >= band.minGap - eps)
        assertTrue(band.top.y < band.bottom.y)
    }

    @Test
    fun aBandAcrossTwoPagesYieldsTwoSlices() {
        val band = ExtractBand.of(doubleArrayOf(1.0, 1.0))
            .moveTop(0.6)
            .moveBottom(1.3)
        assertEquals(0, band.top.page)
        assertEquals(1, band.bottom.page)
        val slices = band.slices()
        assertEquals(2, slices.size)
        assertEquals(0, slices[0].page)
        assertEquals(1.0, slices[0].bottom, eps)
        assertEquals(1, slices[1].page)
        assertEquals(0.0, slices[1].top, eps)
    }

    @Test
    fun aBandCannotSpanThreePages() {
        val band = ExtractBand.of(doubleArrayOf(1.0, 1.0, 1.0))
            .moveTop(0.1)
            .moveBottom(2.9)
        assertEquals(0, band.top.page)
        assertEquals(1, band.bottom.page)
        assertTrue(band.bottom.page - band.top.page <= 1)
        assertTrue(band.slices().all { it.page in 0..1 })
    }

    @Test
    fun draggingTheTopOntoAFarPageClampsToThePageAboveTheBottom() {
        val band = ExtractBand.of(doubleArrayOf(1.0, 1.0, 1.0, 1.0))
            .moveBottom(1.8)
            .moveTop(1.2)
            .moveBottom(2.8)
            .moveTop(0.2)
        assertEquals(1, band.top.page)
        assertEquals(2, band.bottom.page)
    }

    @Test
    fun pagesOfDifferentHeightsKeepFractionsOnTheirOwnPage() {
        val band = ExtractBand.of(doubleArrayOf(1.0, 2.0))
            .moveTop(0.5)
            .moveBottom(2.0)
        assertEquals(0, band.top.page)
        assertEquals(0.5, band.top.y, 1e-6)
        assertEquals(1, band.bottom.page)
        assertEquals(0.5, band.bottom.y, 1e-6)
        val slices = band.slices()
        assertEquals(2, slices.size)
        assertEquals(PageSlice(0, 0.5, 1.0), slices[0])
        assertEquals(1, slices[1].page)
        assertEquals(0.0, slices[1].top, eps)
        assertEquals(0.5, slices[1].bottom, 1e-6)
    }

    @Test
    fun edgeAtRoundTripsThroughYOf() {
        val band = ExtractBand.of(doubleArrayOf(1.2, 0.8, 1.5))
        for (y in listOf(0.0, 0.3, 1.2, 1.6, 2.0, band.total())) {
            val edge = band.edgeAt(y)
            assertEquals(y, band.yOf(edge), 1e-8)
        }
    }

    @Test
    fun placeInPutsTheBandInsideTheViewport() {
        val band = ExtractBand.of(doubleArrayOf(1.0, 1.0, 1.0)).placeIn(1.1, 1.9)
        assertTrue(band.onScreen(1.1, 1.9))
        assertTrue(band.yOf(band.top) >= 1.1 - 1e-6)
        assertTrue(band.yOf(band.bottom) <= 1.9 + 1e-6)
    }

    @Test
    fun aBandScrolledAwayIsOffScreen() {
        val band = ExtractBand.of(doubleArrayOf(1.0, 1.0, 1.0))
        assertFalse(band.onScreen(2.0, 2.8))
        assertTrue(band.onScreen(0.0, 1.0))
    }

    @Test
    fun anEmptySliceAtAPageBoundaryIsDropped() {
        val band = ExtractBand.of(doubleArrayOf(1.0, 1.0)).moveBottom(1.4).moveTop(1.0)
        val slices = band.slices()
        assertEquals(1, slices.size)
        assertEquals(1, slices[0].page)
    }
}
