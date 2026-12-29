// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.clipboard.ClipboardHistoryRecyclerView
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.R
import helium314.keyboard.latin.database.ClipboardDao
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** A moved clip stays on screen and keeps the focus of a screen reader, in the real clipboard view. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class ClipMoveTest {
    private lateinit var ime: LatinIME
    private lateinit var list: ClipboardHistoryRecyclerView
    private lateinit var keyboard: View
    private val dao get() = ClipboardDao.getInstance(ime)!!

    /** twelve pinned clips, more than the list can show, "12" on top */
    @BeforeTest fun open() {
        RuntimeEnvironment.setQualifiers("w411dp-h891dp-port")
        ime = Robolectric.setupService(LatinIME::class.java)
        dao.listener = null // a view of an earlier test may still listen
        dao.clear()
        PinnedOrder.load(ime.getSharedPreferences("clip_move_test", 0))
        for (i in 1..12) dao.addClip(i.toLong(), true, "$i")
        shadowOf(ime.getSystemService(AccessibilityManager::class.java)).apply {
            setEnabled(true)
            setTouchExplorationEnabled(true)
        }
        val switcher = KeyboardSwitcher.getInstance()
        val view = switcher.onCreateInputView(ime, false)
        switcher.reloadMainKeyboard()
        ReflectionHelpers.setField(ime, "mInputEditorInfo", EditorInfo()) // the field the keyboard types into
        switcher.setClipboardKeyboard()
        list = assertNotNull(find(view))
        keyboard = view
        layOut()
        assertTrue(list.height > 0 && list.childCount in 2..11, "the list scrolls: ${list.childCount} rows")
    }

    @AfterTest fun empty() { // the storage and its listener are shared with other tests
        dao.listener = null
        dao.clear()
    }

    /** there is no window: one that Robolectric counts as hidden would drop the focus of the screen reader */
    private fun layOut() = repeat(3) { // a list fills only after its first layout, a scroll shows in the next one
        // without a window a request for layout can get stuck below the root, the list's own one stays as it is
        generateSequence(list.parent) { it.parent }.forEach { (it as View).forceLayout() }
        val metrics = keyboard.resources.displayMetrics
        keyboard.measure(View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.AT_MOST))
        keyboard.layout(0, 0, keyboard.measuredWidth, keyboard.measuredHeight)
        list.viewTreeObserver.dispatchOnPreDraw() // as a window does before it draws
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun find(at: View): ClipboardHistoryRecyclerView? = at as? ClipboardHistoryRecyclerView
        ?: (at as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { find(group.getChildAt(it)) } }

    private fun textOf(row: View) = row.findViewById<TextView>(R.id.clipboard_entry_text_content).text.toString()

    private fun row(position: Int) = assertNotNull(list.findViewHolderForAdapterPosition(position), "no row $position").itemView

    private fun focus(row: View) =
        assertTrue(row.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null))

    /** the action of the row as a screen reader lists it */
    private fun choose(row: View, label: Int) {
        val info = AccessibilityNodeInfoCompat.obtain()
        ViewCompat.onInitializeAccessibilityNodeInfo(row, info)
        val action = info.actionList.first { it.label == ime.getString(label) }
        assertTrue(row.performAccessibilityAction(action.id, null))
        layOut()
    }

    private fun assertFollowed(text: String, position: Int) {
        val row = row(position)
        assertEquals(text, textOf(row))
        assertTrue(row.top >= list.paddingTop && row.bottom <= list.height - list.paddingBottom,
            "clip $text is out of sight: ${row.top}..${row.bottom} of ${list.height}")
        assertTrue(row.isAccessibilityFocused, "the screen reader left clip $text")
    }

    @Test fun movedUpToTheTop() {
        focus(row(1))
        choose(row(1), R.string.move_clip_up)
        assertFollowed("11", 0)
    }

    @Test fun movedDownPastTheEnd() {
        val last = (0 until 12).last { position ->
            list.findViewHolderForAdapterPosition(position)?.itemView?.let { it.bottom <= list.height } == true
        }
        val text = textOf(row(last))
        focus(row(last))
        choose(row(last), R.string.move_clip_down)
        assertFollowed(text, last + 1)
    }

    @Test fun unpinnedToTheEnd() {
        dao.addClip(100, false, "loose") // newer than the clip that will be unpinned now
        layOut()
        list.scrollToPosition(0)
        layOut()
        focus(row(0))
        assertTrue(row(0).performLongClick())
        layOut()
        assertFollowed("12", 11) // unpinning stamps it as copied now, so it leads the loose clips
    }

    @Test fun aMoveElsewhereDoesNotTakeTheFocus() {
        focus(row(0))
        assertTrue(row(1).performLongClick())
        layOut()
        assertFalse((0 until list.childCount).map { list.getChildAt(it) }.any { textOf(it) == "11" && it.isAccessibilityFocused })
    }
}
