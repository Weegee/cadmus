// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertEquals

class CleanLinksTest {
    private fun check(expected: String, text: String) = assertEquals(expected, CleanLinks.clean(text))

    @Test fun trackersGoAndTheRestStays() {
        check("https://example.org/a?id=5&page=2#part", "https://example.org/a?utm_source=x&id=5&fbclid=abc&page=2&UTM_medium=y#part")
        check("https://example.org/a#part", "https://example.org/a?utm_source=x#part")
        check("https://example.org", "https://example.org?gclid=1")
    }

    @Test fun theTextAroundStays() =
        check("Look (https://example.org/a), or http://example.com/?q=1.", "Look (https://example.org/a?utm_source=x), or http://example.com/?q=1&igsh=2.")

    @Test fun whoSharedOnlyGoesWhereItMeansThat() {
        check("https://youtu.be/abc?t=30", "https://youtu.be/abc?si=xyz&t=30")
        check("https://open.spotify.com/track/1", "https://open.spotify.com/track/1?si=xyz")
        check("https://example.org/?si=1", "https://example.org/?si=1")
        check("https://notyoutube.com/?si=1", "https://notyoutube.com/?si=1")
    }

    @Test fun otherTextIsUntouched() {
        for (text in listOf("", "really? utm_source=x", "https://example.org/utm_source=x", "https://example.org/#/a?utm_source=x", "https://example.org/?a&&b="))
            check(text, text)
    }
}
