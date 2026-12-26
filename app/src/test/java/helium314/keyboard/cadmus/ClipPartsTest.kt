// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertEquals

class ClipPartsTest {
    private fun check(text: String, vararg parts: String) = assertEquals(parts.toList(), ClipParts.of(text))

    @Test fun findsEachKind() = check(
        "Erika Beispiel\nMusterstraße 5a\n12345 Musterstadt\nTel. 030 123 45 67-8, mail erika@example.org\nsee https://example.org/a?b=1.",
        "Musterstraße 5a\n12345 Musterstadt", "030 123 45 67-8", "erika@example.org", "https://example.org/a?b=1"
    )

    @Test fun addressInASentence() {
        check("Wir treffen uns Am Alten Markt 12, 60311 Frankfurt am Main um acht", "Am Alten Markt 12, 60311 Frankfurt am Main")
        check("Meine Adresse ist Lange Str. 7, 99999 Bad Beispiel.", "Lange Str. 7, 99999 Bad Beispiel")
    }

    @Test fun phoneNumbers() {
        check("call +49 (0) 30 1234567 now", "+49 (0) 30 1234567")
        check("or 0151/23456789.", "0151/23456789")
    }

    @Test fun otherNumbersAreNoPhoneNumbers() {
        check("on 01-02-2026 or 01.02.2026")
        check("IBAN DE02 1203 0000 0000 2020 51 please")
        check("pay 1500 or 0,50 for 2 of 12")
    }

    @Test fun nothingIfThePartIsAll() {
        check("https://example.org/a")
        check(" erika@example.org\n")
        check("just words")
    }

    @Test fun eachPartOnce() = check("a@example.org, b@example.org, a@example.org", "a@example.org", "b@example.org")

    @Test fun aLongTextIsQuick() {
        val start = System.nanoTime()
        ClipParts.of("0 ".repeat(2499))
        ClipParts.of("Aa ".repeat(1660))
        ClipParts.of("a.".repeat(2499))
        assert(System.nanoTime() - start < 2_000_000_000)
    }
}
