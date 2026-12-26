// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertEquals

class WordSelectionTest {
    @Test fun digitsBelongToTheWord() {
        assertEquals(6..11, WordSelection.withDigits("I ran 1500m today", 8, 8))
        assertEquals(6..11, WordSelection.withDigits("I ran 1500m today", 10, 11))
        assertEquals(0..4, WordSelection.withDigits("2026", 4, 4))
    }

    @Test fun otherWordsStayAsTheyAre() {
        assertEquals(0..5, WordSelection.withDigits("hello you", 0, 5))
        assertEquals(1..1, WordSelection.withDigits("  ", 1, 1))
        assertEquals(0..0, WordSelection.withDigits("", 0, 0))
    }
}
