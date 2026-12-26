// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CorrectionRulesTest {
    @Test fun hyphenatedWordsKeepTheirHyphens() {
        assertFalse(CorrectionRules.allows("still-useful", "still a useful", Locale.ENGLISH))
        assertFalse(CorrectionRules.allows("now-you-see", "now you-see", Locale.ENGLISH))
        assertTrue(CorrectionRules.allows("E-Mial", "E-Mail", Locale.GERMAN))
    }

    @Test fun germanCompoundsAreNotTornApart() {
        assertFalse(CorrectionRules.allows("Hausboot", "Haus Boot", Locale.GERMANY))
        assertFalse(CorrectionRules.allows("übernehmen", "über nehmen", Locale.GERMAN))
    }

    @Test fun shortWordsAreStillSeparated() {
        assertTrue(CorrectionRules.allows("garnicht", "gar nicht", Locale.GERMAN))
        assertTrue(CorrectionRules.allows("vorallem", "vor allem", Locale.GERMAN))
        assertTrue(CorrectionRules.allows("thankyou", "thank you", Locale.ENGLISH))
        assertTrue(CorrectionRules.allows("teh", "the", null))
    }
}
