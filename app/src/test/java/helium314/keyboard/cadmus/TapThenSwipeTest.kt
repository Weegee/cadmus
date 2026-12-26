// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.common.InputPointers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TapThenSwipeTest {
    @Test fun whichLettersMayGoOn() {
        val words = setOf("Haus", "in", "H", "a", "St")
        fun mayGoOn(tapped: String) = TapThenSwipe.mayGoOn(tapped, words::contains)
        assertTrue(mayGoOn("H"))
        assertTrue(mayGoOn("a"))
        assertTrue(mayGoOn("Stra"))
        assertTrue(mayGoOn("st"))
        assertFalse(mayGoOn("Haus"))
        assertFalse(mayGoOn("haus"))
        assertFalse(mayGoOn("in"))
        assertFalse(mayGoOn("a1"))
        assertFalse(mayGoOn(""))
    }

    @Test fun whichLettersAreWords() {
        assertTrue(TapThenSwipe.isLetterAndWord("I", "de"))
        assertTrue(TapThenSwipe.isLetterAndWord("a", "en"))
        assertFalse(TapThenSwipe.isLetterAndWord("a", "de"))
        assertFalse(TapThenSwipe.isLetterAndWord("w", "en"))
    }

    @Test fun theSwipeStartsAtTheFirstTap() {
        val swipe = InputPointers(4).apply { addPointer(300, 100, 0, 50); addPointer(400, 100, 0, 90) }
        val path = TapThenSwipe.path(listOf(100 to 100, 100 to 200), swipe, 25)!!
        val times = path.times.take(path.pointerSize)
        assertEquals(100 to 100, path.xCoordinates[0] to path.yCoordinates[0])
        assertTrue((0 until path.pointerSize).any { path.xCoordinates[it] == 100 && path.yCoordinates[it] == 200 })
        assertEquals(400, path.xCoordinates[path.pointerSize - 1])
        assertEquals(times.sorted().distinct(), times)
        assertEquals(40, times.last() - times[times.size - 2])
    }

    @Test fun whichWordsGoOn() {
        assertTrue(TapThenSwipe.goesOn("h", "Haus"))
        assertTrue(TapThenSwipe.goesOn("U", "über"))
        assertFalse(TapThenSwipe.goesOn("h", "aus"))
        assertFalse(TapThenSwipe.goesOn("h", "h"))
        assertEquals("Über", TapThenSwipe.withCapitalsOf("U", "über"))
        assertEquals("Haus", TapThenSwipe.withCapitalsOf("h", "Haus"))
    }
}
