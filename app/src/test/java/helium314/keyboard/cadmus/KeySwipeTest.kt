// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertEquals

class KeySwipeTest {
    /** where the cursor ends up when the finger passes these positions */
    private fun swipe(vararg positions: Int, step: Int = 10): Int {
        var start = 0
        var swiping = false
        var cursor = 0
        for (now in positions) {
            val steps = KeySwipe.steps(start, now, step, 16, swiping)
            if (steps == 0) continue
            start = KeySwipe.nextStart(start, now, step, steps, swiping)
            swiping = true
            cursor += steps
        }
        return cursor
    }

    @Test fun aWobblingTapIsNoSwipe() {
        assertEquals(0, swipe(4, 9, 12, 15, 11))
        assertEquals(0, swipe(-4, -9, -15))
        assertEquals(0, swipe(6, 12, 15, step = 5), "also with a fast cursor")
    }

    @Test fun theCursorStartsWithOneStep() {
        assertEquals(1, swipe(16))
        assertEquals(1, swipe(40), "no jump when the first event comes late")
        assertEquals(1, swipe(17, step = 5))
        assertEquals(-1, swipe(-16))
    }

    @Test fun afterThatEachStepCountsOnce() {
        assertEquals(3, swipe(16, 26, 36))
        assertEquals(3, swipe(16, 36, 36, 36), "a resting finger moves nothing")
        assertEquals(1, swipe(16, 36, 16))
    }

    @Test fun aSlowCursorNeedsItsWholeStep() {
        assertEquals(0, swipe(16, 19, step = 20))
        assertEquals(1, swipe(16, 20, step = 20))
    }
}
