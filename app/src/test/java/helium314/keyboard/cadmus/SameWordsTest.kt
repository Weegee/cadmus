// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertEquals

class SameWordsTest {
    private fun searches(words: List<String?>, weights: List<Float>) = SameWords.searches(words, weights).toList()

    @Test fun theSameWordsAreSearchedOnce() =
        assertEquals(listOf(true, true, false), searches(listOf("de", "en", "de"), listOf(0.9f, 1f, 0.9f)))

    @Test fun theLanguageThatCountsMostSearches() =
        assertEquals(listOf(false, true, true), searches(listOf("de", "en", "de"), listOf(0.5f, 1f, 0.9f)))

    @Test fun wordsThatAreNotKnownAreAlwaysSearched() =
        assertEquals(listOf(true, true), searches(listOf(null, null), listOf(1f, 1f)))
}
