// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign

/** Turns a finger moving over the space bar into steps of the cursor, without taking a quick tap for a swipe. */
object KeySwipe {
    /** Steps to do now. The first one needs [startDistance], however fast the cursor is set to move. */
    @JvmStatic
    fun steps(start: Int, now: Int, step: Int, startDistance: Int, isSwiping: Boolean): Int {
        val distance = now - start
        if (isSwiping) return distance / step
        return if (abs(distance) >= max(startDistance, step)) distance.sign else 0
    }

    /** Where the next step is counted from. The way to the first step is not made up for, so the cursor does not jump. */
    @JvmStatic
    fun nextStart(start: Int, now: Int, step: Int, steps: Int, isSwiping: Boolean): Int =
        if (isSwiping) start + steps * step else now
}
