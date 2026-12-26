// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.graphics.Color
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class TourColorsTest {
    private val paleBlue = 0xFFDDE1FF.toInt()
    private val darkBlue = 0xFF465D91.toInt()

    @Test fun whiteOnAPaleButtonBecomesBlack() = assertEquals(Color.BLACK, readableOn(paleBlue, Color.WHITE))

    @Test fun theColorOfTheThemeStaysWhenItCanBeRead() {
        assertEquals(Color.WHITE, readableOn(darkBlue, Color.WHITE))
        assertEquals(paleBlue, readableOn(Color.BLACK, paleBlue, Color.WHITE))
    }

    @Test fun theNextColorIsTakenBeforeBlackAndWhite() = assertEquals(darkBlue, readableOn(Color.WHITE, paleBlue, darkBlue))
}
