// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FlickUpTest {
    @Test fun quickAndStraightUp() {
        assertTrue(FlickUp.isDone(10, -100, 120, 150))
        assertTrue(FlickUp.isUnderWay(5, -40, 60, 150))
        assertFalse(FlickUp.isDone(5, -40, 60, 150), "too short, a tap")
        assertFalse(FlickUp.isDone(80, -100, 120, 150), "to the side, a swiped word")
        assertFalse(FlickUp.isDone(10, -100, 400, 150), "too slow")
        assertFalse(FlickUp.isUnderWay(0, 100, 60, 150), "down")
    }

    @Test fun capitals() {
        assertEquals('Ü'.code, FlickUp.capitalOf('ü'.code))
        assertEquals('ẞ'.code, FlickUp.capitalOf('ß'.code))
        assertEquals('.'.code, FlickUp.capitalOf('.'.code))
        assertEquals(-7, FlickUp.capitalOf(-7))
    }
}
