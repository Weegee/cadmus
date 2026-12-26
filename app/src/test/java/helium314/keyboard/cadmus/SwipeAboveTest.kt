// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.common.InputPointers
import kotlin.math.hypot
import kotlin.math.max
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SwipeAboveTest {
    /** a finger that goes straight from corner to corner */
    private fun swipe(vararg corners: Pair<Int, Int>) = InputPointers(16).apply {
        var time = 0
        corners.toList().zipWithNext { (x1, y1), (x2, y2) ->
            val steps = max(1, (hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()) / 20).toInt())
            for (i in 0 until steps) addPointer(x1 + (x2 - x1) * i / steps, y1 + (y2 - y1) * i / steps, 0, time++ * 10)
        }
        addPointer(corners.last().first, corners.last().second, 0, time * 10)
    }

    private fun cut(pointers: InputPointers) = SwipeAbove.withoutDetour(pointers, 80, 100)
    private fun InputPointers.points() = (0 until pointerSize).map { xCoordinates[it] to yCoordinates[it] }

    @Test fun aSwipeOnTheKeysStays() {
        assertNull(cut(swipe(100 to 200, 500 to 50, 700 to 300)))
        assertNull(cut(swipe(100 to 200, 500 to -70, 700 to 300)), "a little over the upper row is no detour")
    }

    @Test fun theWayUpAtTheEndGoes() {
        val points = cut(swipe(100 to 200, 600 to 200, 650 to -120))!!.points()
        assertTrue(points.all { it.second == 200 })
        assertEquals(100 to 200, points.first())
        assertTrue(points.last().first in 580..620)
    }

    @Test fun theWayUpAndDownInTheMiddleGoes() {
        val points = cut(swipe(100 to 200, 400 to 200, 450 to -120, 700 to 250, 500 to 250))!!.points()
        assertTrue(points.all { it.second in 195..250 }, points.toString())
        assertTrue(points.any { it.first >= 680 }, "the letter after the detour stays")
        assertEquals(500 to 250, points.last())
    }

    @Test fun theLetterWhereTheFingerTurnsBackStays() {
        val points = cut(swipe(600 to 100, 600 to -120, 130 to 300, 400 to 300))!!.points()
        assertEquals(600 to 100, points[0])
        assertTrue(points[1].first in 130..150 && points[1].second in 280..300, points.toString())
    }

    @Test fun theFirstLetterStays() =
        assertEquals(100 to 200, cut(swipe(100 to 200, 120 to -120, 500 to 200, 700 to 200))!!.points().first())
}
