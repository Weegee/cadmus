// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode

/** Arrow, page and undo/redo keys keep an open toolbar visible while suggestions update (HeliBoard #906, #1855). */
object KeepToolbarOpen {
    @JvmStatic
    fun forKey(keyCode: Int) = when (keyCode) {
        KeyCode.ARROW_LEFT, KeyCode.ARROW_RIGHT, KeyCode.ARROW_UP, KeyCode.ARROW_DOWN,
        KeyCode.WORD_LEFT, KeyCode.WORD_RIGHT, KeyCode.PAGE_UP, KeyCode.PAGE_DOWN,
        KeyCode.MOVE_START_OF_LINE, KeyCode.MOVE_END_OF_LINE,
        KeyCode.MOVE_START_OF_PAGE, KeyCode.MOVE_END_OF_PAGE,
        KeyCode.UNDO, KeyCode.REDO -> true
        else -> false
    }
}
