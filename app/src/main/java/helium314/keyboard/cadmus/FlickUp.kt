// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.math.abs

/** Tells a quick flick straight up from a tap and from the start of a swiped word. */
object FlickUp {
    private const val MAX_TIME = 250L

    /** The finger moves up fast. What it does next decides, so nothing else should start yet. */
    @JvmStatic
    fun isUnderWay(dx: Int, dy: Int, time: Long, rowHeight: Int) = time <= MAX_TIME && isUp(dx, dy) && -dy >= rowHeight / 5

    @JvmStatic
    fun isDone(dx: Int, dy: Int, time: Long, rowHeight: Int) = time <= MAX_TIME && isUp(dx, dy) && -dy >= rowHeight * 3 / 5

    private fun isUp(dx: Int, dy: Int) = -dy > 2 * abs(dx)

    /** the capital of a small letter, or [code] itself */
    @JvmStatic
    fun capitalOf(code: Int): Int = if (code == 'ß'.code) 'ẞ'.code else if (code > 0) Character.toUpperCase(code) else code
}
