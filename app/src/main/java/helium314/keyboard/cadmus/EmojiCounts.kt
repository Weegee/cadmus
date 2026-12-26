// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

/** How often each emoji was used. Older use counts less and less, so the order follows a change of habit. */
object EmojiCounts {
    private const val HALVE_AT = 50

    fun plusOne(counts: Map<String, Int>, emoji: String): Map<String, Int> {
        val new = counts + (emoji to (counts[emoji] ?: 0) + 1)
        return if (new.getValue(emoji) < HALVE_AT) new
            else new.mapValues { it.value / 2 }.filterValues { it > 0 }
    }

    /** the most used first; among equals the order of [recent], which starts with the one used last */
    fun mostUsedFirst(recent: List<String>, counts: Map<String, Int>): List<String> = recent.sortedByDescending { counts[it] ?: 0 }
}
