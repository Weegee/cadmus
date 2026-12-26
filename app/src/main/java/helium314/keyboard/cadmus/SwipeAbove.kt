// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.common.InputPointers
import kotlin.math.abs
import kotlin.math.hypot

/** A swiped word whose way leads over the suggestions gets a capital. The detour itself must not look like letters. */
object SwipeAbove {
    /**
     * The swipe without its straight ways up to and down from the area above the keys, or null if it never went
     * higher than [height] over them. A way that is not straight goes by letters, so only its last straight part is left out.
     */
    @JvmStatic
    fun withoutDetour(pointers: InputPointers, height: Int, keyWidth: Int): InputPointers? {
        val x = pointers.xCoordinates
        val y = pointers.yCoordinates
        val size = pointers.pointerSize
        if ((0 until size).none { y[it] < -height }) return null
        val keep = BooleanArray(size) { true }
        var i = 0
        while (i < size) {
            if (y[i] >= -height) { i++; continue }
            var end = i
            while (end + 1 < size && y[end + 1] < 0) end++
            var first = i
            while (first > 0 && y[first - 1] < 0) first--
            val from = straightPartFrom(x, y, first, -1, 0, keyWidth)
            val to = straightPartFrom(x, y, end, 1, size - 1, keyWidth)
            for (k in from..to) keep[k] = false
            if (from >= 0 && y[from] >= 0) keep[from] = true // where the finger turned: a letter
            if (y[to] >= 0) keep[to] = true
            i = maxOf(end, to) + 1
        }
        val result = InputPointers(size)
        for (k in 0 until size)
            if (keep[k]) result.addPointer(x[k], y[k], pointers.pointerIds[k], pointers.times[k])
        return result
    }

    /** the farthest point that still lies on a straight line down from [start] */
    private fun straightPartFrom(x: IntArray, y: IntArray, start: Int, step: Int, last: Int, keyWidth: Int): Int {
        var end = start
        while (end != last && y[end + step] >= y[end]
            && isStraight(x, y, minOf(start, end + step), maxOf(start, end + step), keyWidth * 0.35)) end += step
        // the finger may already have turned a little at the letter: that is where it was farthest away
        return (minOf(start, end)..maxOf(start, end)).maxBy { hypot((x[it] - x[start]).toDouble(), (y[it] - y[start]).toDouble()) }
    }

    private fun isStraight(x: IntArray, y: IntArray, from: Int, to: Int, tolerance: Double): Boolean {
        val dx = (x[to] - x[from]).toDouble()
        val dy = (y[to] - y[from]).toDouble()
        val length = hypot(dx, dy)
        return length == 0.0 || (from..to).all { abs(dx * (y[it] - y[from]) - dy * (x[it] - x[from])) / length <= tolerance }
    }
}
