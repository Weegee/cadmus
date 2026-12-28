// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class) // for org.json
class TouchModelTest {
    private val q = 'q'.code
    private val w = 'w'.code

    /** two letter keys side by side, [width] wide and twice as high, as on a portrait or a landscape keyboard */
    private fun spots(width: Int, prior: Float = 0f) = listOf(q, w).mapIndexed { i, code ->
        TouchModel.Spot(code, i * width, 0, (i + 1) * width, 2 * width, i * width + width / 2f, width.toFloat(),
            width, 2 * width, prior)
    }

    private fun chosen(x: Int, width: Int, profile: TouchModel.Profile, prior: Float = 0f) =
        TouchModel.choose(x, width, spots(width, prior), width, 2 * width, profile)

    private fun TouchModel.learn(id: String, code: Int, dx: Float, dy: Float = 0f, times: Int = 50) =
        repeat(times) { learnOn(id).add(code, dx, dy) }

    @Test fun withoutAnythingLearnedTheDrawnBorderCounts() {
        val profile = TouchModel().profile("p|a")
        assertEquals(0, chosen(99, 100, profile))
        assertEquals(1, chosen(100, 100, profile))
        assertEquals(1, chosen(95, 100, profile, prior = -0.1f))
    }

    @Test fun bordersFollowTheTaps() {
        val model = TouchModel()
        model.learn("p|a", q, 0.2f)
        model.learn("p|a", w, 0.2f)
        assertEquals(0, chosen(110, 100, model.profile("p|a")))
        assertEquals(1, chosen(130, 100, model.profile("p|a")))
    }

    @Test fun noKeyWandersOrGetsOutOfReach() {
        val model = TouchModel()
        model.learn("p|a", q, 0.9f, times = 500)
        val profile = model.profile("p|a")
        assertEquals(TouchModel.CAP, profile.offsetX(q, 0f), 0.001f)
        for (x in 126..174) assertEquals(1, chosen(x, 100, profile), "the middle of w at $x")
        model.learn("p|a", q, 5f) // far off is not meant for this key
        assertEquals(TouchModel.CAP, model.profile("p|a").offsetX(q, 0f), 0.001f)
    }

    @Test fun oldTapsFade() {
        val model = TouchModel()
        model.learn("p|a", q, 0.2f, times = 500)
        model.learn("p|a", q, -0.2f, times = 300)
        assertTrue(model.profile("p|a").offsetX(q, 0f) < -0.1f)
    }

    @Test fun anotherLayoutStartsCautiouslyAndTheOldOneIsKept() {
        val model = TouchModel()
        model.learn("p|a", q, 0.2f)
        val old = model.profile("p|a").offsetX(q, 0f)
        val carried = model.profile("p|b").offsetX(q, 0f)
        assertTrue(carried > 0 && carried < old, "$carried of $old")
        model.learn("p|b", q, -0.2f, times = 15) // learned again soon
        assertTrue(model.profile("p|b").offsetX(q, 0f) < 0)
        assertEquals(old, model.profile("p|a").offsetX(q, 0f))
    }

    @Test fun turningThePhoneKeepsTheTwoApart() {
        val model = TouchModel()
        model.learn("p|a", q, 0.2f)
        assertEquals(0f, model.profile("l|a").offsetX(q, 0f))
        model.learn("l|a", q, -0.2f)
        assertTrue(model.profile("p|a").offsetX(q, 0f) > 0)
    }

    @Test fun offsetsCountInKeysSoThatSizeDoesNotMatter() {
        val model = TouchModel()
        model.learn("p|a", q, 0.2f)
        model.learn("p|a", w, 0.2f)
        assertEquals(0, chosen(110, 100, model.profile("p|a")))
        assertEquals(0, chosen(220, 200, model.profile("p|a")))
    }

    @Test fun savedAndReadAgain() {
        val model = TouchModel()
        model.learn("p|a", q, 0.2f, 0.1f)
        model.learn("p|b", w, -0.1f)
        val read = TouchModel().apply { read(model.toJson()) }
        assertTrue(abs(read.profile("p|a").offsetY(q, 0f) - model.profile("p|a").offsetY(q, 0f)) < 0.001f)
        // the one used last is still the one a new layout starts from
        assertTrue(read.profile("p|c").offsetX(w, 0f) < 0)
    }

    @Test fun resetForgetsAll() {
        val model = TouchModel()
        model.learn("p|a", q, 0.2f)
        model.clear()
        assertEquals(0f, model.profile("p|a").offsetX(q, 0f))
        TouchModel().apply { read("not json") }.let { assertTrue(it.isEmpty) }
    }
}
