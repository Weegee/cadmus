// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

/**
 * Two languages may read the same main dictionary, like German and German (Germany). Searching it again finds nothing
 * new and costs the time once more.
 */
object SameWords {
    /**
     * Which languages search their main dictionary: of those with the same [words] only the one with the highest weight,
     * on a tie the first. A language whose words are not known always searches.
     */
    fun searches(words: List<Any?>, weights: List<Float>): BooleanArray = BooleanArray(words.size) { language ->
        val own = words[language] ?: return@BooleanArray true
        words.indices.filter { words[it] == own }.maxBy { weights[it] } == language
    }
}
