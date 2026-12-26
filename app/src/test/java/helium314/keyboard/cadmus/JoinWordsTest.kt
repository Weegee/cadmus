// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import kotlin.test.Test
import kotlin.test.assertEquals

class JoinWordsTest {
    private fun join(text: String) = JoinWords.join(text)?.let { text.dropLast(it.deletedLength) + it.newText }

    @Test fun joins() {
        assertEquals("ein Haustür", join("ein Haus Tür"))
        assertEquals("Haustür ", join("Haus Tür "))
        assertEquals("Haustür", join("Haus tür"))
        assertEquals("USBStick", join("USB Stick"))
        assertEquals("altBMW", join("alt BMW"))
        assertEquals("A4", join("A 4"))
    }

    @Test fun nothingToJoin() {
        for (text in listOf("", "Haus", "Haus ", " Haus", "Haus, Tür", "Haus\nTür", "4 Türen", "Haus (Tür"))
            assertEquals(null, join(text), text)
    }
}
