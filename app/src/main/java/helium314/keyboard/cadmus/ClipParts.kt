// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

/** Finds what one often needs alone out of a longer copied text: links, mail addresses, phone numbers and postal addresses. */
object ClipParts {
    private const val MAX_LENGTH = 5000
    private const val MAX_PARTS = 5

    private val link = Regex("""https?://[^\s<>"]+[^\s<>".,;:!?)\]}']""", RegexOption.IGNORE_CASE)
    private val mail = Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)*\.\p{L}{2,}""")
    // starts with + or 0 and is no part of a longer number like an IBAN
    private val phone = Regex("""(?<![\w+/.,:-])(?<!\d )(?:\+[1-9]|\(?0)(?:[ /()–-]{0,3}\d){6,14}(?![\w/-]|[.,:]\d| \d)""")
    private val date = Regex("""\d{2}[-/ ]\d{2}[-/ ]\d{4}""")
    // street, house number, post code and town, on one line or two
    private const val SMALL_WORD = "(?:der|den|dem|des|am|an|auf|im|in|zum|zur|von|vom|und|bei|de)"
    private const val NAME = """\p{Lu}[\p{L}.'-]*"""
    private val address = Regex("""(?<![\p{L}\d])$NAME(?: (?:$SMALL_WORD|$NAME)){0,4} \d{1,4} ?[a-zA-Z]?(?:[-/]\d{1,4} ?[a-z]?)?""" +
        """(?:, ?|,? ?\r?\n| )(?:D-)?\d{5} $NAME(?: (?:am|an der|im|ob der|bei|vor der) $NAME| $NAME(?=\s*(?:$|[\n,.;)]))| \($NAME\))?""")

    /** in the order of the text, without a part that is all of it */
    fun of(text: String): List<String> {
        if (text.length > MAX_LENGTH) return emptyList()
        val found = ArrayList<MatchResult>()
        for (kind in listOf(link, mail, address, phone))
            found += kind.findAll(text).filter { new ->
                (kind !== phone || !date.matches(new.value))
                    && found.none { it.range.first <= new.range.last && new.range.first <= it.range.last }
            }
        val all = text.trim()
        return found.sortedBy { it.range.first }.map { it.value.trim().trimEnd('.') }.filter { it != all }.distinct().take(MAX_PARTS)
    }
}
