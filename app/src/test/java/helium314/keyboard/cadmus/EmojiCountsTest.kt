// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertEquals

class EmojiCountsTest {
    private fun use(emoji: String, times: Int, counts: Map<String, Int>) =
        (1..times).fold(counts) { sum, _ -> EmojiCounts.plusOne(sum, emoji) }

    @Test fun theMostUsedComesFirst() {
        val counts = use("🎉", 1, use("😀", 3, emptyMap()))
        assertEquals(listOf("😀", "🎉", "🚲"), EmojiCounts.mostUsedFirst(listOf("🚲", "🎉", "😀"), counts))
    }

    @Test fun equalsKeepTheOrderOfUse() =
        assertEquals(listOf("🚲", "🎉"), EmojiCounts.mostUsedFirst(listOf("🚲", "🎉"), emptyMap()))

    @Test fun anOldHabitFades() {
        val counts = use("😀", 60, use("🎉", 1, use("🚲", 40, emptyMap())))
        assertEquals(mapOf("🚲" to 20, "😀" to 35), counts)
    }

    @Test fun chosenEmojisGoOneByOne() {
        val chosen = ChosenEmojis()
        chosen.dropLast()
        for (emoji in listOf("😀", "👩‍🚀")) chosen.add(emoji)
        assertEquals("😀👩‍🚀", chosen.text)
        chosen.dropLast()
        assertEquals(listOf("😀"), chosen.all())
    }
}
