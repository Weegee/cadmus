// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

/** "Select word" takes digits along: "1500m", "4th" and "2026" are words for the person who taps them. */
object WordSelection {
    /** the range from [start] to [end], extended by the letters and digits that touch it */
    @JvmStatic fun withDigits(text: CharSequence, start: Int, end: Int): IntRange {
        var first = start
        while (first > 0 && Character.isLetterOrDigit(Character.codePointBefore(text, first)))
            first -= Character.charCount(Character.codePointBefore(text, first))
        var last = end
        while (last < text.length && Character.isLetterOrDigit(Character.codePointAt(text, last)))
            last += Character.charCount(Character.codePointAt(text, last))
        return first..last
    }
}
