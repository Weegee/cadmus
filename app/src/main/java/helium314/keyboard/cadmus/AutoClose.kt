// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

/**
 * Brackets and quotes close by themselves (HeliBoard #2483). Only the closing marks added here are
 * typed over, and only an empty pair is deleted as one.
 */
class AutoClose {
    private val added = ArrayList<Int>()

    /** a new field, or the cursor went elsewhere: what is behind it now was not added for this place */
    fun forget() = added.clear()

    /** whether [code] is already there because it was added here, so the cursor only has to pass it */
    fun typesOver(code: Int, after: Int): Boolean {
        if (code != after || added.lastOrNull() != code) return false
        added.removeAt(added.lastIndex)
        return true
    }

    /** @return the closing mark to put behind the cursor after [code] was typed, or 0 */
    fun closerFor(code: Int, textBefore: CharSequence, after: Int): Int {
        if (!isEnd(after) && after !in CLOSERS) return 0
        // ":(" and ";-{" are faces, not the start of a bracket
        if (code != '"'.code && code != '„'.code && FACE_STARTS.any { textBefore.endsWith(it) }) return 0
        val before = if (textBefore.isEmpty()) -1 else Character.codePointBefore(textBefore, textBefore.length)
        val closer = when (code) {
            '('.code -> ')'.code
            '['.code -> ']'.code
            '{'.code -> '}'.code
            // behind a word a quote closes what was opened by hand
            '"'.code -> if (isEnd(before) || before in OPENERS) code else return 0
            '„'.code -> '“'.code
            else -> return 0
        }
        added.add(closer)
        return closer
    }

    /** whether deleting [before] also has to delete [after] */
    fun deletesPair(before: Int, after: Int): Boolean {
        if (added.lastOrNull() != after || PAIRS[before] != after) return false
        added.removeAt(added.lastIndex)
        return true
    }

    private fun isEnd(code: Int) = code < 0 || Character.isWhitespace(code)

    private companion object {
        val PAIRS = mapOf('('.code to ')'.code, '['.code to ']'.code, '{'.code to '}'.code, '"'.code to '"'.code, '„'.code to '“'.code)
        val OPENERS = listOf('('.code, '['.code, '{'.code)
        val CLOSERS = PAIRS.values
        val FACE_STARTS = listOf(":", ";", ":-", ";-")
    }
}
