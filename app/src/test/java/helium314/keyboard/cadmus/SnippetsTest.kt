// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.suggestions.InputStyle
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.utils.TextAtCursor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class SnippetsTest {
    private val snippets = mapOf("mfg" to "Mit freundlichen Grüßen\nKim", "adr2" to "Musterweg 2", "2x" to "zweimal")

    private fun find(before: String, after: String = "") = Snippets.find(snippets, TextAtCursor(before, after))

    @Test fun `finds the shortcut before the cursor`() {
        assertEquals("Mit freundlichen Grüßen\nKim", find("mfg")?.word)
        assertEquals("Mit freundlichen Grüßen\nKim", find("Bis bald\nMfg")?.word)
        assertEquals("Mfg", find("Bis bald\nMfg")?.wordToReplace)
    }

    @Test fun `shortcuts may have digits`() {
        assertEquals("Musterweg 2", find("an adr2")?.word)
        assertEquals("zweimal", find("2x")?.word)
    }

    @Test fun `only whole shortcuts count`() {
        assertNull(find("mf"))
        assertNull(find("mfgs"))
        assertNull(find("amfg"))
        assertNull(find("mfg", "x"))
        assertNull(find("mfg "))
        assertNull(find(""))
    }

    private fun info(word: String, kind: Int) =
        SuggestedWordInfo(word, "", 1, kind, Dictionary.DICTIONARY_USER_TYPED, -1, -1, null)

    @Test fun `comes right after the typed word and is not corrected`() {
        val typed = info("mfg", SuggestedWordInfo.KIND_TYPED)
        val words = SuggestedWords(arrayListOf(typed, info("mag", SuggestedWordInfo.KIND_CORRECTION)), null, typed, false, true, false, InputStyle.TYPING, 1)
        val result = Snippets.addTo(words, find("mfg")!!)
        assertEquals(listOf("mfg", "Mit freundlichen Grüßen\nKim", "mag"), result.map { it.word })
        assertFalse(result.willAutoCorrect)
        assertEquals(1, Snippets.indexIn(result))
    }

    @Test fun `comes first without a typed word`() {
        val result = Snippets.addTo(SuggestedWords.getEmptyInstance(), find("2x")!!)
        assertEquals(0, Snippets.indexIn(result))
    }
}
