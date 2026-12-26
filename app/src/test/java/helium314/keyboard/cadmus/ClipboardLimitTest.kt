// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import helium314.keyboard.latin.database.ClipboardDao
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class ClipboardLimitTest {
    @Test fun aHugeTextStaysOutOfTheHistory() {
        val dao = ClipboardDao.getInstance(ApplicationProvider.getApplicationContext<Context>())!!
        dao.addClip(1, false, "a".repeat(ClipboardDao.MAX_TEXT_LENGTH + 1))
        dao.addClip(2, false, "b".repeat(ClipboardDao.MAX_TEXT_LENGTH))
        assertEquals(listOf('b'), dao.getAll().map { it.text!!.first() })
    }
}
