// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.utils.RecapitalizeMode
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class AllCapsTest {
    @Test fun sharpSStaysOneLetter() {
        assertEquals("STRAẞE", RecapitalizeMode.ALL_UPPER.apply("Straße", intArrayOf(' '.code), Locale.GERMANY))
        assertEquals(RecapitalizeMode.ALL_UPPER, RecapitalizeMode.of("STRAẞE", intArrayOf(' '.code)))
    }
}
