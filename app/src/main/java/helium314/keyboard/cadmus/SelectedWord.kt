// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.settings.SpacingAndPunctuations

object SelectedWord {
    private const val MAX_LENGTH = 48

    /** whether the selected text is one word, so other words can be offered for it */
    @JvmStatic
    fun isSingleWord(text: CharSequence, punctuation: SpacingAndPunctuations) =
        text.length <= MAX_LENGTH && text.any { it.isLetter() }
            && text.codePoints().noneMatch { punctuation.isWordSeparator(it) }
}
