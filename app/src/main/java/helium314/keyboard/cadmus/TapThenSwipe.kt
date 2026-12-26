// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.common.InputPointers
import java.text.Normalizer
import kotlin.math.hypot
import kotlin.math.max

/** A word whose first letters were tapped and whose rest was swiped: the taps become the start of the swipe. */
object TapThenSwipe {
    private const val POINTS_PER_KEY = 4
    private const val TIME_PER_POINT = 20 // ms

    /** Whether a swipe after these tapped letters may go on with the word, so they are not finished yet. */
    @JvmStatic
    fun mayGoOn(tapped: String, isWord: (String) -> Boolean): Boolean = tapped.isNotEmpty() && tapped.all { it.isLetter() }
        // dictionaries know every letter, see isLetterAndWord, and many abbreviations like "St"
        && (tapped.length == 1 || !isWord(tapped) && (tapped.length == 2 || !isWord(tapped.replaceFirstChar { it.uppercaseChar() })))

    /** "a" and "I" are English words, so what was swiped after them decides */
    fun isLetterAndWord(tapped: String, language: String) =
        tapped == "I" || language == "en" && (tapped.lowercase() == "a" || tapped == "i")

    /** the swipe as if it had started at the first tapped letter, or null if one of them has no key */
    fun path(tapped: String, swipe: InputPointers, keyboard: Keyboard): InputPointers? {
        val centers = tapped.map { letter ->
            val key = keyboard.getKey(letter.lowercaseChar().code) ?: keyboard.getKey(letter.uppercaseChar().code)
                ?: keyboard.getKey(base(letter).code) ?: return null
            key.x + key.width / 2 to key.y + key.height / 2
        }
        return path(centers, swipe, max(1, keyboard.mMostCommonKeyWidth / POINTS_PER_KEY))
    }

    fun path(centers: List<Pair<Int, Int>>, swipe: InputPointers, distance: Int): InputPointers? {
        if (swipe.pointerSize == 0) return null
        val x = swipe.xCoordinates
        val y = swipe.yCoordinates
        val result = InputPointers(swipe.pointerSize + 32)
        var time = 0
        (centers + (x[0] to y[0])).zipWithNext { (x1, y1), (x2, y2) ->
            val steps = max(1, (hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()) / distance).toInt())
            for (i in 0 until steps) {
                result.addPointer(x1 + (x2 - x1) * i / steps, y1 + (y2 - y1) * i / steps, swipe.pointerIds[0], time)
                time += TIME_PER_POINT
            }
        }
        for (i in 0 until swipe.pointerSize)
            result.addPointer(x[i], y[i], swipe.pointerIds[i], time + swipe.times[i] - swipe.times[0])
        return result
    }

    /** whether [word] goes on after the tapped letters; upper case and accents do not matter */
    @JvmStatic
    fun goesOn(tapped: String, word: String): Boolean =
        word.length > tapped.length && tapped.indices.all { base(tapped[it]) == base(word[it]) }

    /** a tapped capital stays one, a small letter may be a noun of the dictionary */
    fun withCapitalsOf(tapped: String, word: String): String =
        word.mapIndexed { i, letter -> if (i < tapped.length && tapped[i].isUpperCase()) letter.uppercaseChar() else letter }.joinToString("")

    private fun base(letter: Char) = Normalizer.normalize(letter.lowercase(), Normalizer.Form.NFD)[0]
}
