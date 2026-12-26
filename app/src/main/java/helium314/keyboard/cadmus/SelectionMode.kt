// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.view.KeyEvent
import android.view.ViewGroup
import androidx.core.view.descendants
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.utils.ToolbarKey

/** While it is on, the cursor keys select text instead of leaving the selection. Shift does the same for as long as it is on. */
object SelectionMode {
    @JvmStatic
    var isOn = false
        private set

    fun isCursorKey(code: Int) = when (code) {
        KeyCode.ARROW_LEFT, KeyCode.ARROW_RIGHT, KeyCode.ARROW_UP, KeyCode.ARROW_DOWN, KeyCode.WORD_LEFT, KeyCode.WORD_RIGHT,
        KeyCode.PAGE_UP, KeyCode.PAGE_DOWN, KeyCode.MOVE_START_OF_LINE, KeyCode.MOVE_END_OF_LINE,
        KeyCode.MOVE_START_OF_PAGE, KeyCode.MOVE_END_OF_PAGE -> true
        else -> false
    }

    /** what [code] needs in its meta state to select */
    fun metaState(code: Int, isShifted: Boolean) =
        if (isCursorKey(code) && (isOn || isShifted)) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0

    /** Everything but moving the cursor and selecting ends it: the selection is used, or the person does something else. */
    fun afterCode(code: Int) {
        if (!isCursorKey(code) && code != KeyCode.CLIPBOARD_SELECT_WORD && code != KeyCode.CLIPBOARD_SELECT_ALL
            && code != KeyCode.SHIFT && code != KeyCode.CAPS_LOCK) end()
    }

    fun toggle() = set(!isOn)

    @JvmStatic
    fun end() = set(false)

    private fun set(on: Boolean) {
        if (isOn == on) return
        isOn = on
        val switcher = KeyboardSwitcher.getInstance()
        switcher.mainKeyboardView?.updateLockState(KeyCode.SELECTION_MODE, on)
        (switcher.mainKeyboardView?.rootView as? ViewGroup)?.descendants?.filter { it.tag == ToolbarKey.SELECTION_MODE }?.forEach { it.isActivated = on }
    }
}
