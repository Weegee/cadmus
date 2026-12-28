// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.res.Configuration
import helium314.keyboard.keyboard.Key
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.settings.Settings

/**
 * Where a [keyboard] takes touches, which is more than where it draws keys. Reasons: docs/development/layout-decision.md
 *
 * - The keys at the edge also take touches up to half a key outside, as long as they are on the keyboard. Further out
 *   nothing reacts: in landscape the hands hold the phone there.
 * - In portrait the letter keys take touches a little further left than they are drawn, where thumbs land.
 *
 * - If learning is switched on, the areas follow where the user taps, see [TouchLearning].
 *
 * Only the choice of the key changes. Correction and swiping still get the place that was touched.
 */
class TouchAreas(private val keyboard: Keyboard) {
    private val keys = keyboard.sortedKeys.filter { !it.isSpacer }.map { it.hitBox }
    private val left = keys.minOfOrNull { it.left } ?: 0
    private val top = keys.minOfOrNull { it.top } ?: 0
    private val right = keys.maxOfOrNull { it.right } ?: 0
    private val bottom = keys.maxOfOrNull { it.bottom } ?: 0
    private val reachX = keyboard.mMostCommonKeyWidth / 2
    private val reachY = keyboard.mMostCommonKeyHeight / 2

    /** the letter rows end where the row with the space bar starts */
    private val lettersEnd = if (keyboard.mId.element.isAlphabet) keyboard.getKey(' '.code)?.hitBox?.top ?: 0 else 0
    // the orientation of the phone, as a low keyboard in portrait has the proportions of one in landscape
    private val lettersShift = if (Settings.getValues().mDisplayOrientation == Configuration.ORIENTATION_LANDSCAPE) 0
        else (LETTERS_LEFT * keyboard.mMostCommonKeyWidth).toInt()

    private val layoutId = if (keyboard.mId.element.isAlphabet) TouchLearning.layoutIdOf(keyboard.sortedKeys) else null

    /** the key meant by a touch at [x], [y] after what was learned, or null to look it up at [x] and [y] as usual */
    fun learnedKey(x: Int, y: Int): Key? {
        val profile = TouchLearning.profile(layoutId) ?: return null
        if (profile.keys.isEmpty()) return null
        if (x !in 0 until keyboard.mOccupiedWidth || y !in 0 until keyboard.mOccupiedHeight || right <= left) return null
        val atX = into(x, left, right, reachX)
        val atY = y(y)
        val near = keyboard.getNearestKeys(atX, atY).filter { !it.isSpacer }
        val spots = near.map {
            val box = it.hitBox
            val prior = if (box.top < lettersEnd) -lettersShift.toFloat() / keyboard.mMostCommonKeyWidth else 0f
            TouchModel.Spot(Character.toLowerCase(it.code), box.left, box.top, box.right, box.bottom,
                it.x + it.width / 2f, it.y + it.height / 2f, it.width, it.height, prior)
        }
        return near.getOrNull(TouchModel.choose(atX, atY, spots, keyboard.mMostCommonKeyWidth,
            keyboard.mMostCommonKeyHeight, profile))
    }

    /** the x at which to look for the key touched at [x], [y] */
    fun x(x: Int, y: Int): Int {
        if (x !in 0 until keyboard.mOccupiedWidth || right <= left) return x
        val onKeys = into(x, left, right, reachX)
        if (onKeys !in left until right || y >= lettersEnd) return onKeys
        return (onKeys + lettersShift).coerceAtMost(right - 1)
    }

    /** the y at which to look for the key touched at [y] */
    fun y(y: Int): Int =
        if (y !in 0 until keyboard.mOccupiedHeight || bottom <= top) y else into(y, top, bottom, reachY)

    private fun into(at: Int, start: Int, end: Int, reach: Int) =
        if (at in start - reach until end + reach) at.coerceIn(start, end - 1) else at

    companion object {
        /** share of a key width by which the letters take touches further left, in portrait */
        const val LETTERS_LEFT = 0.1f
    }
}
