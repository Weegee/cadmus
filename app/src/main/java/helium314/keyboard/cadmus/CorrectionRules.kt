// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.utils.AutoCorrectionUtils
import java.util.Locale

/** Corrections that are only suggested, but never made on their own. */
object CorrectionRules {
    /** German joins nouns: two parts of at least this length are more likely one word missing in the dictionary. */
    private const val GERMAN_COMPOUND_PART = 4

    /** How close a learned word has to be to what was typed: the threshold of HeliBoard's own default. */
    private const val LEARNED_WORD_CLOSENESS = 0.19f

    /** A word from the typing history weighs heavily, so it replaces only what is close to it. */
    @JvmStatic
    fun closeEnough(typed: String, correction: SuggestedWordInfo): Boolean =
        correction.sourceDict.mDictType != Dictionary.TYPE_USER_HISTORY
            || AutoCorrectionUtils.suggestionExceedsThreshold(correction, typed, LEARNED_WORD_CLOSENESS)

    @JvmStatic
    fun allows(typed: String, correction: String, locale: Locale?): Boolean {
        val hyphens = typed.count { it == '-' }
        if (hyphens > 0 && correction.count { it == '-' } != hyphens) return false
        val splitsWord = ' ' !in typed && ' ' in correction
        return !(splitsWord && locale?.language == "de" && correction.split(' ').all { it.length >= GERMAN_COMPOUND_PART })
    }
}
