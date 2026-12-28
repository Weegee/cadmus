// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SecretNumbersTest {
    // made-up codes and the published test numbers of card schemes
    @Test fun codesAndCardNumbersAreSecret() {
        for (text in listOf("1234", "493817", "493 817", " 12345678 ", "4111111111111111", "4111 1111 1111 1111", "3782-822463-10005"))
            assertTrue(isCodeOrCardNumber(text), text)
    }

    @Test fun otherTextStaysReadable() {
        for (text in listOf("", "123", "123456789", "4111111111111112", "Code 493817", "0151 2345 678", "3,50", "2026-12-28"))
            assertFalse(isCodeOrCardNumber(text), text)
    }
}
