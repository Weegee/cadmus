// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import kotlin.math.abs
import kotlin.math.roundToInt

/** Looks taken from the iPhone keyboard. */
object IosKeys {
    /** share of the keyboard width that shift and delete have in the default layout */
    private const val SHIFT_AND_DELETE = 0.15f
    private const val EXTRA_GAP = 0.02f

    /**
     * Pixels by which shift and delete are drawn narrower, on the side of the letters: about 1.35
     * letter keys as on the iPhone. Only the drawing changes, the touch area keeps the whole width.
     * Keys of another width (own layouts, tablets) and the emoji and clipboard pages stay as they are.
     */
    @JvmStatic
    fun drawInset(code: Int, params: KeyboardParams, absoluteWidth: Float): Int {
        if ((code != KeyCode.SHIFT && code != KeyCode.DELETE) || !params.mId.element.takesFunctionalKeys) return 0
        if (abs(absoluteWidth / params.mBaseWidth - SHIFT_AND_DELETE) > 0.001f) return 0
        return (EXTRA_GAP * params.mBaseWidth).roundToInt()
    }
}
