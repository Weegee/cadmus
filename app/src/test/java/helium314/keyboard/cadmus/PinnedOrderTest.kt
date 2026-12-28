// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.database.ClipboardDao
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@RunWith(RobolectricTestRunner::class)
class PinnedOrderTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()
    private val dao get() = ClipboardDao.getInstance(context)!!
    private fun texts() = dao.getAll().map { it.text }
    private fun at(text: String) = texts().indexOf(text)

    @BeforeTest fun fill() {
        dao.clear()
        PinnedOrder.load(context.prefs())
        dao.addClip(1, true, "a")
        dao.addClip(2, true, "b")
        dao.addClip(3, true, "c")
        dao.addClip(4, false, "loose")
    }

    @AfterTest fun empty() = dao.clear() // the storage is shared with other tests

    @Test fun draggedOrderStays() {
        assertEquals(listOf<String?>("c", "b", "a", "loose"), texts())
        assertEquals(true, dao.movePinned(at("a"), at("c")))
        assertEquals(listOf<String?>("a", "c", "b", "loose"), texts())
        dao.addClip(System.currentTimeMillis(), false, "c") // copied again: keeps its place
        assertEquals(listOf<String?>("a", "c", "b", "loose"), texts())
        PinnedOrder.load(context.prefs()) // as after a restart
        dao.sort()
        assertEquals(listOf<String?>("a", "c", "b", "loose"), texts())
    }

    @Test fun aClipPinnedAgainComesFirst() {
        dao.movePinned(at("a"), at("c"))
        val id = dao.getAll()[at("b")].id
        dao.togglePinned(id)
        dao.togglePinned(id)
        assertEquals("b", texts().first())
    }

    @Test fun looseClipsDoNotMove() {
        assertFalse(dao.movePinned(at("loose"), at("c")))
        assertFalse(dao.movePinned(at("c"), at("loose")))
    }
}
