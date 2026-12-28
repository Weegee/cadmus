// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.latin.utils.ToolbarKey
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ToolbarKeyStateTest {
    @Test fun switchedOnKeysStandOut() {
        assertTrue(ToolbarKeyState.isOn(ToolbarKey.INCOGNITO, true))
        assertTrue(ToolbarKeyState.isOn(ToolbarKey.AUTOCORRECT, true))
        assertFalse(ToolbarKeyState.isOn(ToolbarKey.INCOGNITO, false))
        // keys that act once are "activated" for their normal colour, but are never on
        assertFalse(ToolbarKeyState.isOn(ToolbarKey.UNDO, true))
    }
}
