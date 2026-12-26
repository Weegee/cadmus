// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

/** Makes one word of the last two, as German compounds need it: "Haus Tür" becomes "Haustür". */
object JoinWords {
    class Edit(@JvmField val deletedLength: Int, @JvmField val newText: String)

    private val lastTwoWords = Regex("""(\p{L}\p{M}*)[ \u00A0]+([\p{L}\p{N}][^\s]*)([ \u00A0]*)$""")

    /** what to replace at the end of [before], or null if there are no two words */
    @JvmStatic
    fun join(before: CharSequence?): Edit? {
        val match = lastTwoWords.find(before ?: return null) ?: return null
        val (firstEnd, second, space) = match.destructured
        val isOnlyCapitalized = second[0].isUpperCase() && second.drop(1).none { it.isUpperCase() }
        val joined = if (firstEnd[0].isLowerCase() && isOnlyCapitalized) second.replaceFirstChar { it.lowercaseChar() } else second
        return Edit(match.value.length - firstEnd.length, joined + space)
    }
}
