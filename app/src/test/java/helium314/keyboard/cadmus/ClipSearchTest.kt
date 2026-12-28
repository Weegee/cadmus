// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.ClipboardHistoryEntry
import helium314.keyboard.latin.database.ClipboardDao
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class ClipSearchTest {
    private val dao get() = ClipboardDao.getInstance(ApplicationProvider.getApplicationContext<Context>())!!
    private fun texts() = dao.getAll().map { it.text }
    private fun id(text: String) = dao.getAll().first { it.text == text }.id

    @BeforeTest fun fill() {
        dao.clear()
        dao.addClip(1, false, "Bahnhofstraße 12, Kassel")
        dao.addClip(2, false, "Hafermilch und Brot")
        dao.addClip(3, false, "Brot aus Kassel")
    }

    @AfterTest fun empty() = dao.clear() // the storage is shared with other tests

    @Test fun findsEveryWordInAnyOrderAndCase() {
        fun find(query: String) = ClipSearch.find(dao.getAll(), query).map { it.text }
        assertEquals(listOf<String?>("Brot aus Kassel"), find("kassel BROT"))
        assertEquals(listOf<String?>("Brot aus Kassel", "Hafermilch und Brot"), find("brot "))
        assertEquals(3, find("").size)
        assertEquals(emptyList(), find("Käse"))
    }

    @Test fun removedClipComesBackAtItsPlace() {
        val before = texts()
        val removed = dao.remove(id("Hafermilch und Brot"))!!
        assertEquals(listOf<String?>("Brot aus Kassel", "Bahnhofstraße 12, Kassel"), texts())
        dao.restore(removed)
        dao.restore(removed)
        assertEquals(before, texts())
    }

    @Test fun clearingNonPinnedClipsCanBeUndone() {
        dao.addClip(4, true, "Angeheftet")
        val before = texts()
        val removed = dao.removeNonPinned()
        assertEquals(listOf<String?>("Angeheftet"), texts())
        assertEquals(3, removed.size)
        removed.forEach { dao.restore(it) }
        assertEquals(before, texts())
        dao.finishRemoval(dao.removeNonPinned())
        assertEquals(listOf<String?>("Angeheftet"), texts())
    }

    @Test fun editedTextReplacesItsTwin() {
        dao.updateText(id("Hafermilch und Brot"), "Brot aus Kassel")
        assertEquals(listOf<String?>("Brot aus Kassel", "Bahnhofstraße 12, Kassel"), texts())
        dao.updateText(id("Brot aus Kassel"), "")
        assertEquals("Brot aus Kassel", texts().first())
    }

    @Test fun filesAndLongTextsAreNotEdited() {
        fun clip(text: String?, file: String?) = ClipboardHistoryEntry(1, 1, false, text, file, null)
        assertTrue(ClipSearch.canEdit(clip("a", null)))
        assertFalse(ClipSearch.canEdit(clip("a", "picture.png")))
        assertFalse(ClipSearch.canEdit(clip("a".repeat(ClipSearch.MAX_EDIT_LENGTH + 1), null)))
    }
}
