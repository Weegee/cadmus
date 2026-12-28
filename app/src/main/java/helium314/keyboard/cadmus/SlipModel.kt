// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import org.json.JSONObject
import java.text.Normalizer

/** One kind of slip between two letters; [a] and [b] are lower case code points. */
data class Slip(val kind: Kind, val a: Int, val b: Int) {
    /**
     * [NEIGHBOUR] wrote [a] instead of [b], [SWAP] wrote [b] before [a] where "ab" was meant, [LEFT_OUT] missed [b]
     * after [a], [DOUBLE] hit [b] twice. [OTHER] is any other difference: never counted.
     */
    enum class Kind(val code: Char) { NEIGHBOUR('n'), SWAP('s'), LEFT_OUT('l'), DOUBLE('d'), OTHER('o') }

    /** a and ä, e and é, s and ß: confused whatever the layout */
    val isMark get() = kind == Kind.NEIGHBOUR && base(a) == base(b)

    private fun base(code: Int) = if (code == 'ß'.code) 's'.code
        else Normalizer.normalize(String(Character.toChars(code)), Normalizer.Form.NFD).codePointAt(0)

    companion object {
        private const val MAX_EDITS = 2
        private const val START = ' '.code // before the first letter

        /**
         * The slips that turn [meant] into [typed], or nothing if they are the same, one only completes the other,
         * or they differ too much to be a slip.
         */
        fun between(typed: String, meant: String): List<Slip> {
            val t = typed.lowercase().codePoints().toArray()
            val m = meant.lowercase().codePoints().toArray()
            if (t.size < 2 || m.size < 2 || meant.lowercase().startsWith(typed.lowercase())
                || kotlin.math.abs(t.size - m.size) > MAX_EDITS) return emptyList()
            fun swapped(i: Int, j: Int) = i > 1 && j > 1 && t[i - 1] == m[j - 2] && t[i - 2] == m[j - 1] && t[i - 1] != t[i - 2]
            val d = Array(t.size + 1) { IntArray(m.size + 1) }
            for (i in 0..t.size) for (j in 0..m.size) d[i][j] = if (i == 0 || j == 0) i + j else {
                var best = minOf(d[i - 1][j - 1] + if (t[i - 1] == m[j - 1]) 0 else 1, d[i - 1][j] + 1, d[i][j - 1] + 1)
                if (swapped(i, j)) best = minOf(best, d[i - 2][j - 2] + 1)
                best
            }
            val edits = d[t.size][m.size]
            if (edits == 0 || edits > MAX_EDITS || edits * 2 > m.size) return emptyList()
            val slips = mutableListOf<Slip>()
            var i = t.size
            var j = m.size
            while (i > 0 || j > 0) {
                val here = d[i][j]
                // a double letter typed once is that letter after itself, not after the one before
                if (j > 1 && m[j - 1] == m[j - 2] && here == d[i][j - 1] + 1) {
                    slips.add(Slip(Kind.LEFT_OUT, m[j - 2], m[j - 1]))
                    j--
                } else if (i > 0 && j > 0 && t[i - 1] == m[j - 1] && here == d[i - 1][j - 1]) {
                    i--; j--
                } else if (swapped(i, j) && here == d[i - 2][j - 2] + 1) {
                    slips.add(Slip(Kind.SWAP, m[j - 2], m[j - 1]))
                    i -= 2; j -= 2
                } else if (i > 0 && j > 0 && here == d[i - 1][j - 1] + 1) {
                    slips.add(Slip(Kind.NEIGHBOUR, t[i - 1], m[j - 1]))
                    i--; j--
                } else if (j > 0 && here == d[i][j - 1] + 1) {
                    slips.add(Slip(Kind.LEFT_OUT, if (j > 1) m[j - 2] else START, m[j - 1]))
                    j--
                } else {
                    val extra = t[i - 1]
                    val doubled = (i > 1 && t[i - 2] == extra) || (i < t.size && t[i] == extra)
                    slips.add(Slip(if (doubled) Kind.DOUBLE else Kind.OTHER, extra, extra))
                    i--
                }
            }
            return slips
        }
    }
}

/**
 * How often each slip between two letters was made and left corrected, and how often its correction was taken back.
 * Numbers per pair of letters only, never a word.
 */
class SlipModel {
    private class Count(var made: Float = 0f, var refused: Float = 0f)

    private val counts = HashMap<Slip, Count>()

    val isEmpty get() = counts.isEmpty()

    fun clear() = counts.clear()

    fun add(slip: Slip, refused: Boolean = false) {
        if (slip.kind == Slip.Kind.OTHER) return
        val count = counts.getOrPut(slip) { Count() }
        if (refused) count.refused++ else count.made++
        // older ones fade
        val sum = count.made + count.refused
        if (sum > MEMORY) {
            count.made *= MEMORY / sum
            count.refused *= MEMORY / sum
        }
    }

    /** from 0, not seen often enough or mostly taken back, towards 1, the more often it was made */
    fun weight(slip: Slip): Float {
        val count = counts[slip] ?: return 0f
        return if (count.made < MIN_MADE || count.refused >= count.made) 0f else count.made / (count.made + PRIOR)
    }

    /** its corrections were taken back more often than left standing */
    fun isRefused(slip: Slip): Boolean {
        val count = counts[slip] ?: return false
        return count.refused >= MIN_REFUSED && count.refused > count.made
    }

    fun toJson(): String = JSONObject().put("v", 1).put("pairs", JSONObject().also { pairs ->
        for ((slip, count) in counts) pairs.put("${slip.kind.code} ${slip.a} ${slip.b}",
            org.json.JSONArray(listOf(count.made.toDouble(), count.refused.toDouble())))
    }).toString()

    /** replaces everything; what cannot be read is left out */
    fun read(text: String) {
        counts.clear()
        val pairs = runCatching { JSONObject(text).getJSONObject("pairs") }.getOrNull() ?: return
        for (name in pairs.keys()) runCatching {
            val (code, a, b) = name.split(' ')
            val kind = Slip.Kind.entries.single { it.code == code.single() }
            val values = pairs.getJSONArray(name)
            counts[Slip(kind, a.toInt(), b.toInt())] = Count(values.getDouble(0).toFloat(), values.getDouble(1).toFloat())
        }
    }

    companion object {
        const val MEMORY = 100f
        const val PRIOR = 5f
        const val MIN_MADE = 2f
        const val MIN_REFUSED = 2f
    }
}
