// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.database.ClipboardDao
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class])
class ClipClearTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val system = latinIME.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val manager = latinIME.clipboardHistoryManager

    private fun copy(text: String) = system.setPrimaryClip(ClipData.newPlainText("", text))
    private fun primary() = system.primaryClip?.getItemAt(0)?.text?.toString()

    @BeforeTest fun clearWithUndoPending() {
        copy("old")
        ClipboardDao.getInstance(latinIME)!!.addClip(1, false, "old")
        // the clipboard view is what listens, only there the clearing can be undone
        manager.setHistoryChangeListener(Mockito.mock(ClipboardDao.Listener::class.java))
        manager.clearHistory()
        assertEquals("old", primary())
    }

    @Test fun `the system clipboard is emptied when the undo time is over`() {
        manager.finishRemoval()
        assertEquals(null, primary())
    }

    @Test fun `what was copied after the clearing stays`() {
        copy("new")
        manager.finishRemoval()
        assertEquals("new", primary())
    }
}
