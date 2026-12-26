package com.xnotes.custom.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritePathsTest {

    @Test fun encodeAndDecodeRoundTrip() {
        val paths = listOf("Maths/Cours.xnote", "Board.xcanvas")
        assertEquals(paths, FavoritePaths.decode(FavoritePaths.encode(paths)))
    }

    @Test fun decodeSkipsBlanksAndDuplicates() {
        assertEquals(
            listOf("a.xnote"),
            FavoritePaths.decode("""{"version":1,"pins":["a.xnote","","a.xnote"]}"""),
        )
    }

    @Test fun decodeIsForgiving() {
        assertEquals(emptyList<String>(), FavoritePaths.decode("nope"))
        assertEquals(emptyList<String>(), FavoritePaths.decode("{}"))
        assertEquals(emptyList<String>(), FavoritePaths.decode("""{"pins":null}"""))
    }

    @Test fun toggleAddsThenRemoves() {
        val added = FavoritePaths.toggle(emptyList(), "a.xnote")
        assertEquals(listOf("a.xnote"), added)
        assertEquals(emptyList<String>(), FavoritePaths.toggle(added, "a.xnote"))
    }

    @Test fun relIsThePathUnderTheRoot() {
        assertEquals("Maths/Cours.xnote", FavoritePaths.rel("tree:Notes", "tree:Notes/Maths/Cours.xnote"))
        assertNull(FavoritePaths.rel("tree:Notes", "tree:Notes"))
        assertNull(FavoritePaths.rel("tree:Notes", "other:Maths"))
    }

    @Test fun movedFollowsAFileAndAFolder() {
        val paths = listOf("Maths/a.xnote", "Maths/Week/b.xnote", "Other.pdf")
        assertEquals(
            listOf("Algebra/a.xnote", "Algebra/Week/b.xnote", "Other.pdf"),
            FavoritePaths.moved(paths, "Maths", "Algebra"),
        )
        assertEquals(
            listOf("Maths/c.xnote", "Maths/Week/b.xnote", "Other.pdf"),
            FavoritePaths.moved(paths, "Maths/a.xnote", "Maths/c.xnote"),
        )
    }

    @Test fun movedIntoNothingDropsTheSubtree() {
        assertEquals(
            listOf("keep.xnote"),
            FavoritePaths.moved(listOf("gone.xnote", "gone/in.xnote", "keep.xnote"), "gone", null),
        )
    }

    @Test fun dropRemovesTheSubtree() {
        assertEquals(
            listOf("keep.xnote"),
            FavoritePaths.drop(listOf("gone.xnote", "gone/in.xnote", "keep.xnote"), "gone"),
        )
    }

    @Test fun hiddenCoversTheSidecar() {
        assertTrue(FavoritePaths.hidden(".xnote/trash/1/a.xnote"))
        assertTrue(FavoritePaths.hidden(".xnote"))
        assertFalse(FavoritePaths.hidden("Maths/.xnote/colors.json").let { FavoritePaths.hidden("Maths/a.xnote") })
        assertFalse(FavoritePaths.hidden("Maths/a.xnote"))
    }
}
