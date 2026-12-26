// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import java.util.Locale

/** Corrections that are only suggested, but never made on their own. */
object CorrectionRules {
    /** German joins nouns: two parts of at least this length are more likely one word missing in the dictionary. */
    private const val GERMAN_COMPOUND_PART = 4

    @JvmStatic
    fun allows(typed: String, correction: String, locale: Locale?): Boolean {
        val hyphens = typed.count { it == '-' }
        if (hyphens > 0 && correction.count { it == '-' } != hyphens) return false
        val splitsWord = ' ' !in typed && ' ' in correction
        return !(splitsWord && locale?.language == "de" && correction.split(' ').all { it.length >= GERMAN_COMPOUND_PART })
    }
}
