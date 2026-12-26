// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.view.KeyEvent
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SelectionModeTest {
    private fun selects(code: Int, isShifted: Boolean = false) =
        SelectionMode.metaState(code, isShifted) and KeyEvent.META_SHIFT_ON != 0

    @AfterTest fun end() = SelectionMode.end()

    @Test fun `cursor keys select only with shift or in the mode`() {
        assertFalse(selects(KeyCode.ARROW_LEFT))
        assertTrue(selects(KeyCode.ARROW_LEFT, true))
        SelectionMode.toggle()
        assertTrue(selects(KeyCode.WORD_RIGHT))
        assertFalse(selects(KeyCode.DELETE))
    }

    @Test fun `lasts while selecting and ends with the first other key`() {
        SelectionMode.toggle()
        for (code in listOf(KeyCode.ARROW_RIGHT, KeyCode.MOVE_END_OF_LINE, KeyCode.CLIPBOARD_SELECT_WORD, KeyCode.SHIFT)) SelectionMode.afterCode(code)
        assertEquals(true, SelectionMode.isOn)
        SelectionMode.afterCode(KeyCode.CLIPBOARD_COPY)
        assertFalse(SelectionMode.isOn)
    }
}
